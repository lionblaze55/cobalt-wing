package io.github.lionblaze55.cobaltwing.core;

/** How ships fly. */
public final class Flight {
    /**
     * How fast everything flies and turns, against the numbers in ShipClass. Set from StarPagga footage: its hardest
     * steady turns move the stars by about .6 of the screen's height a second (single moments reach .9), and this makes
     * a Talon's full turn .73. Speed and turning go together, so turns are as wide as those numbers say.
     */
    public static final float PACE = .7f, TURN_PACE = .65f;

    /** How much faster a ship flies on boost. */
    public static final float BOOST = 1.45f;

    private final World world;

    Flight(World world) {
        this.world = world;
    }

    /** Runs flight physics. Clients also use it to predict their own ship. */
    public void fly(Ship s, float dt) {
        Input in = s.in;
        if (in.wantsFighter(s.loadout) != s.fighter) {
            change(s);
        }
        float inPitch = in.pitch, inRoll = in.roll;
        if (s.boundaryT > 0) {
            s.boundaryT -= dt;
        }
        if (s.knockT > 0) {
            s.knockT -= dt;
        }
        // What a knock still has left to turn the nose, spread over a quarter of a second.
        float turn = s.st.turn, kick = Math.min(1, dt * 8);
        if (!s.fighter) {
            float want = V3.clamp(inRoll, -1, 1) * 1.05f;
            s.bank += (want - s.bank) * Math.min(1, dt * 4.5f);
            if (!s.bot) {
                steerLevel(
                        s,
                        V3.clamp(inPitch, -1, 1) * turn * .8f * dt,
                        (float) Math.sin(s.bank) * turn * 1.15f * dt,
                        kick,
                        dt);
            } else {
                // Heading turns around the vertical, which swings the nose less the steeper the climb. Make up for it,
                // so a
                // full turn is the same turn at any climb angle.
                s.yaw -= (float) Math.sin(s.bank) * turn * 1.15f * dt / Math.max(.45f, (float) Math.cos(s.pitch))
                        - s.kickYaw * kick;
                s.pitch = V3.clamp(
                        s.pitch + V3.clamp(inPitch, -1, 1) * turn * .8f * dt + s.kickPitch * kick, -1.4f, 1.4f);
                s.rot.set(Quat.yawPitchBank(s.yaw, s.pitch, s.bank));
            }
        } else {
            Quat r = s.rot.mul(Quat.axis(0, 1, 0, s.kickYaw * kick))
                    .mul(Quat.axis(1, 0, 0, V3.clamp(inPitch, -1, 1) * turn * dt + s.kickPitch * kick))
                    .mul(Quat.axis(0, 0, 1, -V3.clamp(inRoll, -1, 1) * s.st.roll * dt));
            s.rot.set(r.normalize());
        }
        if (s.crashT > 0) {
            s.crashT -= dt;
        }
        s.kickYaw *= 1 - kick;
        s.kickPitch *= 1 - kick;
        s.throttle += (V3.clamp(in.throttle, 0, 1) - s.throttle) * Math.min(1, dt * 3);
        // Every ship can boost. It needs a little in the tank to start, then runs until empty.
        s.boosting = in.held(Input.BOOST) && (s.boosting ? s.fuel > 0 : s.fuel > .15f);
        if (s.boosting) {
            s.boosted += dt;
            s.fuel = Math.max(0, s.fuel - dt / s.st.boostTime);
        } else {
            s.fuel = Math.min(1, s.fuel + dt / s.st.boostRegen);
        }
        float target = s.st.speed * (.3f + .7f * s.throttle) * (s.boosting ? Flight.BOOST : 1);
        s.speed += (target - s.speed) * Math.min(1, dt * (s.boosting ? 3.2f : 1.8f));
        if (s.rollT > 0) { // A barrel roll slides the ship about 20 meters along its wing.
            s.rollT -= dt;
            s.pos.addScaled(
                    s.rot.right(),
                    s.rollDir * 62 * (float) Math.sin(Math.PI * (1 - Math.max(0, s.rollT) / World.ROLL_TIME)) * dt);
        }
        V3 f = s.rot.forward();
        // Thrown back by a wall or a ram, it drifts for a moment.
        s.vel.lerpTo(f.times(s.speed), 1 - (float) Math.exp(-dt * 3.2f * (s.knockT > 0 ? 1 - s.knockT * 1.8f : 1)));
        s.pos.addScaled(s.vel, dt);
        if (s.hitFlash > 0) {
            s.hitFlash -= dt * 3;
        }
        world.collisions.collide(s);
    }

    /** From interceptor to fighter or back. The nose stays where it is, and an interceptor rolls itself level. */
    private static void change(Ship s) {
        s.fighter = !s.fighter;
        s.refit();
        level(s, s.rot);
        s.bank = s.overRate = 0;
    }

    /**
     * An interceptor in a person's hands. In ordinary flight it turns around the vertical, so the horizon stays level.
     * There is no "level" straight up or down, so the steeper it gets the more it turns the way it is facing instead,
     * and the stick always does the same thing on screen. Pull right through the vertical and it loops. Let go while
     * upside down and it rolls itself level.
     */
    private static void steerLevel(Ship s, float up, float right, float kick, float dt) {
        float c = (float) Math.cos(s.pitch), steep = V3.clamp((.45f - c) / .25f, 0, 1);
        float co = (float) Math.cos(s.over), so = (float) Math.sin(s.over), flat = right * (1 - steep);
        s.yaw += s.kickYaw * kick - flat * co / Math.max(.45f, c);
        s.pitch += s.kickPitch * kick - flat * so;
        Quat q = Quat.yawPitchBank(s.yaw, s.pitch, s.over)
                .mul(Quat.axis(0, 1, 0, -right * steep))
                .mul(Quat.axis(1, 0, 0, up));
        level(s, q);
        boolean rollOut = s.over != 0 && (Math.abs(s.over) < 1.6f || Math.abs(s.in.pitch) < .3f);
        float most = 4.5f * V3.clamp((float) Math.cos(s.pitch) / .45f, 0, 1);
        s.overRate += ((rollOut ? V3.clamp(s.over * 6, -most, most) : 0) - s.overRate) * Math.min(1, dt * 12);
        s.over -= s.overRate * dt;
        if (rollOut && Math.abs(s.over) < .0005f && Math.abs(s.overRate) < .01f) {
            s.over = s.overRate = 0;
        }
        s.rot.set(Quat.yawPitchBank(s.yaw, s.pitch, s.bank + s.over));
    }

    /** Reads heading, climb and roll away from level off a direction. */
    public static void level(Ship s, Quat q) {
        V3 f = q.forward(), u = q.up();
        s.yaw = (float) Math.atan2(-f.x, -f.z);
        s.pitch = (float) Math.asin(V3.clamp(f.y, -1, 1));
        Quat flat = Quat.yawPitchBank(s.yaw, s.pitch, 0);
        s.over = (float) Math.atan2(u.dot(flat.right()), u.dot(flat.up()));
    }
}
