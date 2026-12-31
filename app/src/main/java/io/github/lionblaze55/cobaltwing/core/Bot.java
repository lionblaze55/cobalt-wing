package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Difficulty;
import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.content.Secondary;

/** AI pilot. It only touches a ship's Input, so bots obey the same flight model as players. */
public final class Bot {
    /** Seconds ahead a perfect pilot sees a ram by a person coming. */
    private static final float SEES = .4f;

    private Bot() {}

    // ---- One step of a computer pilot ----

    /** Decides what a computer pilot does with its controls for the next step. */
    static void think(World w, Ship s, float dt) {
        Input in = s.in;
        s.thinkT -= dt;
        if (s.thinkT <= 0 || !w.targeting.alive(s.goal)) {
            s.thinkT = .8f + (s.id % 5) * .1f;
            s.goal = chooseGoal(w, s);
        }
        boolean drone = w.mission != null && w.mission.objective == Mission.TRAINING && s.team == 1;
        in.throttle = .85f;
        Plan p = destination(w, s, dt);
        makePasses(s, p, dt);
        p.boss = p.combat ? null : escort(w, s);
        if (p.boss != null) { // Keep station instead of overshooting.
            in.throttle = p.dist > 160 ? 1 : V3.clamp((p.boss.speed + (p.dist - 40) * .6f) / s.st.speed, .1f, 1);
        }
        p.extending = p.combat && s.extendT > 0;
        if (p.extending) {
            p.aimAt = s.pos.plus(s.extendDir.times(600));
        }
        shakePursuer(w, s, p, !drone, dt);
        if (!p.combat) { // A place in formation can lie behind a wall.
            float[] lim = w.collisions.zone();
            p.aimAt = new V3(
                    V3.clamp(p.aimAt.x, 30 - lim[0], lim[0] - 30),
                    V3.clamp(p.aimAt.y, 30 - lim[1], lim[1] - 30),
                    V3.clamp(p.aimAt.z, 30 - lim[2], lim[2] - 30));
        }
        float[] stick = steer(s, p.aimAt);
        in.pitch = stick[0];
        in.roll = stick[1];
        p.nose = p.aimAt.minus(s.pos).norm().dot(s.rot.forward());
        throttle(in, p);
        dodgeObstacles(w, s, dt);
        if (drone) { // Practice drones drift in big lazy circles.
            in.pitch = 0;
            in.roll = .35f;
            in.throttle = .4f;
            in.buttons = 0;
            return;
        }
        boolean rollNow = jink(w, s);
        in.buttons = guns(w, s, p) | missiles(w, s, p) | defences(w, s, rollNow) | boost(s, p);
    }

    /** What a pilot is up to this tick. */
    private static final class Plan {
        /** Where to point the nose, and how far away that was before any evading. */
        V3 aimAt;

        float dist;
        /** After an enemy, and not just on the way somewhere. */
        boolean combat;
        /** Flying away to turn back in for another pass, or out of someone's sights. */
        boolean extending, breaking;
        /** The pilot to stay with, or null. */
        Ship boss;
        /** How straight the nose is on it: 1 is dead on. */
        float nose;
    }

    /** Where to go: a flag, the hill, the enemy it picked, its place in formation, or the middle. */
    private static Plan destination(World w, Ship s, float dt) {
        Plan p = new Plan();
        V3 flag = w.cfg.mode == World.MODE_CTF ? ctfWaypoint(w, s) : null;
        if (flag != null) {
            p.aimAt = flag;
        } else if (w.cfg.mode == World.MODE_KOTH
                && s.pos.dist(w.hill.pos) > Hill.RADIUS * .7f
                && !(w.targeting.alive(s.goal) && w.targeting.pos(s.goal).dist(s.pos) < 260)) {
            p.aimAt = new V3(w.hill.pos);
        } else if (w.targeting.alive(s.goal)) {
            p.aimAt = lead(w, s, s.goal, dt);
            p.combat = true;
        } else if (escort(w, s) != null) {
            p.aimAt = station(w, s, escort(w, s));
        } else {
            p.aimAt = new V3(0, w.env.ground ? w.height(0, 0) + 220 : 0, 0);
        }
        p.dist = p.aimAt.dist(s.pos);
        return p;
    }

    /**
     * Fights in passes: after a close approach, extend away, then turn back in for a new gun run. Without this, two bots
     * of equal turn rate circle each other forever at knife range.
     */
    private static void makePasses(Ship s, Plan p, float dt) {
        float nose = s.pos.aim(p.aimAt, s.rot.forward());
        s.extendT -= dt;
        if (p.combat && s.extendT < -1.5f && (p.dist < 130 || p.dist < 280 && nose < .55f)) {
            s.extendT = 3.2f + (s.id % 4) * .35f;
            s.extendDir.set(s.rot.forward()
                    .plus(s.rot.right().times(s.id % 2 == 0 ? .5f : -.5f))
                    .plus(s.rot.up().times(.25f))
                    .norm());
        }
    }

    /**
     * With someone close behind and their nose on us: after a moment (shorter for better pilots), break hard across
     * their path instead of flying straight and taking it.
     */
    private static void shakePursuer(World w, Ship s, Plan p, boolean cares, float dt) {
        s.breakT -= dt;
        s.jinkT -= dt;
        s.chasedT = cares && chased(w, s) ? s.chasedT + dt : 0;
        if (s.chasedT > 2.2f - s.aim * 1.2f && s.breakT < -5) {
            // At most one break every few seconds, or nobody ever gets shot down.
            s.breakT = 1.3f;
            s.extendT = 0;
            float side = ((w.tick / 60 + s.id) & 1) == 0 ? 1 : -1;
            s.breakDir.set(s.rot.right()
                    .times(side * .9f)
                    .plus(s.rot.up().times(.35f))
                    .plus(s.rot.forward().times(-.2f))
                    .norm());
        }
        p.breaking = s.breakT > 0;
        if (p.breaking) {
            p.aimAt = s.pos.plus(s.breakDir.times(500));
            p.extending = false;
        }
    }

    /** Full speed to get away or to catch up, slower right behind a target or to bring the nose around. */
    private static void throttle(Input in, Plan p) {
        if (p.extending || p.breaking) {
            in.throttle = 1;
        } else if (p.combat && p.dist < 220 && p.nose > .9f) {
            in.throttle = .6f;
        } else if (p.combat && p.dist > 280 && p.nose < .6f) { // Slow down to bring the nose around.
            in.throttle = .4f;
        } else if (p.combat && p.dist > 300 && p.nose > .9f) {
            in.throttle = 1;
        }
    }

    // ---- Fighting ----

    private static int guns(World w, Ship s, Plan p) {
        // How far the shot would pass from the aim point.
        float miss = p.dist * (float) Math.sqrt(Math.max(0, 1 - p.nose * p.nose));
        float slop = s.goal >= World.BODY_ID ? 40 : 16 + (1 - s.aim) * 18;
        boolean busy = !p.combat || p.extending || p.breaking || s.jinkT > 0 || s.dodgeT > 0;
        if (busy || s.aim <= 0 || p.nose <= .85f || miss >= slop || p.dist >= rangeOf(s)) {
            return 0;
        }
        Ship prey = s.goal >= 0 && s.goal < World.BODY_ID ? w.ships.get(s.goal) : null;
        if (prey != null && prey.human && !w.targeting.mayShoot(s, prey)) {
            return 0;
        }
        // Skill trims trigger discipline: weak bots fire in rhythmic bursts with gaps.
        return s.heat < .9f && (w.tick + s.id * 37) % 90 < 40 + s.aim * 50 ? Input.FIRE : 0;
    }

    /** Presses the missile button once there is a lock. */
    private static int missiles(World w, Ship s, Plan p) {
        Ship person = s.target >= 0 && s.target < World.BODY_ID ? w.ships.get(s.target) : null;
        boolean ready = s.missileCd <= 0 && s.aim > 0, fire;
        if (person != null && person.human) { // Targeting.mayHunt paces these.
            fire = ready && s.lockHeld > .4f && s.pos.dist(person.pos) < 1000;
        } else { // Locks are quick, so bots pace their shots.
            fire = ready && s.lockT >= 1 && s.ammo > 0 && p.dist < 1000 && (w.tick + s.id * 37) % 300 < 2;
        }
        boolean torpedo = s.loadout.secondary == Secondary.TORPEDO
                && p.combat
                && s.goal >= World.BODY_ID
                && p.nose > .99f
                && p.dist < 700;
        return fire || torpedo ? Input.MISSILE : 0;
    }

    /** Rolls away from a missile or a lock, cloaks, and uses a spare battery. */
    private static int defences(World w, Ship s, boolean rollNow) {
        int b = 0;
        // Bots only see some missiles coming.
        boolean seen = missileInbound(w, s) && (w.tick / 120 + s.id * 7) % 100 < s.aim * 28;
        if (s.evades > 0 && s.evadeCd <= 0 && (rollNow || seen)) {
            b |= Input.ROLL;
        }
        if (s.batteries > 0 && s.shield < s.st.shield * .2f) {
            b |= Input.BATTERY;
        }
        if (s.st.cloak && s.hull < s.st.hull * .5f) {
            b |= Input.CLOAK;
        }
        return b;
    }

    /** Boosts out of trouble, or to get far. */
    private static int boost(Ship s, Plan p) {
        boolean fuel = s.boosting ? s.fuel > .03f : s.fuel > .5f;
        boolean far = p.nose > .9f && p.dist > (p.boss != null ? 420 : 600);
        return fuel && (p.breaking || p.extending || far) ? Input.BOOST : 0;
    }

    /** How far away the gun is any use. */
    private static float rangeOf(Ship s) {
        int g = s.loadout.gun;
        return Gun.ALL[g].speed * Gun.ALL[g].life * .85f;
    }

    /**
     * Where a computer pilot thinks it has to aim. Like a person, it notices a change of course a moment late, so a
     * turn throws it off, and its hand is never quite still. Better pilots are quicker and steadier.
     */
    private static V3 lead(World w, Ship s, int t, float dt) {
        V3 p = w.targeting.pos(t), v = w.targeting.vel(t);
        float d = p.dist(s.pos), tti = d / Gun.ALL[s.loadout.gun].speed;
        if (t >= World.BODY_ID) {
            return p.plus(v.minus(s.vel).times(tti));
        }
        if (s.watched != t) {
            s.watched = t;
            s.seenVel.set(v);
        }
        s.seenVel.set(s.seenVel.plus(v.minus(s.seenVel).times(Math.min(1, dt / (1.2f - .2f * s.aim)))));
        double at = w.tick / 60.0 + s.id * 7.3;
        float off = d * (float) Math.toRadians(3.2f - 1f * s.aim);
        V3 hand = s.rot.right()
                .times((float) (Math.sin(at * 1.9) + Math.sin(at * 3.1)) * off * .5f)
                .plus(s.rot.up().times((float) (Math.sin(at * 1.6 + 2) + Math.sin(at * 2.7)) * off * .5f));
        return p.plus(s.seenVel.minus(s.vel).times(tti)).plus(hand);
    }

    /** True if an enemy is close behind this ship and pointing at it. */
    private static boolean chased(World w, Ship s) {
        V3 f = s.rot.forward();
        for (Ship o : w.ships) {
            if (!o.alive || !o.active || o.team == s.team) {
                continue;
            }
            float d2 = s.pos.dist2(o.pos);
            if (d2 > 420 * 420 || d2 < 1) {
                continue;
            }
            if (o.pos.aim(s.pos, f) > 0 && o.pos.aim(s.pos, o.rot.forward()) > .93f) {
                return true;
            }
        }
        return false;
    }

    /** Whether a missile is about to hit it. */
    private static boolean missileInbound(World w, Ship s) {
        for (Missile m : w.missiles) {
            if (m.target == s.id && m.pos.dist(s.pos) < 260) {
                return true;
            }
        }
        return false;
    }

    /**
     * Taking hits: often jink for a moment, and sometimes roll out of the way, which is when this is true. Better pilots
     * do it more.
     */
    private static boolean jink(World w, Ship s) {
        boolean rollNow = false;
        if (s.hitFlash > .95f && s.jinkT < -2 && (w.tick + s.id * 13) % 100 < s.aim * 33) {
            s.jinkT = .7f;
            s.jinkX = (w.tick & 1) == 0 ? 1 : -1;
            s.jinkY = (w.tick & 2) == 0 ? 1 : -1;
            rollNow = (w.tick & 4) == 0;
        }
        if (s.jinkT > 0 && s.dodgeT <= 0) {
            s.in.pitch = s.jinkX;
            s.in.roll = s.jinkY;
            s.in.throttle = 1;
        }
        return rollNow;
    }

    // ---- Picking a target ----

    /** Who or what to go after: the closest enemy, where some seem closer than they are. An id, or -1. */
    private static int chooseGoal(World w, Ship s) {
        int best = -1;
        float bd = Float.MAX_VALUE;
        Ship lead = leader(w, s), boss = escort(w, s);
        if (w.orders.given[s.team] == Orders.ATTACK && w.targeting.alive(w.orders.target[s.team])) {
            return w.orders.target[s.team];
        }
        // Covering or in formation, only what is close to the leader counts.
        float leash = boss == null ? Float.MAX_VALUE : w.orders.given[s.team] == Orders.REGROUP ? 240 : 700;
        for (Ship o : w.ships) {
            if (!o.alive || o.team == s.team || o.cloaked() || boss != null && o.pos.dist(boss.pos) > leash) {
                continue;
            }
            float d = seemsAway(w, s, o, lead, boss);
            if (d < bd) {
                bd = d;
                best = o.id;
            }
        }
        for (Body b : w.bodies) {
            if (b.team == s.team || !b.targetable() || boss != null && b.pos.dist(boss.pos) > leash) {
                continue;
            }
            float d = b.pos.dist(s.pos) * appeal(b.kind);
            if (d < bd) {
                bd = d;
                best = World.BODY_ID + b.id;
            }
        }
        return best;
    }

    /** How far away an enemy ship seems when picking a target. Less is more tempting. */
    private static float seemsAway(World w, Ship s, Ship o, Ship lead, Ship boss) {
        float d = o.pos.dist(boss != null ? boss.pos : s.pos);
        if (boss != null && o.target == boss.id) {
            d *= .4f;
        }
        if (w.cfg.mode == World.MODE_KOTH) {
            d = (d + o.pos.dist(w.hill.pos)) / 2;
        }
        if (o.id == s.goal) {
            d *= .7f; // Sticky targets look less twitchy.
        }
        if (lead != null && lead.goal == o.id) {
            d *= .55f; // Wingmen go after their leader's target.
        }
        if (o.human && s.goal != o.id) { // Enough of them on one person: look for someone else first.
            int on = 0;
            for (Ship q : w.ships) {
                if (q != s && q.bot && q.alive && q.active && q.team == s.team && q.goal == o.id) {
                    on++;
                }
            }
            if (on >= Difficulty.ALL[w.skill(s)].guns) {
                d *= 3;
            }
        }
        return d;
    }

    /** The same for a station, a freighter or a part of the big ship. The distance is multiplied by this. */
    private static float appeal(int kind) {
        return switch (kind) {
            case Body.TURRET -> 1.6f;
            case Body.ENGINE -> .65f;
            case Body.REACTOR -> .4f;
            default -> .8f;
        };
    }

    /** Bots fly in pairs. Every second one on a team follows the one before it. */
    private static Ship leader(World w, Ship s) {
        int rank = 0;
        Ship prev = null;
        for (Ship o : w.ships) {
            if (o == s) {
                break;
            }
            if (o.team == s.team && o.bot && o.active && o.alive) {
                rank++;
                prev = o;
            }
        }
        return (rank & 1) == 1 ? prev : null;
    }

    /** The pilot a bot has been told to stay with, or null. */
    private static Ship escort(World w, Ship s) {
        if (w.orders.given[s.team] < Orders.COVER) {
            return null;
        }
        int by = w.orders.by[s.team];
        Ship o = by >= 0 && by < w.ships.size() ? w.ships.get(by) : null;
        return o != null && o.alive && o != s ? o : null;
    }

    // ---- Where to fly ----

    /** Returns {pitch, roll} that turn the ship toward a world point, for either flight model. */
    public static float[] steer(Ship s, V3 p) {
        if (!s.fighter) {
            // Interceptors fly on heading and climb angle, so steer on those directly.
            V3 d = p.minus(s.pos).norm();
            float wantYaw = (float) Math.atan2(-d.x, -d.z);
            float err = wantYaw - s.yaw;
            while (err > Math.PI) {
                err -= 2 * Math.PI;
            }
            while (err < -Math.PI) {
                err += 2 * Math.PI;
            }
            float wantPitch = (float) Math.asin(V3.clamp(d.y, -1, 1));
            return new float[] {V3.clamp((wantPitch - s.pitch) * 3.5f, -1, 1), V3.clamp(-err * 2.4f, -1, 1)};
        }
        // Fighter: roll the target onto the vertical axis, then pull.
        V3 d = s.rot.conj().rot(p.minus(s.pos)).norm();
        float ang = (float) Math.acos(V3.clamp(-d.z, -1, 1));
        float rollErr = (float) Math.atan2(d.x, d.y);
        float roll, pitch;
        if (Math.abs(rollErr) > 2.3f && ang < .5f) {
            // Target is just below the nose: push instead of rolling over.
            roll = V3.clamp((rollErr > 0 ? rollErr - (float) Math.PI : rollErr + (float) Math.PI) * 2, -1, 1);
            pitch = V3.clamp(-ang * 3f, -1, 1);
        } else {
            roll = V3.clamp(rollErr * 2.2f, -1, 1);
            pitch = V3.clamp(ang * 3f, 0, 1) * (Math.abs(rollErr) < 1.0f ? 1 : .3f);
        }
        roll *= Math.min(1, ang * 5); // Stop the wobble when the target is almost centered.
        return new float[] {pitch, roll};
    }

    /** A bot's place in formation: behind its leader, on alternate sides. */
    private static V3 station(World w, Ship s, Ship boss) {
        int rank = 1;
        for (Ship o : w.ships) {
            if (o == s) {
                break;
            }
            if (o.team == s.team && o.bot && o.active && o.alive) {
                rank++;
            }
        }
        float side = (rank & 1) == 1 ? 1 : -1;
        return boss.pos
                .plus(boss.rot.rot(side * (26 + rank * 9), 4 * rank, 18 + rank * 8))
                .plus(boss.vel.times(1.1f));
    }

    /**
     * Where to fly in Capture the Flag: home with their flag, or to it for every second pilot. Null to fight, going
     * after whoever has ours.
     */
    private static V3 ctfWaypoint(World w, Ship s) {
        int enemy = 1 - s.team;
        if (w.flags.carrier[enemy] == s.id) {
            return w.flags.base[s.team];
        }
        boolean runner = s.id % 2 == 0;
        if (runner && w.flags.carrier[enemy] < 0) {
            return w.flags.pos[enemy];
        }
        if (w.flags.carrier[s.team] >= 0) {
            s.goal = w.flags.carrier[s.team];
        }
        return null;
    }

    // ---- Not flying into things ----

    /** Beats everything else. */
    private static void dodgeObstacles(World w, Ship s, float dt) {
        s.dodgeT -= dt;
        if (s.dodgeT <= 0) {
            float[] away = avoid(w, s);
            if (away != null) {
                s.dodgeX = away[0];
                s.dodgeY = away[1];
                s.dodgeT = .45f;
            }
        }
        if (s.dodgeT > 0) {
            s.in.pitch = s.dodgeX;
            s.in.roll = s.dodgeY;
            s.in.throttle = .75f;
        }
    }

    /** Something solid in the way, and how much room to give it. */
    private record Hazard(V3 pos, float room) {}

    /** How to steer clear of whatever is in the way, as {pitch, roll}, or null if nothing is. */
    private static float[] avoid(World w, Ship s) {
        V3 way = s.vel.norm();
        float look = Math.max(120, s.speed * 1.6f);
        V3 ahead = s.pos.plus(way.times(look));
        Hazard h = solidAhead(w, s, way, look, ahead);
        if (w.env.ground) {
            float ground = Math.max(w.height(s.pos.x, s.pos.z), w.height(ahead.x, ahead.z));
            if (ahead.y < ground + 30 || s.pos.y - ground < 40) {
                return steer(s, s.pos.plus(s.rot.forward().times(120)).plus(new V3(0, 160, 0)));
            }
        }
        if (h != null) {
            return turnFrom(s, h);
        }
        float[] turn = passShips(w, s, way);
        return turn != null ? turn : turnAtWall(w, s, way);
    }

    /** The first rock, station or big hull on the line from the ship to ahead, or null. */
    private static Hazard solidAhead(World w, Ship s, V3 way, float look, V3 ahead) {
        for (int i = 0; i < w.rocks.size(); i++) {
            Rock r = w.rocks.get(i);
            float room = r.kind == 1 ? r.radius * 1.5f + 14 : r.radius + 22;
            if (V3.segDist2(s.pos, ahead, r.pos) < room * room) {
                return new Hazard(r.pos, room);
            }
        }
        for (Body b : w.bodies) {
            float room = b.radius + 26;
            if (b.alive && b.kind != Body.CAPITAL && V3.segDist2(s.pos, ahead, b.pos) < room * room) {
                return new Hazard(b.pos, room);
            }
        }
        for (Body b : w.bodies) {
            if (b.kind != Body.CAPITAL || !b.alive) {
                continue;
            }
            for (float k = .35f; k < 1.05f; k += .325f) {
                if (w.collisions.hullTouch(b, s.pos.plus(way.times(look * k)), 26) != null) {
                    // Steer away from the nearest point on the hull's long axis.
                    float end = 190 * Dreadnought.SCALE;
                    float z = V3.clamp(b.rot.conj().rot(s.pos.minus(b.pos)).z, -end, end);
                    return new Hazard(b.pos.plus(b.rot.rot(0, 0, z)), 60 * Dreadnought.SCALE);
                }
            }
        }
        return null;
    }

    /** Turns away from something solid. */
    private static float[] turnFrom(Ship s, Hazard h) {
        V3 away = s.pos.minus(h.pos);
        away.addScaled(s.rot.up(), h.room * .02f);
        V3 local = s.rot.conj().rot(away);
        float len = (float) Math.sqrt(local.x * local.x + local.y * local.y);
        float lx = len > 1 ? local.x / len : 0, ly = len > 1 ? local.y / len : 1;
        if (s.fighter) {
            return new float[] {1, V3.clamp((float) Math.atan2(lx, ly) * 2, -1, 1)};
        }
        return new float[] {V3.clamp(ly * 1.5f, -1, 1), V3.clamp(lx * 1.5f, -1, 1)};
    }

    /** Dodges a ship that is about to cross the nose. Head on, both pass on their own right. Null if there is none. */
    private static float[] passShips(World w, Ship s, V3 way) {
        for (Ship o : w.ships) {
            // Beyond 400 meters they are too far apart to meet within a second.
            if (o == s || !o.alive || !o.active || o.pos.dist2(s.pos) > 400 * 400) {
                continue;
            }
            boolean friend = o.team == s.team;
            float ox = o.pos.x - s.pos.x, oy = o.pos.y - s.pos.y, oz = o.pos.z - s.pos.z;
            float vx = o.vel.x - s.vel.x, vy = o.vel.y - s.vel.y, vz = o.vel.z - s.vel.z;
            float sp2 = vx * vx + vy * vy + vz * vz, soon = sp2 < 1 ? -1 : -(ox * vx + oy * vy + oz * vz) / sp2;
            // A person who means to ram can catch them out.
            float sees = friend ? .6f : o.human ? SEES * s.aim : .9f;
            if (soon <= 0 || soon > sees) {
                continue;
            }
            V3 miss = new V3(ox + vx * soon, oy + vy * soon, oz + vz * soon);
            float m = miss.len();
            if (m > (friend ? 14 : 24)) {
                continue;
            }
            V3 side = m > 5 ? miss.times(-1 / m) : s.rot.right();
            return steer(s, s.pos.plus(way.times(80)).plus(side.times(160)));
        }
        return null;
    }

    /** Turns along a wall of the zone in time, and back in. Null if none is close. */
    private static float[] turnAtWall(World w, Ship s, V3 way) {
        float[] lim = w.collisions.zone(), p = {s.pos.x, s.pos.y, s.pos.z}, v = {way.x, way.y, way.z};
        float far = 40 + s.speed * 1.1f;
        boolean wall = false;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(p[i] + v[i] * far) > lim[i] - 15 && p[i] * v[i] > 0) {
                wall = true;
                v[i] = (p[i] > 0 ? -1 : 1) * (.1f + .6f * Math.abs(v[i]));
            }
        }
        return wall ? steer(s, s.pos.plus(new V3(v[0], v[1], v[2]).times(300))) : null;
    }
}
