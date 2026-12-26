package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.core.World.Body;
import io.github.lionblaze55.cobaltwing.core.World.Input;
import io.github.lionblaze55.cobaltwing.core.World.Rock;
import io.github.lionblaze55.cobaltwing.core.World.Ship;

/** AI pilot. It only touches a ship's Input, so bots obey the same flight model as players. */
public final class Bot {
    private Bot() {}

    /** Returns {pitch, roll} that turn the ship toward a world point, for either flight model. */
    public static float[] steer(Ship s, V3 p) {
        if (!s.loadout_fighter()) {
            // Interceptors fly on heading and climb angle, so steer on those directly.
            V3 d = p.minus(s.pos).norm();
            float wantYaw = (float) Math.atan2(-d.x, -d.z);
            float err = wantYaw - s.yaw;
            while (err > Math.PI) err -= 2 * Math.PI;
            while (err < -Math.PI) err += 2 * Math.PI;
            float wantPitch = (float) Math.asin(V3.clamp(d.y, -1, 1));
            return new float[]{V3.clamp((wantPitch - s.pitch) * 3.5f, -1, 1), V3.clamp(-err * 2.4f, -1, 1)};
        }
        // Fighter: roll the target onto the vertical axis, then pull.
        V3 d = s.rot.conj().rot(p.minus(s.pos)).norm();
        float ang = (float) Math.acos(V3.clamp(-d.z, -1, 1));
        float rollErr = (float) Math.atan2(d.x, d.y);
        float roll, pitch;
        if (Math.abs(rollErr) > 2.3f && ang < .5f) { // Target is just below the nose: push instead of rolling over.
            roll = V3.clamp((rollErr > 0 ? rollErr - (float) Math.PI : rollErr + (float) Math.PI) * 2, -1, 1);
            pitch = V3.clamp(-ang * 3f, -1, 1);
        } else {
            roll = V3.clamp(rollErr * 2.2f, -1, 1);
            pitch = V3.clamp(ang * 3f, 0, 1) * (Math.abs(rollErr) < 1.0f ? 1 : .3f);
        }
        roll *= Math.min(1, ang * 5); // Stop the wobble when the target is almost centered.
        return new float[]{pitch, roll};
    }

    static void think(World w, Ship s, float dt) {
        Input in = s.in;
        s.thinkT -= dt;
        if (s.thinkT <= 0 || !w.targetAlive(s.goal)) {
            s.thinkT = .8f + (s.id % 5) * .1f;
            s.goal = chooseGoal(w, s);
        }
        int btn = 0;
        in.throttle = .85f;
        V3 aimAt;
        boolean isCombat = false;
        if (w.cfg.mode == World.MODE_CTF && ctfWaypoint(w, s) != null) aimAt = ctfWaypoint(w, s);
        else if (w.targetAlive(s.goal)) { aimAt = lead(w, s, s.goal); isCombat = true; }
        else aimAt = new V3(0, w.env.ground ? w.height(0, 0) + 220 : 0, 0);

        // Fight in passes: after a close approach, extend away, then turn back in for a new gun run.
        // Without this, two bots of equal turn rate circle each other forever at knife range.
        float dist = aimAt.dist(s.pos);
        float noseNow = aimAt.minus(s.pos).norm().dot(s.rot.forward());
        s.extendT -= dt;
        if (isCombat && s.extendT < -1.5f && (dist < 130 || (dist < 280 && noseNow < .55f))) {
            s.extendT = 2.4f + (s.id % 4) * .35f;
            s.extendDir.set(s.rot.forward().plus(s.rot.right().times(s.id % 2 == 0 ? .5f : -.5f)).plus(s.rot.up().times(.25f)).norm());
        }
        boolean extending = isCombat && s.extendT > 0;
        if (extending) aimAt = s.pos.plus(s.extendDir.times(600));
        float[] st = steer(s, aimAt);
        float pitch = st[0], roll = st[1];
        V3 toAim = aimAt.minus(s.pos).norm();
        float nose = toAim.dot(s.rot.forward());
        if (isCombat && dist > 300 && nose > .9f) in.throttle = 1;
        if (isCombat && !extending && nose < .6f && dist > 280) in.throttle = .4f; // Slow down to bring the nose around.
        if (isCombat && !extending && dist < 220 && nose > .9f) in.throttle = .6f;
        if (extending) in.throttle = 1;

        // Obstacle avoidance beats everything else.
        s.dodgeT -= dt;
        if (s.dodgeT <= 0) {
            float[] av = avoid(w, s);
            if (av != null) { s.dodgeX = av[0]; s.dodgeY = av[1]; s.dodgeT = .45f; }
        }
        if (s.dodgeT > 0) { pitch = s.dodgeX; roll = s.dodgeY; in.throttle = .75f; }

        if (w.mission != null && w.mission.objective == Data.OBJ_TRAINING && s.team == 1) {
            // Practice drones drift in big lazy circles.
            pitch = 0; roll = .35f; in.throttle = .4f; in.pitch = pitch; in.roll = roll; in.buttons = 0;
            return;
        }

        float skill = s.aim;
        float miss = dist * (float) Math.sqrt(Math.max(0, 1 - nose * nose)); // How far the shot would pass from the aim point.
        float slop = s.goal >= World.BODY_ID ? 40 : 16 + (1 - skill) * 18;
        if (isCombat && !extending && s.dodgeT <= 0 && nose > .85f && miss < slop && dist < rangeOf(s) && skill > 0) {
            // Skill trims trigger discipline: weak bots fire in rhythmic bursts with gaps.
            if ((w.tick + s.id * 37) % 90 < 40 + skill * 50) btn |= World.BTN_FIRE;
        }
        if (s.lockT >= 1 && s.ammo > 0 && dist < 1000 && s.missileCd <= 0 && (w.tick + s.id * 37) % 300 < 2 && skill > 0) btn |= World.BTN_MISSILE; // Locks are quick, so bots pace their shots.
        if (s.loadout.secondary == Data.SEC_TORPEDO && isCombat && s.goal >= World.BODY_ID && nose > .99f && dist < 700) btn |= World.BTN_MISSILE;
        if (s.evades > 0 && s.evadeCd <= 0 && missileInbound(w, s)) btn |= World.BTN_EVADE;
        if (s.st.burner && (extending || (dist > 500 && nose > .9f))) btn |= World.BTN_BOOST;
        if (s.batteries > 0 && s.shield < s.st.shield * .2f) btn |= World.BTN_BATTERY;
        if (s.st.cloak && s.hull < s.st.hull * .5f) btn |= World.BTN_CLOAK;

        in.pitch = pitch; in.roll = roll; in.buttons = btn;
    }

    private static float rangeOf(Ship s) { int g = s.loadout.gun; return Data.GUN_SPEED[g] * Data.GUN_LIFE[g] * .85f; }

    private static V3 lead(World w, Ship s, int t) {
        V3 p = w.targetPos(t), v = w.targetVel(t);
        float sp = Data.GUN_SPEED[s.loadout.gun];
        float tti = p.dist(s.pos) / sp;
        return p.plus(v.minus(s.vel).times(tti));
    }

    private static int chooseGoal(World w, Ship s) {
        int best = -1; float bd = Float.MAX_VALUE;
        for (Ship o : w.ships) {
            if (!o.alive || o.team == s.team || o.cloaked()) continue;
            float d = o.pos.dist(s.pos);
            if (o.id == s.goal) d *= .7f; // Sticky targets look less twitchy.
            if (d < bd) { bd = d; best = o.id; }
        }
        for (Body b : w.bodies) {
            if (!b.alive || b.team == s.team || !b.destructible()) continue;
            // Enemies go for transports; wingmen help with generators and frigates.
            float bias = b.kind == World.B_TRANSPORT ? .8f : b.kind == World.B_TURRET ? 1.6f : .8f;
            float d = b.pos.dist(s.pos) * bias;
            if (d < bd) { bd = d; best = World.BODY_ID + b.id; }
        }
        return best;
    }

    private static V3 ctfWaypoint(World w, Ship s) {
        int enemy = 1 - s.team;
        if (w.flagCarrier[enemy] == s.id) return w.flagBase[s.team];
        boolean runner = s.id % 2 == 0;
        if (runner && w.flagCarrier[enemy] < 0) return w.flagPos[enemy];
        if (w.flagCarrier[s.team] >= 0) { s.goal = w.flagCarrier[s.team]; return null; }
        return null;
    }

    private static float[] avoid(World w, Ship s) {
        V3 f = s.vel.norm();
        float look = Math.max(120, s.speed * 1.6f);
        V3 ahead = s.pos.plus(f.times(look));
        V3 hazard = null; float hazardR = 0;
        for (int i = 0; i < w.rocks.size(); i++) {
            Rock r = w.rocks.get(i);
            float rad = r.radius + 22;
            if (V3.segDist2(s.pos, ahead, r.pos) < rad * rad) { hazard = r.pos; hazardR = rad; break; }
        }
        if (hazard == null) {
            for (Body b : w.bodies) {
                if (!b.alive) continue;
                float rad = b.radius + 26;
                if (V3.segDist2(s.pos, ahead, b.pos) < rad * rad) { hazard = b.pos; hazardR = rad; break; }
            }
        }
        if (w.env.ground) {
            float h = Math.max(w.height(s.pos.x, s.pos.z), w.height(ahead.x, ahead.z));
            float clear = s.pos.y - h;
            if (ahead.y < h + 30 || clear < 40) return steer(s, s.pos.plus(s.rot.forward().times(120)).plus(new V3(0, 160, 0)));
        }
        if (hazard == null) return null;
        V3 away = s.pos.minus(hazard); away.addScaled(s.rot.up(), hazardR * .02f);
        V3 local = s.rot.conj().rot(away);
        float len = (float) Math.sqrt(local.x * local.x + local.y * local.y);
        float lx = len > 1 ? local.x / len : 0, ly = len > 1 ? local.y / len : 1;
        if (s.loadout_fighter()) return new float[]{1, V3.clamp((float) Math.atan2(lx, ly) * 2, -1, 1)};
        return new float[]{V3.clamp(ly * 1.5f, -1, 1), V3.clamp(lx * 1.5f, -1, 1)};
    }

    private static boolean missileInbound(World w, Ship s) {
        for (World.Missile m : w.missiles) if (m.target == s.id && m.pos.dist(s.pos) < 260) return true;
        return false;
    }
}
