package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Lesson;
import io.github.lionblaze55.cobaltwing.content.Lesson.Tool;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import java.util.ArrayList;

/**
 * Runs the lessons of a tutorial: sets each one up, watches what the player does, and goes on once it is done. The words
 * are in content/Lesson.
 */
public final class School {
    /** How wide the rings to fly through are, as a radius in meters. */
    public static final float GATE = 32;

    /** How far ahead the rings are, and how far to the right and up, in radians. */
    private static final float GATE_AHEAD = 340;

    private static final float[][] GATES = {{.32f, 0}, {-.4f, 0}, {0, .28f}, {.3f, -.25f}, {-.35f, .2f}};

    /** Seconds to enjoy a lesson that is done, and of boost to finish that one. */
    private static final float PRAISE = 1.5f, BOOST_FOR = 2;

    /** How far ahead practice drones stay, in meters. */
    private static final float GAP = 210;

    /** A missile this close is the moment to roll. Time slows down then, less for every one that was dodged. */
    private static final float ROLL_AT = 190;

    private static final float[] SLOW = {.18f, .45f, 1};

    /** The most drones at once. */
    static final int DRONES = 3;

    /** Tries at resetting the guns before it goes on anyway. */
    private static final int RESET_TRIES = 3;

    private final World world;
    private final Lesson[] lessons;

    /** Which lesson it is, how often it was done so far, and which part of it this is, for the words. */
    public int at, done, part;
    /** How far along the next time is, from 0 to 1. */
    public float progress;
    /** Seconds left of praise. Above 0 the lesson is done. */
    public float praise;
    /** How fast time goes: 1 is normal. */
    public float pace = 1;
    /** A missile is close, so this is the moment. */
    public boolean rollNow;
    /** At least one lesson was skipped. */
    public boolean skipped;

    /** The ring to fly through, or null, and the way through it. */
    public V3 gate;

    public V3 gateWay;

    /** Drones that do as they are told. */
    private final ArrayList<Puppet> puppets = new ArrayList<>();

    private boolean started;
    /** What a count stood at when the lesson began, seconds until the next drone, and tries so far. */
    private int from, tries;

    private float wait;
    /** In the dodging lesson: how far the lock on the player is, and the missile in the air, or null. */
    private float aimed;

    private Missile shot;

    School(World world, Lesson[] lessons) {
        this.world = world;
        this.lessons = lessons;
    }

    // ---- What the screen asks ----

    public Lesson lesson() {
        return lessons[Math.min(at, lessons.length - 1)];
    }

    public int count() {
        return lessons.length;
    }

    /** Whether this was taught by now. Lesson lists them in order. */
    public boolean has(Tool tool) {
        for (Lesson l : Lesson.values()) {
            if (l.tool == tool && l.ordinal() <= lesson().ordinal()) {
                return true;
            }
        }
        return false;
    }

    /** In the first tutorial. Everyone flies an interceptor there. */
    public boolean basics() {
        return lesson().ordinal() <= Lesson.HUNT.ordinal();
    }

    /** Whether the enemies hold their fire. */
    boolean tame() {
        return lesson() != Lesson.FIGHT;
    }

    /** On to the next lesson. */
    public void skip() {
        skipped = true;
        next();
    }

    // ---- One step ----

    void step() {
        Ship me = world.human();
        if (over()) {
            world.state = World.TEAM0_WON;
            return;
        }
        if (!me.alive) {
            pace = 1;
            return;
        }
        if (praise > 0) {
            praise -= World.DT;
            drive(me);
            if (praise <= 0) {
                next();
            }
            return;
        }
        if (!started) {
            started = true;
            begin(me);
        }
        care(me);
        drive(me);
        wait -= World.DT;
        switch (lesson()) {
            case STEER -> steer(me);
            case SPEED -> speed(me);
            case BOOST -> boost(me);
            case GUNS, LEAD -> shoot(me);
            case HEAT -> heat(me);
            case HUNT, FIGHT -> fight(me);
            case LOCK -> lock(me);
            case MISSILE -> missiles(me);
            case ROLL -> done = me.rolls - from;
            case DODGE -> dodge(me);
        }
        if (done >= lesson().times) {
            done = lesson().times;
            praise = PRAISE;
            tidy();
        }
    }

    private boolean over() {
        return at >= lessons.length;
    }

    /** What a lesson needs before its first step. */
    private void begin(Ship me) {
        switch (lesson()) {
            case STEER -> placeGate(me);
            case MISSILE -> from = me.missileHits;
            case ROLL -> from = me.rolls;
            default -> {}
        }
    }

    private void next() {
        tidy();
        for (Ship s : world.ships) {
            if (!s.human) {
                s.alive = false;
            }
        }
        puppets.clear();
        started = false;
        at++;
        done = part = tries = 0;
        praise = progress = wait = aimed = 0;
    }

    /** Takes away what belongs to the lesson alone. */
    private void tidy() {
        gate = null;
        shot = null;
        rollNow = false;
        pace = 1;
        progress = 0;
        world.missiles.removeIf(m -> m.team != 0);
    }

    /** Nobody gets stuck for want of a missile or a roll, or is shot down, before the last fight. */
    private void care(Ship me) {
        if (!has(Tool.RING)) {
            me.lockT = 0; // Brackets would only raise questions.
        }
        if (lesson() == Lesson.FIGHT) {
            return;
        }
        me.ammo = Math.max(1, me.ammo);
        me.evades = Math.max(1, me.evades);
        me.hull = me.st.hull;
        me.shield = me.st.shield;
    }

    // ---- Flying ----

    private void steer(Ship me) {
        float through = me.pos.minus(gate).dot(gateWay), last = through - me.vel.dot(gateWay) * World.DT;
        if (last < 0 && through >= 0 && me.pos.dist(gate) < GATE) {
            done++;
            if (done < lesson().times) {
                placeGate(me);
            }
        } else if (through > 20 || me.pos.dist(gate) > GATE_AHEAD * 1.7f) {
            placeGate(me); // Missed it. Here is another.
        }
    }

    /** Puts the next ring ahead, off to one side, and never out of the combat zone. */
    private void placeGate(Ship me) {
        V3 f = me.rot.forward();
        float[] off = GATES[done % GATES.length];
        float yaw = (float) Math.atan2(-f.x, -f.z) - off[0],
                climb = (float) Math.asin(V3.clamp(f.y, -1, 1)) * .4f + off[1];
        V3 way = Quat.yawPitchBank(yaw, climb, 0).forward();
        if (me.pos.plus(way.times(GATE_AHEAD * 2)).len() > world.env.arena * .9f) {
            way = f.plus(me.pos.norm().times(-.8f)).norm();
        }
        gateWay = way;
        gate = me.pos.plus(way.times(GATE_AHEAD));
    }

    private void speed(Ship me) {
        boolean there = part == 0 ? me.in.throttle < .15f : me.in.throttle > .85f;
        progress = there ? progress + World.DT / .6f : 0;
        if (progress >= 1) {
            progress = 0;
            done++;
            part = 1;
        }
    }

    private void boost(Ship me) {
        if (me.boosting) {
            progress += World.DT / BOOST_FOR;
        }
        if (progress >= 1) {
            done++;
        }
    }

    // ---- Shooting ----

    /** One drone after the other, flying ahead of the player. */
    private void shoot(Ship me) {
        if (!puppets.isEmpty() && !puppets.get(0).ship.alive) {
            puppets.clear();
            done++;
            wait = 1;
        }
        if (puppets.isEmpty() && wait <= 0 && done < lesson().times) {
            puppet(me, lesson() == Lesson.LEAD);
        }
    }

    private void heat(Ship me) {
        pace = 1;
        if (me.ventT > 0) {
            if (part != 1) {
                part = 1;
                tries++;
            }
            Gun gun = Gun.ALL[me.loadout.gun];
            // The first time the needle is easy to follow.
            if (tries == 1 && Weapons.ventAge(me) < gun.resetAt + gun.resetFor) {
                pace = .5f;
            }
        } else if (part == 1) {
            if (me.in.held(Input.RESET) || tries >= RESET_TRIES) {
                done++;
            } else {
                part = 2;
            }
        }
        progress = me.ventT > 0 ? 0 : me.heat;
    }

    /** Enemies that fly by themselves: three at once that don't shoot, or one and then two that do. */
    private void fight(Ship me) {
        int alive = world.enemiesAlive();
        done = tries - alive;
        if (alive > 0 || done >= lesson().times) {
            return;
        }
        int n = tame() ? 3 : 1 + tries;
        for (int i = 0; i < n; i++) {
            Ship s = world.spawner.spawnEnemy(ShipClass.DRONE);
            float yaw = me.yaw + (tame() ? 2.1f * i + .5f : .5f * i - .2f), far = tame() ? 430 : 750;
            V3 at = me.pos.plus(Quat.yawPitchBank(yaw, .15f * i, 0).forward().times(far));
            s.yaw = yaw + 2;
            s.rot.set(Quat.yawPitchBank(s.yaw, 0, 0));
            s.vel.set(s.rot.forward().times(s.speed));
            put(s, inside(at));
            s.ammo = tame() ? 0 : 3;
        }
        tries += n;
        done = tries - n;
    }

    private void lock(Ship me) {
        if (puppets.isEmpty()) {
            puppet(me, false);
        }
        Ship s = puppets.get(0).ship;
        if (!s.alive) { // They used the guns.
            puppets.clear();
            return;
        }
        boolean on = me.target == s.id;
        progress = on ? me.lockT : 0;
        if (on && me.lockT >= 1) {
            done++;
        }
    }

    private void missiles(Ship me) {
        done = me.missileHits - from;
        if (!puppets.isEmpty() && !puppets.get(0).ship.alive) {
            puppets.clear();
            wait = 1;
        }
        if (puppets.isEmpty() && wait <= 0 && done < lesson().times) {
            puppet(me, false);
        }
    }

    // ---- Dodging ----

    /** A drone keeps its distance, locks on and fires, over and over. */
    private void dodge(Ship me) {
        if (puppets.isEmpty()) {
            puppet(me, false).shooter = true;
        }
        Ship foe = puppets.get(0).ship;
        foe.hull = foe.st.hull;
        foe.ammo = 1;
        foe.target = me.id;
        rollNow = false;
        pace = 1;
        if (shot == null) {
            aimed += World.DT / 1.8f;
            foe.lockT = V3.clamp(aimed, 0, 1);
            if (aimed > 1.3f) {
                world.weapons.launch(foe, Secondary.MISSILE, 0);
                shot = world.missiles.get(world.missiles.size() - 1);
                // It leaves with the speed of its ship, which flies beside the player and not at them.
                shot.vel.set(me.pos.minus(shot.pos).norm().times(90));
            }
            return;
        }
        foe.lockT = 0;
        if (world.missiles.contains(shot) && shot.target == me.id) {
            rollNow = shot.pos.dist(me.pos) < ROLL_AT;
            pace = rollNow ? SLOW[Math.min(done, SLOW.length - 1)] : 1;
            return;
        }
        if (shot.struck == me.id) {
            part = 1;
        } else {
            part = 0;
            done++;
        }
        shot = null;
        aimed = -.7f;
    }

    // ---- Drones that do as they are told ----

    /** One of them: where it is, which way it flies, and for how long already. */
    private static final class Puppet {
        Ship ship;
        final V3 pos = new V3();
        float yaw, time;
        boolean weaves;
        /** Keeps its place beside the player and points at them. */
        boolean shooter;
    }

    /** Brings one in ahead of the player. */
    private Puppet puppet(Ship me, boolean weaves) {
        Puppet p = new Puppet();
        p.ship = world.spawner.spawnEnemy(ShipClass.DRONE);
        p.weaves = weaves;
        puppets.add(p);
        ahead(p, me);
        return p;
    }

    private void ahead(Puppet p, Ship me) {
        p.yaw = me.yaw;
        // A lock should take some aiming, so there it starts outside the ring.
        float side = lesson() == Lesson.LOCK || lesson() == Lesson.MISSILE ? .5f : .2f;
        V3 to = Quat.yawPitchBank(me.yaw + side, V3.clamp(me.pitch, -.6f, .6f), 0)
                .forward();
        p.pos.set(inside(me.pos.plus(to.times(GAP * 1.6f))));
        put(p.ship, p.pos);
        fly(p, 0, 0);
    }

    /** Moves them along, after Flight has had its go at them. They never get far away, nor too close. */
    private void drive(Ship me) {
        for (Puppet p : puppets) {
            if (!p.ship.alive) {
                continue;
            }
            p.time += World.DT;
            if (p.shooter) {
                p.pos.set(inside(p.pos.plus(me.vel.times(World.DT))));
                V3 to = me.pos.minus(p.pos).norm();
                p.yaw = (float) Math.atan2(-to.x, -to.z);
                fly(p, 0, (float) Math.asin(V3.clamp(to.y, -1, 1)));
                p.ship.vel.set(me.vel);
                continue;
            }
            float far = p.pos.dist(me.pos);
            if (far > 650) {
                ahead(p, me);
                continue;
            }
            // Away from the edge of the zone
            if (p.pos.len() > world.env.arena * .6f) {
                V3 home = p.pos.norm().times(-1);
                float want = (float) Math.atan2(-home.x, -home.z), turn = want - p.yaw;
                turn = (float) Math.atan2(Math.sin(turn), Math.cos(turn));
                p.yaw += V3.clamp(turn, -.35f * World.DT, .35f * World.DT);
            }
            fly(p, V3.clamp(me.speed + (GAP - far) * .6f, 20, 150), 0);
        }
    }

    /** Puts its ship where it should be, flying at that speed. */
    private void fly(Puppet p, float speed, float climb) {
        Ship s = p.ship;
        float swing = p.weaves ? (float) Math.sin(p.time * 1.2f) * .75f : 0;
        s.yaw = p.yaw + swing;
        s.pitch = climb;
        s.bank = p.weaves ? -(float) Math.cos(p.time * 1.2f) * .7f : 0;
        s.rot.set(Quat.yawPitchBank(s.yaw, s.pitch, s.bank));
        s.speed = speed;
        s.vel.set(s.rot.forward().times(speed));
        p.pos.addScaled(s.vel, World.DT);
        s.pos.set(p.pos);
    }

    private static void put(Ship s, V3 at) {
        s.pos.set(at);
        s.netPos.set(at);
        s.lastVel.set(s.vel);
        s.forget();
    }

    /** The same place, or the closest one well inside the combat zone. */
    private V3 inside(V3 p) {
        float most = world.env.arena - 120;
        return new V3(V3.clamp(p.x, -most, most), V3.clamp(p.y, -most, most), V3.clamp(p.z, -most, most));
    }
}
