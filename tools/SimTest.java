import io.github.lionblaze55.cobaltwing.content.*;
import io.github.lionblaze55.cobaltwing.core.*;
import io.github.lionblaze55.cobaltwing.core.World.*;

/** Headless checks: bots fly, fight and finish every mode and mission without help. */
public class SimTest {
    static int fails = 0;

    // ---- Helpers ----

    static void check(boolean ok, String msg) {
        System.out.println((ok ? "ok   " : "FAIL ") + msg);
        if (!ok) {
            fails++;
        }
    }

    static void nanCheck(World w, String label) {
        for (Ship s : w.ships) {
            if (s.alive && (Float.isNaN(s.pos.x) || Float.isNaN(s.rot.w) || Float.isNaN(s.vel.y))) {
                check(false, label + " NaN in ship " + s.name);
                return;
            }
        }
    }

    static World pvp(int mode, int env, long seed) {
        Config c = new Config();
        c.mode = mode;
        c.env = env;
        c.seed = seed;
        c.timeLimit = 300;
        for (int i = 0; i < 8; i++) {
            Loadout l = new Loadout(
                    i % 4, i % 3, i % 3, ShipModule.SHIELD, ShipModule.BURNER, ShipModule.CLOAK, ShipModule.BATTERY);
            l.fighter = i >= 4;
            c.roster.add(new Slot("BOT" + i, i % 2, l, true));
        }
        return new World(c, true);
    }

    static World solo(int mission) {
        return solo(mission, 5);
    }

    static World solo(int mission, int seed) {
        Config c = new Config();
        c.mode = World.MODE_CAMPAIGN;
        c.mission = mission;
        c.seed = seed;
        c.roster.add(new Slot("P", 0, new Loadout(1, 0, 0), false));
        World w = new World(c, true);
        w.ships.get(0).lives = 3;
        return w;
    }

    static Body find(World w, int kind) {
        for (Body b : w.bodies) {
            if (b.kind == kind && b.alive) {
                return b;
            }
        }
        return null;
    }

    // ---- The dreadnought and the citadel ----

    /** The dreadnought: solid, with a trench you can fly, a reactor that opens when the engines go, and a breakup. */
    static void capital() {
        World w = solo(17);
        Ship p = w.ships.get(0);
        Body h = w.dreadnought.hull(), core = find(w, Body.REACTOR);
        for (Ship s : w.ships) {
            if (s != p) {
                s.active = false;
                s.alive = false;
            }
        }
        w.wave = 9; // No fighters: this is about the ship.
        for (Body b : w.bodies) {
            if (b.kind == Body.TURRET) {
                b.alive = false;
            }
        }
        // Down the trench, bow to stern, on a level course.
        final float S = Dreadnought.SCALE;
        float floor = 999, wall = 0;
        float hull = p.hull + p.shield;
        p.pos.set(h.pos.plus(h.rot.rot(0, 14 * S, -190 * S)));
        p.yaw = h.yaw + 3.14159f;
        p.pitch = 0;
        p.rot.set(Quat.yawPitchBank(p.yaw, 0, 0));
        p.vel.set(p.rot.forward().times(90));
        p.speed = 90;
        for (int t = 0; t < 500; t++) {
            float[] st = Bot.steer(p, h.pos.plus(h.rot.rot(0, 14 * S, 118 * S)));
            p.in.pitch = st[0];
            p.in.roll = st[1];
            p.in.throttle = .5f;
            p.in.buttons = 0;
            w.step();
            V3 q = h.rot.conj().rot(p.pos.minus(h.pos));
            if (q.z > 100 * S) {
                break;
            }
            floor = Math.min(floor, q.y);
            wall = Math.max(wall, Math.abs(q.x));
        }
        check(
                p.hull + p.shield >= hull - 1 && floor > 2 * S && wall < 16 * S,
                String.format("Dreadnought trench can be flown (lowest %.0f, widest %.0f)", floor, wall));
        // Flying straight at the side: stopped, not swallowed.
        float inside = 0;
        p.pos.set(h.pos.plus(h.rot.rot(100 * S, -5 * S, 30 * S)));
        V3 aim = h.rot.rot(-1, 0, 0);
        p.yaw = (float) Math.atan2(-aim.x, -aim.z);
        p.rot.set(Quat.yawPitchBank(p.yaw, 0, 0));
        p.vel.set(p.rot.forward().times(140));
        p.speed = 140;
        for (int t = 0; t < 180; t++) {
            p.in.pitch = p.in.roll = 0;
            p.in.throttle = 1;
            w.step();
            V3 q = h.rot.conj().rot(p.pos.minus(h.pos));
            if (Math.abs(q.y + 5 * S) < 6 * S && Math.abs(q.z) < 195 * S) {
                inside = Math.max(inside, 40 * S - Math.abs(q.x));
            }
        }
        check(inside < 1, "Dreadnought hull is solid (at most " + inside + "m inside)");
        scrapes(w, p, h);
        // Bolts stop at the hull, and the reactor shrugs them off until the engines are gone.
        V3 above = core.pos.plus(h.rot.rot(0, 60, 0));
        float hp = core.hp;
        w.weapons.shoot(above, new V3(0, -460, 0), 50, 1, 0, 0, 0);
        for (int t = 0; t < 20; t++) {
            w.step();
        }
        check(core.guarded && core.hp == hp, "Reactor is shielded while the engines run");
        V3 side = h.pos.plus(h.rot.rot(75 * S, -5 * S, 0)), in = h.rot.rot(-460, 0, 0);
        int last = w.eventSeq;
        w.weapons.shoot(side, in, 50, 1, 0, 0, 0);
        for (int t = 0; t < 30; t++) {
            w.step();
        }
        boolean struck = false;
        for (Event e : w.events) {
            if (e.seq > last && e.type == Event.HIT && e.a == 0) {
                struck = true;
            }
        }
        check(struck, "Shots stop at the hull");
        for (Body b : w.bodies) {
            if (b.kind == Body.ENGINE) {
                for (int i = 0; i < 20 && b.alive; i++) {
                    w.weapons.shoot(b.pos.plus(h.rot.rot(0, 0, 60)), h.rot.rot(0, 0, -460), 50, 1, 0, 0, 0);
                    for (int t = 0; t < 12; t++) {
                        w.step();
                    }
                }
            }
        }
        check(find(w, Body.ENGINE) == null && !core.guarded, "Engines can be shot out, and that opens the reactor");
        for (int t = 0; t < 60 * 15; t++) {
            w.step();
        }
        check(h.speed < 1, "Without engines it drifts to a stop (" + h.speed + " m/s)");
        for (int i = 0; i < 40 && core.alive; i++) {
            w.weapons.shoot(core.pos.plus(h.rot.rot(0, 60, 0)), new V3(0, -460, 0), 50, 1, 0, 0, 0);
            for (int t = 0; t < 12; t++) {
                w.step();
            }
        }
        check(!core.alive && h.alive && w.state == World.RUNNING, "Killing the reactor starts the breakup");
        p.pos.set(h.pos.plus(new V3(0, 400, 0)));
        int t = 0;
        while (w.state == World.RUNNING && t++ < 600) {
            w.step();
        }
        check(
                !h.alive && w.state == World.TEAM0_WON && t > 300 && t < 420,
                "It burns for six seconds, breaks up, and the mission is won");
    }

    /** Banging along the trench walls must not throw the nose around: that reads as the ship flipping by itself. */
    static void scrapes(World w, Ship p, Body h) {
        final float S = Dreadnought.SCALE;
        for (int f = 0; f < 2; f++) {
            p.loadout.fighter = f == 1;
            p.setLoadout(p.loadout);
            float jump = 0, over = 1;
            int touches = 0;
            for (int run = 0; run < 24; run++) {
                p.alive = true;
                p.hull = p.st.hull;
                p.kickYaw = p.kickPitch = 0;
                p.in.buttons = 0;
                p.pos.set(h.pos.plus(h.rot.rot((run % 5 - 2) * 4 * S, 12 * S, (-180 + run * 8) * S)));
                p.yaw = h.yaw + 3.14159f + (run - 11.5f) * .09f;
                p.pitch = (run % 4 - 1.5f) * .2f;
                p.bank = 0;
                p.speed = p.st.speed;
                p.rot.set(Quat.yawPitchBank(p.yaw, p.pitch, 0));
                p.vel.set(p.rot.forward().times(p.speed));
                for (int t = 0; t < 240; t++) {
                    V3 was = p.rot.forward();
                    p.hull = p.st.hull;
                    float sp = p.vel.len();
                    p.in.pitch = p.in.roll = 0;
                    p.in.throttle = .8f;
                    w.step();
                    jump = Math.max(jump, (float) Math.toDegrees(Math.acos(Math.min(1, was.dot(p.rot.forward())))));
                    if (f == 0) {
                        over = Math.min(over, p.rot.up().y);
                    }
                    if (p.vel.len() < sp * .8f) {
                        touches++;
                    }
                }
            }
            check(
                    jump < 4.5f && touches > 5 && over > 0,
                    String.format(
                            "%s: %d hard knocks in the trench turn the nose at most %.1f degrees a frame",
                            f == 1 ? "Fighter" : "Interceptor", touches, jump));
        }
        p.loadout.fighter = false;
        p.setLoadout(p.loadout);
        p.alive = true;
        p.hull = p.st.hull;
        p.shield = p.st.shield;
    }

    /** Flying straight into the big things: nothing gets inside, it hurts, and at full boost it can be the end. */
    static void ramming() {
        int[][] what = {{15, Body.HULL}, {10, Body.TRANSPORT}, {14, Body.FRIGATE}, {17, Body.CAPITAL}};
        String[] names = {"the citadel and its forts", "freighters", "frigates", "the dreadnought"};
        for (int k = 0; k < what.length; k++) {
            for (int boost = 0; boost < 2; boost++) {
                java.util.Random r = new java.util.Random(3);
                float deep = 0, cost = 0;
                int crashes = 0, runs = 30;
                for (int run = 0; run < runs; run++) {
                    World w = solo(what[k][0]);
                    Ship p = w.ships.get(0);
                    Body b = null;
                    int skip = run % 9;
                    for (Ship s : w.ships) {
                        if (s != p) {
                            s.active = false;
                            s.alive = false;
                        }
                    }
                    for (Body o : w.bodies) {
                        if (o.kind == what[k][1] && (b == null || o.kind == Body.HULL && skip-- > 0)) {
                            b = o;
                        }
                    }
                    V3 d = new V3(r.nextFloat() - .5f, (r.nextFloat() - .5f) * .8f, r.nextFloat() - .5f).norm();
                    p.pos.set(b.pos.plus(d.times(k == 3 ? 700 : b.radius + 220)));
                    V3 f = b.pos.minus(p.pos).norm();
                    p.yaw = (float) Math.atan2(-f.x, -f.z);
                    p.pitch = (float) Math.asin(f.y);
                    p.bank = 0;
                    p.rot.set(Quat.yawPitchBank(p.yaw, p.pitch, 0));
                    p.speed = p.st.speed;
                    p.vel.set(f.times(p.speed));
                    for (int t = 0; t < 600 && p.alive; t++) {
                        // Hold fire
                        for (Body o : w.bodies) {
                            o.cd = 9;
                        }
                        float had = p.shield + p.hull;
                        p.in.pitch = p.in.roll = 0;
                        p.in.throttle = 1;
                        p.fuel = 1;
                        p.in.buttons = boost == 1 ? Input.BOOST : 0;
                        w.step();
                        float[] h = w.collisions.hullTouch(b, p.pos, 0);
                        if (h != null) {
                            deep = Math.max(deep, h[3]);
                        }
                        float lost = p.alive ? had - p.shield - p.hull : had;
                        if (lost > 12) {
                            crashes++;
                            cost += lost;
                            break;
                        }
                    }
                }
                check(
                        deep < 1 && crashes > runs * .8f && cost / crashes > (boost == 1 ? 110 : 50),
                        String.format(
                                "Ramming %s at %s: %d of %d crash, for %.0f of 190 on average",
                                names[k], boost == 1 ? "full boost" : "cruising speed", crashes, runs, cost / crashes));
            }
        }
    }

    /**
     * The citadel's core can't be touched until its turrets are gone, and you hear of a lock before a missile can come.
     */
    static void coreAndLocks() {
        World w = solo(16);
        Ship p = w.ships.get(0);
        Body core = find(w, Body.CORE);
        w.wave = 9;
        for (Ship s : w.ships) {
            if (s != p) {
                s.active = false;
                s.alive = false;
            }
        }
        boolean early = false;
        int guns = w.coreTurrets();
        for (Body b : w.bodies) {
            if (b.kind == Body.TURRET) {
                p.pos.set(0, 900, 0);
                p.hull = p.st.hull;
                w.weapons.shoot(core.pos.plus(new V3(0, 50, 0)), new V3(0, -460, 0), 50, 2, 0, 0, 0);
                for (int t = 0; t < 30; t++) {
                    w.step();
                }
                early |= core.hp < core.maxHp || !core.guarded;
                b.alive = false;
            }
        }
        w.step();
        w.weapons.shoot(core.pos.plus(new V3(0, 50, 0)), new V3(0, -460, 0), 50, 2, 0, 0, 0);
        for (int t = 0; t < 30; t++) {
            w.step();
        }
        check(
                guns == 6 && !early && core.hp < core.maxHp,
                "The core is shielded until its " + guns + " turrets are gone");

        w = solo(4);
        p = w.ships.get(0);
        for (int t = 0; t < 300; t++) {
            w.step();
        }
        Ship e = null;
        for (Ship s : w.ships) {
            if (s != p) {
                s.alive = false;
                if (s.team == 1 && e == null) {
                    e = s;
                }
            }
        }
        e.setLoadout(new Loadout(ShipClass.RAIDER, 0, Secondary.MISSILE));
        e.alive = e.active = true;
        e.ammo = 5;
        e.lockT = 0;
        e.missileCd = 0;
        p.calmT = 0;
        int heard = -1, can = -1;
        for (int t = 0; t < 180 && can < 0; t++) {
            e.pos.set(p.pos.plus(p.rot.rot(0, 0, 400)));
            e.rot.set(p.rot);
            e.yaw = p.yaw;
            e.pitch = p.pitch;
            e.bank = p.bank;
            w.step();
            if (heard < 0 && w.targeting.lockingOn(p) == e) {
                heard = t;
            }
            if (e.lockT >= 1) {
                can = t;
            }
        }
        check(
                heard >= 0 && can - heard > 30,
                String.format("A lock on you is noticed %.2f seconds before it is complete", (can - heard) / 60f));
        e.rot.set(p.rot.mul(Quat.axis(0, 1, 0, 2)));
        e.yaw = p.yaw + 2;
        e.lockT = 1;
        for (int t = 0; t < 30; t++) {
            e.pos.set(p.pos.plus(p.rot.rot(0, 0, 400)));
            w.step();
        }
        check(w.targeting.lockingOn(p) == null, "And the warning ends when it loses sight of you");
    }

    // ---- Computer pilots and survival ----

    /**
     * A crowd of missile carriers takes turns at a person: one lock at a time, a break after each missile, a roll
     * always ready.
     */
    static void pressure() {
        for (int diff = 0; diff < 3; diff++) {
            int shots = 0, bare = 0, two = 0;
            float closest = 999, minutes = 0;
            for (int seed = 0; seed < 9; seed++) {
                Config c = new Config();
                c.mode = World.MODE_CAMPAIGN;
                c.mission = 13;
                c.seed = seed;
                c.difficulty = diff;
                c.roster.add(new Slot("P", 0, new Loadout(1, 0, 0, ShipModule.SHIELD), true));
                World w = new World(c, true);
                Ship p = w.ships.get(0);
                p.human = true;
                p.lives = 9;
                java.util.HashSet<Missile> seen = new java.util.HashSet<>();
                float last = -99;
                for (int t = 0; t < 60 * 120 && w.state == World.RUNNING; t++) {
                    w.step();
                    if (!p.alive) {
                        last = -99;
                        continue;
                    }
                    minutes += 1 / 3600f;
                    int on = 0;
                    for (Ship s : w.ships) {
                        if (s.alive && s.active && s.team == 1 && s.target == p.id && s.lockT > .1f) {
                            on++;
                        }
                    }
                    if (on > 1) {
                        two++;
                    }
                    for (Missile m : w.missiles) {
                        if (m.target == p.id && seen.add(m)) {
                            shots++;
                            if (p.evades < 1) {
                                bare++;
                            }
                            if (last > 0) {
                                closest = Math.min(closest, w.time - last);
                            }
                            last = w.time;
                        }
                    }
                }
            }
            check(
                    two == 0 && shots > 5 && bare <= shots / 10 && closest >= Difficulty.ALL[diff].calm * .99f,
                    String.format(
                            "%s: %.1f missiles a minute at you in Canyon Sweep, never closer than %.0f s, with a roll"
                                    + " ready for %d of %d",
                            Difficulty.ALL[diff].name, shots / minutes, closest, shots - bare, shots));
        }
    }

    static void upgrades() {
        Config c = new Config();
        c.mode = World.MODE_SURVIVAL;
        c.env = 0;
        c.seed = 9;
        c.roster.add(new Slot("P", 0, new Loadout(1, 0, 0), false));
        c.roster.add(new Slot("B", 0, new Loadout(2, 0, 0), true));
        World w = new World(c, true), twin = new World(c, false);
        Ship p = w.ships.get(0);
        while (w.wave == 0) {
            w.step();
        }
        int waves = 0, distinct = 0, right = 0;
        boolean boss = false;
        for (int k = 0; k < 11; k++) {
            for (int g = 0; g < 400 && !w.survival.waveClear(); g++) {
                for (Ship s : w.ships) {
                    if (s.team == 1 && s.alive) {
                        w.damage.hurt(s, 1e6f, 0, false);
                    }
                }
                if (w.dreadnought.hull().alive) {
                    boss = true;
                    for (Body b : w.bodies) {
                        if (b.parent >= 0 && b.alive && !b.guarded) {
                            b.hp = 1;
                            w.weapons.shoot(b.pos.plus(new V3(0, .5f, 0)), new V3(0, -60, 0), 50, 1, 0, 0, 0);
                        }
                    }
                }
                p.alive = true;
                p.hull = p.st.hull;
                p.pos.set(900, 900, 900);
                w.step();
                if (g > 40) {
                    for (int z = 0; z < 5; z++) {
                        w.step();
                    }
                }
            }
            w.step();
            if (!w.survival.perkOpen(p)) {
                break;
            }
            int[] o = w.survival.offers(p);
            twin.wave = w.wave;
            System.arraycopy(p.perks, 0, twin.ships.get(0).perks, 0, Perk.ALL.length);
            if (java.util.Arrays.equals(o, twin.survival.offers(twin.ships.get(0)))) {
                right++;
            }
            if (o[0] != o[1] && o[1] != o[2] && o[0] != o[2]) {
                distinct++;
            }
            int had = p.perks[o[1]];
            p.in.pick = 2;
            p.in.pickWave = w.wave;
            w.step();
            waves++;
            if (p.perks[o[1]] != had + 1) {
                check(false, "Pick " + k + " was not applied");
                break;
            }
            int now = w.wave;
            for (int t = 0; t < 60 * 14 && w.wave == now; t++) {
                w.step();
            }
        }
        int total = 0;
        for (int v : p.perks) {
            total += v;
        }
        int bot = 0;
        for (int v : w.ships.get(1).perks) {
            bot += v;
        }
        check(
                waves >= 10 && distinct == waves && right == waves,
                "Survival offers three different upgrades a wave, the same on host and client (" + waves + " waves)");
        check(total == waves && bot >= waves - 1, "Pilots collect their upgrades (" + total + ", bot " + bot + ")");
        check(boss, "A dreadnought joins every fifth wave");
        Stats st = p.st;
        Stats base = new Stats(p.loadout);
        check(
                st.hull >= base.hull
                        && st.shield >= base.shield
                        && st.gunRate * st.gunDamage * st.speed * st.boostTime * st.ammo * st.hull * st.shield
                                > base.speed * base.boostTime * base.ammo * base.hull * base.shield,
                "Upgrades make the ship better");
        // Nobody picks: the first is given, and the game goes on.
        int before = 0;
        for (int v : p.perks) {
            before += v;
        }
        for (int g = 0; g < 400 && !w.survival.perkOpen(p); g++) {
            for (Ship s : w.ships) {
                if (s.team == 1 && s.alive) {
                    w.damage.hurt(s, 1e6f, 0, false);
                }
            }
            if (w.dreadnought.hull().alive) {
                for (Body b : w.bodies) {
                    b.alive = false;
                }
            }
            p.alive = true;
            p.hull = 50;
            w.step();
        }
        p.in.pick = 0;
        int now = w.wave;
        for (int t = 0; t < 60 * 16 && w.wave == now; t++) {
            w.step();
        }
        int after = 0;
        for (int v : p.perks) {
            after += v;
        }
        check(w.wave == now + 1 && after == before + 1, "An ignored offer picks itself and the next wave starts");
    }

    static void orders() {
        Config c = new Config();
        c.mode = World.MODE_TDM;
        c.env = 0;
        c.seed = 4;
        c.scoreLimit = 99;
        c.roster.add(new Slot("P", 0, new Loadout(1, 0, 0), false));
        for (int i = 0; i < 3; i++) {
            c.roster.add(new Slot("W" + i, 0, new Loadout(1, 0, 0), true));
        }
        for (int i = 0; i < 4; i++) {
            c.roster.add(new Slot("E" + i, 1, new Loadout(1, 0, 0), true));
        }
        World w = new World(c, true);
        Ship p = w.ships.get(0);
        for (int i = 0; i < 4; i++) {
            Ship e = w.ships.get(4 + i);
            e.bot = false;
            e.pos.set(-300 + i * 200, 0, -300);
            e.in.throttle = 0;
        }
        p.target = 7;
        p.in.buttons = Input.ORDER;
        p.rot.set(Quat.yawPitchBank(0, 0, 0));
        p.pos.set(300, 0, 300);
        w.step();
        p.in.buttons = 0;
        for (int t = 0; t < 70; t++) {
            w.step();
        }
        int on = 0;
        for (int i = 1; i <= 3; i++) {
            if (w.ships.get(i).goal == w.orders.target[0]) {
                on++;
            }
        }
        check(
                w.orders.given[0] == Orders.ATTACK && on == 3,
                "ATTACK sends every wingman at your target (" + on + " of 3)");
        // Regroup, with the enemy far off: they come and stay close.
        for (int i = 0; i < 4; i++) {
            w.ships.get(4 + i).active = false;
        }
        for (int i = 0; i < 4; i++) {
            w.ships.get(4 + i).alive = false;
        }
        w.step();
        while (w.orders.given[0] != Orders.REGROUP) {
            p.in.buttons = Input.ORDER;
            w.step();
            p.in.buttons = 0;
            w.step();
        }
        // Room to fly without meeting a wall.
        p.in.throttle = .6f;
        p.pos.set(-400, 0, 900);
        p.yaw = p.pitch = 0;
        p.rot.set(Quat.yawPitchBank(0, 0, 0));
        for (int t = 0; t < 60 * 20; t++) {
            p.in.roll = t % 600 < 150 ? .5f : 0;
            w.step();
        }
        float worst = 0;
        for (int t = 0; t < 60 * 10; t++) {
            w.step();
            if (t % 60 == 0) {
                for (int i = 1; i <= 3; i++) {
                    worst = Math.max(worst, w.ships.get(i).pos.dist(p.pos));
                }
            }
        }
        check(worst < 260, "REGROUP keeps wingmen in formation (at most " + (int) worst + "m away)");
        check(
                !w.comm.isEmpty() && w.comm.get(w.comm.size() - 1).startsWith("W"),
                "A wingman answers: " + w.comm.get(w.comm.size() - 1));
    }

    // ---- Every mode from start to end ----

    /** Who comes back after being shot down, and what a tie is. */
    static void endings() {
        for (int mode = 1; mode <= 5; mode++) {
            Config c = new Config();
            c.mode = mode;
            c.env = 0;
            c.seed = 3;
            for (int i = 0; i < 4; i++) {
                c.roster.add(new Slot("P" + i, mode == World.MODE_SURVIVAL ? 0 : i % 2, new Loadout(1, 0, 0), i > 0));
            }
            World w = new World(c, true);
            Ship p = w.ships.get(0);
            for (int t = 0; t < 60; t++) {
                w.step();
            }
            w.damage.hurt(p, 1e6f, -1, false);
            boolean back = false;
            for (int t = 0; t < 60 * 95 && !back; t++) {
                w.step();
                back = p.alive;
            }
            check(back, World.MODE_NAMES[mode] + ": a pilot who is shot down flies again");
            if (mode == World.MODE_SURVIVAL || mode == World.MODE_DUEL) {
                continue;
            }
            w = new World(c, true);
            for (Ship s : w.ships) {
                s.active = false;
            }
            w.timeLeft = .5f;
            for (int t = 0; t < 60; t++) {
                w.step();
            }
            check(w.state == World.DRAW, World.MODE_NAMES[mode] + ": a tie at full time is a draw");
        }
    }

    static void modes() {
        for (int e : new int[] {0, 1, 6, 7}) {
            World w = pvp(World.MODE_KOTH, e, 40 + e);
            int t = 0;
            float far = -9999;
            while (w.state == World.RUNNING && t < 60 * 300) {
                w.step();
                t++;
                far = Math.max(
                        far,
                        Math.max(Math.abs(w.hill.pos.x), Math.abs(w.hill.pos.z))
                                + Hill.RADIUS
                                - w.collisions.zone()[0]);
            }
            nanCheck(w, "KOTH");
            check(
                    w.score[0] + w.score[1] > 40 && far < 0,
                    String.format(
                            "King of the hill in %s: %d-%d after %ds",
                            Env.ALL[e].name, w.score[0], w.score[1], t / 60));
        }
        World w = pvp(World.MODE_DUEL, 0, 8);
        for (int i = 2; i < 8; i++) {
            w.ships.get(i).active = false;
            w.ships.get(i).alive = false;
        }
        int t = 0;
        while (w.state == World.RUNNING && t < 60 * 900) {
            w.step();
            t++;
        }
        nanCheck(w, "DUEL");
        check(
                w.state != World.RUNNING && Math.max(w.score[0], w.score[1]) == 3,
                String.format("A duel goes to three rounds: %d-%d in %ds", w.score[0], w.score[1], t / 60));
    }

    static void daily() {
        boolean same = true, repeat = false;
        java.util.HashSet<Integer> twists = new java.util.HashSet<>(), envs = new java.util.HashSet<>();
        int pt = -1, pe = -1;
        for (long d = 20000; d < 20800; d++) {
            Daily a = new Daily(d), b = new Daily(d);
            same &= a.twist == b.twist
                    && a.env == b.env
                    && a.mission.name.equals(b.mission.name)
                    && (a.loaner == null || a.loaner.encode().equals(b.loaner.encode()));
            repeat |= a.twist == pt || a.env == pe;
            pt = a.twist;
            pe = a.env;
            twists.add(a.twist);
            envs.add(a.env);
        }
        check(
                same && !repeat && twists.size() == 7 && envs.size() == Env.ALL.length,
                "Daily patrol is the same everywhere, and never repeats a twist or arena two days running");
        int won = 0, played = 0, least = 1 << 30;
        for (long d = 20450; d < 20464; d++) {
            Daily day = new Daily(d);
            World w = new World(day.config("BOT", new Loadout(1, 0, 0, ShipModule.SHIELD, ShipModule.BURNER)), true);
            Ship p = w.ships.get(0);
            p.lives = 1;
            p.bot = true;
            p.human = true;
            int t = 0;
            while (w.state == World.RUNNING && t < 60 * 400) {
                w.step();
                t++;
            }
            nanCheck(w, "Daily");
            played++;
            if (w.state == World.TEAM0_WON) {
                won++;
            }
            least = Math.min(least, Daily.score(w, p, w.state == World.TEAM0_WON));
            System.out.printf(
                    "     daily %-18s %-15s %-14s %-4s %3ds score %d%n",
                    day.mission.name,
                    Env.ALL[day.env].name,
                    Daily.TWIST_NAMES[day.twist],
                    w.state == World.TEAM0_WON ? "win" : "lost",
                    t / 60,
                    Daily.score(w, p, w.state == World.TEAM0_WON));
        }
        check(won >= 2 && won < played, "Daily patrols can be won and lost (bot pilot " + won + "/" + played + ")");
    }

    // ---- Weapons ----

    /**
     * Shots bend toward an enemy you nearly aim at, by part of the way, for people only. The ship itself never turns.
     */
    static void softLock() {
        float[] off = {2, 5, 9, 2, 0};
        String[] what = {
            "A near miss bends halfway",
            "A wider one bends less",
            "A wild shot flies straight",
            "Computer pilots get no help",
            ""
        };
        float[] bent = new float[5];
        boolean still = true;
        int hits = 0;
        for (int k = 0; k < 4; k++) {
            World w = solo(3);
            Ship p = w.ships.get(0);
            p.bot = k == 3;
            p.human = k != 3;
            for (Ship s : w.ships) {
                if (s != p) {
                    s.active = false;
                    s.alive = false;
                }
            }
            Ship e = w.addShip("E", 1, new Loadout(1, 0, 0), false);
            e.human = false;
            w.spawner.spawn(e, true);
            double a = Math.toRadians(off[k]);
            V3 f = p.rot.forward(), side = p.rot.right();
            e.pos.set(p.pos.plus(f.times(350 * (float) Math.cos(a))).plus(side.times(350 * (float) Math.sin(a))));
            e.vel.set(p.vel);
            if (k == 3) {
                check(w.targeting.assist(p, e.id) == 0, what[3]);
                continue;
            }
            p.in.pitch = p.in.roll = 0;
            p.in.buttons = Input.FIRE;
            w.step();
            V3 v = w.bolts.get(w.bolts.size() - 1).vel.minus(p.vel).norm();
            bent[k] = (float) Math.toDegrees(Math.asin(v.dot(side)));
            still &= p.rot.forward().dot(f) > .999999f;
        }
        check(bent[0] > .8f && bent[0] < 1.3f, what[0] + " (" + bent[0] + " of 2 degrees)");
        check(bent[1] > .5f && bent[1] < 2, what[1] + " (" + bent[1] + " of 5 degrees)");
        check(Math.abs(bent[2]) < .1f, what[2] + " (" + bent[2] + ")");
        check(still, "The gun assist never turns the ship");
    }

    /**
     * Missiles from every side: flying straight never saves you, hard turns do some of the time, with boost more often.
     */
    static void missileSides() {
        for (int who = 0; who < 4; who++) { // Computer pilots at each difficulty, then a person
            int[] hit = new int[3];
            for (int k = 0; k < 3; k++) {
                for (int n = 0; n < 60; n++) {
                    Config c = new Config();
                    c.mode = World.MODE_CAMPAIGN;
                    c.mission = 4;
                    c.seed = n;
                    c.difficulty = Math.min(2, who);
                    c.roster.add(new Slot("P", 0, new Loadout(1, 0, 0), false));
                    World w = new World(c, true);
                    Ship p = w.ships.get(0);
                    for (int t = 0; t < 120; t++) {
                        w.step();
                    }
                    w.rocks.clear();
                    w.missiles.clear();
                    Ship e = null;
                    for (Ship s : w.ships) {
                        if (s != p) {
                            s.active = s.alive = false;
                            if (s.team == 1 && e == null) {
                                e = s;
                            }
                        }
                    }
                    e.bot = who < 3;
                    p.pos.set(0, 0, 0);
                    double a = n * 2.39996;
                    float d = 280 + n * 137 % 420;
                    V3 o = p.rot.forward()
                            .times((float) Math.cos(a) * d)
                            .plus(p.rot.right().times((float) Math.sin(a) * d))
                            .plus(new V3(0, n * 53 % 160 - 80, 0));
                    Missile m = new Missile();
                    m.owner = e.id;
                    m.team = 1;
                    m.target = p.id;
                    m.life = 7;
                    m.dmg = 1;
                    m.pos.set(p.pos.plus(o));
                    m.vel.set(o.times(-130 / o.len()));
                    w.missiles.add(m);
                    boolean got = false;
                    int side = 0, seq = 0;
                    for (Event v : w.events) {
                        seq = v.seq;
                    }
                    for (int t = 0; t < 430 && w.missiles.contains(m); t++) {
                        boolean near = k > 0 && m.pos.dist(p.pos) < 260;
                        if (near && side == 0) {
                            side = m.pos.minus(p.pos).dot(p.rot.right()) >= 0 ? 1 : -1;
                        }
                        e.alive = true;
                        p.fuel = 1;
                        p.hull = p.st.hull;
                        p.shield = p.st.shield;
                        p.in.throttle = 1;
                        p.in.roll = near ? side : 0;
                        p.in.pitch = near ? .6f : 0;
                        p.in.buttons = near && k == 2 ? Input.BOOST : 0;
                        w.step();
                        for (Event v : w.events) {
                            if (v.seq > seq) {
                                seq = v.seq;
                                if (v.type == Event.HIT && v.a == 3 && v.b == p.id) {
                                    got = true;
                                }
                            }
                        }
                    }
                    if (got) {
                        hit[k]++;
                    }
                }
            }
            String name = who < 3 ? Difficulty.ALL[who].name : "A person";
            check(
                    hit[0] == 60 && (who == 3 || hit[1] < 60 && hit[2] < hit[1] && hit[2] < 36),
                    name + "'s missiles from all sides, of 60: " + hit[0] + " hit someone flying straight, " + hit[1]
                            + " a hard turn, " + hit[2] + " with boost");
        }
    }

    /** The newest shot this ship fired. */
    static Bolt lastShot(World w, int id) {
        for (int i = w.bolts.size() - 1; i >= 0; i--) {
            if (w.bolts.get(i).owner == id) {
                return w.bolts.get(i);
            }
        }
        throw new IllegalStateException("Nothing fired");
    }

    /**
     * Two enemies that fly into each other both pay, more the faster they closed. Teammates only shove. Bots swerve.
     */
    static World pair(int teamB, float speed, float off) {
        Config c = new Config();
        c.mode = World.MODE_TDM;
        c.env = 0;
        c.scoreLimit = 99;
        c.roster.add(new Slot("A", 0, new Loadout(1, 0, 0), false));
        c.roster.add(new Slot("B", teamB, new Loadout(1, 0, 0), false));
        World w = new World(c, true);
        w.rocks.clear();
        for (int i = 0; i < 2; i++) {
            Ship s = w.ships.get(i);
            s.pos.set(i * off, 0, i == 0 ? 150 : -150);
            s.yaw = i == 0 ? 0 : (float) Math.PI;
            s.pitch = 0;
            s.rot.set(Quat.yawPitchBank(s.yaw, 0, 0));
            s.speed = speed;
            s.vel.set(s.rot.forward().times(speed));
        }
        return w;
    }

    /** Changing between interceptor and fighter in flight. */
    static void changeFlight() {
        World w = pair(1, 98, 40);
        Ship a = w.ships.get(0);
        float turn = a.st.turn, jump = 0, ahead = 0, up = 0;
        boolean faster = true, back = true;
        for (int t = 0; t < 60 * 10; t++) {
            boolean fighter = t >= 60 && t < 400;
            a.in.flight = fighter ? Input.FIGHTER : Input.INTERCEPTOR;
            a.in.roll = t > 120 && t < 330 ? 1 : 0;
            a.pos.set(0, 0, 0);
            w.ships.get(1).pos.set(0, 400, 900);
            Quat was = new Quat();
            was.set(a.rot);
            w.step();
            if (t == 60 || t >= 400) {
                jump = Math.max(jump, angle(was.right(), a.rot.right()));
                ahead = Math.max(ahead, angle(was.forward(), a.rot.forward()));
            }
            faster &= !fighter || Math.abs(a.st.turn / turn - 1.2f) < .001f;
            back &= fighter || a.st.turn == turn;
            up = a.rot.up().y;
        }
        check(faster && back, "A fighter turns 20% faster, and only while it is one");
        check(
                jump < 5 && ahead < 1 && up > .99f,
                "Changing moves nothing at once, and an interceptor rolls level again (" + jump + " degrees a frame)");
        check(!a.loadout.fighter, "And it leaves the hangar's choice alone");
    }

    private static float angle(V3 a, V3 b) {
        return (float) Math.toDegrees(Math.acos(Math.min(1, a.dot(b))));
    }

    /**
     * The player's ship with a railgun or other fit, and one or two enemies hanging still in front of it. Fires by
     * holding the missile button for some seconds. Returns the damage to each and the slugs used.
     */
    private static float[] slug(float hold, float off, boolean rock) {
        World w = pair(1, 0, 0);
        Ship a = w.ships.get(0), b = w.ships.get(1);
        a.setLoadout(new Loadout(1, 0, Secondary.RAIL));
        w.spawner.spawn(a, true);
        Ship c = w.addShip("C", 1, new Loadout(1, 0, 0), false);
        c.human = false;
        w.spawner.spawn(c, true);
        if (rock) {
            Rock r = new Rock();
            r.pos.set(new V3(0, 0, -300));
            r.radius = 30;
            w.rocks.add(r);
        }
        int had = a.ammo, guns = 0, seq = 0;
        float left = 0;
        for (int t = 0; t < 60 * 4; t++) {
            a.pos.set(0, 0, 0);
            a.yaw = a.pitch = a.bank = 0;
            a.rot.set(new Quat());
            b.pos.set(off, 0, -600);
            c.pos.set(off, 0, -900);
            b.regenDelay = c.regenDelay = 9;
            a.in.throttle = b.in.throttle = c.in.throttle = 0;
            a.in.buttons =
                    (t < Math.round(hold * 60) ? Input.MISSILE : 0) | (t > 5 && t < hold * 60 - 2 ? Input.FIRE : 0);
            w.step();
            for (Event v : w.events) {
                if (v.seq > seq) {
                    seq = v.seq;
                    guns += v.type == Event.SHOT && a.charge > 0 ? 1 : 0;
                }
            }
        }
        float full = b.st.hull + b.st.shield;
        return new float[] {full - b.hull - b.shield, full - c.hull - c.shield, had - a.ammo, guns, left};
    }

    static void railgun() {
        float[] early = slug(.8f, 0, false), perfect = slug(1.1f, 0, false), late = slug(1.8f, 0, false);
        check(early[0] == 0 && early[2] == 0, "Letting go of the railgun early costs nothing");
        check(
                Math.abs(perfect[0] - 180) < 1 && Math.abs(late[0] - 120) < 1 && perfect[2] == 1 && late[2] == 1,
                "A slug does 120, and 180 on time (" + late[0] + ", " + perfect[0] + ")");
        check(late[1] == late[0], "It goes through one ship and hits the next");
        check(late[3] == 0, "The guns rest while it charges");
        check(slug(1.1f, 13, false)[0] > 0 && slug(1.1f, 16, false)[0] == 0, "It has to be well aimed");
        check(slug(1.1f, 0, true)[0] == 0, "A rock stops it");
    }

    /** The railgun's help is half a degree, only for people, and its green means that it hits. */
    static void slugAim() {
        java.util.Random r = new java.util.Random(8);
        int[] shots = new int[2], hits = new int[2]; // White, green
        float widest = 0, widestBot = 0;
        for (int n = 0; n < 4000; n++) {
            World w = pair(1, 0, 0);
            Ship a = w.ships.get(0), b = w.ships.get(1);
            a.setLoadout(new Loadout(1, 0, Secondary.RAIL));
            w.spawner.spawn(a, true);
            boolean bot = n % 4 == 0;
            a.bot = bot;
            float far = 150 + r.nextFloat() * 1300, off = r.nextFloat() * 32, way = r.nextFloat() * 6.2832f;
            V3 at = new V3(off * (float) Math.cos(way), off * (float) Math.sin(way), -far);
            if (n % 3 == 0) { // Something that may be in the way
                Rock k = new Rock();
                k.radius = 10 + r.nextFloat() * 25;
                k.pos.set(new V3(r.nextFloat() * 60 - 30, r.nextFloat() * 60 - 30, -far * (.2f + .6f * r.nextFloat())));
                w.rocks.add(k);
            }
            float before = 0;
            int green = 0;
            for (int t = 0; t < 4; t++) {
                a.pos.set(0, 0, 0);
                a.vel.set(0, 0, 0);
                a.yaw = a.pitch = a.bank = 0;
                a.rot.set(new Quat());
                b.pos.set(at);
                b.vel.set(0, 0, 0);
                b.regenDelay = 9;
                if (t == 2) {
                    before = b.hull + b.shield;
                    a.charge = 2;
                    green = w.targeting.alive(a.target) && w.targeting.railOnCourse(a, a.target) ? 1 : 0;
                }
                a.in.buttons = 0;
                w.step();
            }
            boolean hit = b.hull + b.shield < before;
            shots[green]++;
            hits[green] += hit ? 1 : 0;
            if (hit && far > 500 && far < 600) {
                widest = bot ? widest : Math.max(widest, off);
                widestBot = bot ? Math.max(widestBot, off) : widestBot;
            }
        }
        check(
                shots[1] > 400 && hits[1] >= shots[1] * .985f && hits[0] <= shots[0] * .015f,
                "The railgun's green is a hit (" + hits[1] + " of " + shots[1] + "), and anything else a miss ("
                        + hits[0] + " of " + shots[0] + " hit)");
        check(
                widest > 11 && widest < 15.5f && widestBot < 9.5f,
                "Its help is small: 500 to 600 m away it hits " + widest + " m off, and " + widestBot
                        + " m off without help");
    }

    /** While a railgun charges, the marker goes to whoever it points at, not to the one marked before. */
    static void slugMark() {
        World w = pair(1, 0, 0);
        Ship a = w.ships.get(0), b = w.ships.get(1), c = w.addShip("C", 1, new Loadout(1, 0, 0), false);
        a.setLoadout(new Loadout(1, 0, Secondary.RAIL));
        w.spawner.spawn(a, true);
        w.spawner.spawn(c, true);
        int[] marked = new int[2];
        boolean green = false;
        for (int t = 0; t < 120; t++) {
            a.pos.set(0, 0, 0);
            a.yaw = a.pitch = a.bank = 0;
            a.rot.set(new Quat());
            b.pos.set(t < 30 ? 0 : 60, 0, -700);
            c.pos.set(t < 30 ? 900 : 0, 0, -300);
            b.vel.set(0, 0, 0);
            c.vel.set(0, 0, 0);
            a.in.buttons = t >= 40 ? Input.MISSILE : 0;
            w.step();
            if (t == 38) {
                marked[0] = a.target;
            }
        }
        marked[1] = a.target;
        green = w.targeting.railOnCourse(a, a.target);
        check(marked[0] == b.id && marked[1] == c.id && green, "A charging railgun marks the one it points at");
    }

    /** The heavy laser is so fast that it could skip over things. */
    static void lance() {
        int through = 0, shots = 0, hits = 0;
        for (int i = 0; i < 60; i++) {
            World w = pair(1, 0, 0);
            Ship a = w.ships.get(0), b = w.ships.get(1);
            a.setLoadout(new Loadout(1, Gun.LANCE, 0));
            boolean rock = i % 2 == 0;
            if (rock) {
                Rock r = new Rock();
                r.pos.set(new V3(0, 0, -200 - i * 3.7f));
                r.radius = 10;
                w.rocks.add(r);
            }
            for (int t = 0; t < 40; t++) {
                a.pos.set(0, 0, 0);
                a.yaw = a.pitch = a.bank = 0;
                a.rot.set(new Quat());
                a.vel.set(0, 0, 0);
                b.pos.set(0, 0, -700);
                b.vel.set(0, 0, 0);
                b.regenDelay = 9;
                a.in.throttle = b.in.throttle = 0;
                a.in.buttons = t == 1 ? Input.FIRE : 0;
                w.step();
            }
            boolean hit = b.hull + b.shield < b.st.hull + b.st.shield;
            shots += rock ? 0 : 1;
            hits += !rock && hit ? 1 : 0;
            through += rock && hit ? 1 : 0;
        }
        check(
                through == 0 && hits == shots,
                "The lance never skips a rock (" + through + "), and hits " + hits + " of " + shots
                        + " ships 700 m away");
    }

    /** Both tutorials, flown by someone who does what each lesson says, and by someone who does nothing at all. */
    static void lessons() {
        for (int m = Mission.BOOT_CAMP; m <= Mission.DOGFIGHTING; m++) {
            int finished = 0;
            float longest = 0, sum = 0;
            StringBuilder stuck = new StringBuilder();
            for (int seed = 0; seed < 12; seed++) {
                World w = solo(m, seed);
                w.ships.get(0).lives = -1;
                w.ships.get(0).in.flight = Input.INTERCEPTOR;
                float real = 0; // Lessons slow time down.
                while (w.state == World.RUNNING && real < 600) {
                    student(w, w.ships.get(0), seed);
                    w.step();
                    real += World.DT / w.school.pace;
                }
                finished += w.state == World.TEAM0_WON && !w.school.skipped ? 1 : 0;
                if (w.state == World.RUNNING) {
                    stuck.append(" ").append(w.school.lesson()).append(" ").append(w.school.done);
                }
                longest = Math.max(longest, real);
                sum += real;
            }
            check(
                    finished == 12 && sum / 12 < 240,
                    Mission.ALL[m].name + " can be finished, in " + (int) (sum / 12) + " s on average and "
                            + (int) longest + " s at most" + stuck);
            World w = solo(m);
            for (int t = 0; t < 60 * 12; t++) {
                w.step();
            }
            Ship p = w.ships.get(0);
            check(
                    w.state == World.RUNNING && w.school.at == 0 && p.alive,
                    Mission.ALL[m].name + " waits for a pilot who does nothing");
            for (int i = 0; i < w.school.count() && w.state == World.RUNNING; i++) {
                w.school.skip();
                w.step();
            }
            w.step();
            check(w.state == World.TEAM0_WON && w.school.skipped, "Every lesson can be skipped");
        }
        // Doing nothing about a missile gets you hit, and the lesson asks again without taking your ship.
        World w = solo(Mission.DOGFIGHTING);
        while (w.school.lesson() != Lesson.DODGE) {
            w.school.skip();
        }
        boolean told = false, slowed = false;
        for (int t = 0; t < 60 * 12; t++) {
            w.step();
            told |= w.school.part == 1;
            slowed |= w.school.rollNow && w.school.pace < .3f;
        }
        check(
                told && slowed && w.school.done == 0 && w.ships.get(0).deaths == 0,
                "Missiles that hit in the lesson don't count as dodged, and do no harm (" + w.school.done + ")");
    }

    /** Does what the lesson says, with a hand that is not very steady. */
    private static void student(World w, Ship p, int seed) {
        School s = w.school;
        Input in = p.in;
        float t = w.tick / 60f;
        in.buttons = 0;
        in.pitch = in.roll = 0;
        in.throttle = .7f;
        V3 to = s.gate;
        boolean marked = p.target >= 0 && w.targeting.alive(p.target);
        Lesson l = s.lesson();
        if (l == Lesson.DODGE) {
            if (s.rollNow) {
                in.buttons = w.tick % 8 < 4 ? Input.ROLL : 0;
            }
            return;
        }
        Ship foe = null;
        for (Ship o : w.ships) {
            if (o.alive && o.team != p.team && (foe == null || o.pos.dist(p.pos) < foe.pos.dist(p.pos))) {
                foe = o;
            }
        }
        if (to == null && foe != null) {
            to = l == Lesson.LOCK || l == Lesson.MISSILE ? foe.pos : w.targeting.intercept(p, foe.id);
            to = to == null ? foe.pos : to;
        }
        if (to != null) {
            float shake = to.dist(p.pos) * .02f;
            float[] stick = Bot.steer(
                    p,
                    to.plus(new V3((float) Math.sin(t * 2.1f + seed) * shake, (float) Math.sin(t * 1.7f) * shake, 0)));
            in.pitch = stick[0];
            in.roll = stick[1];
        }
        switch (l) {
            case SPEED -> in.throttle = s.part == 0 ? 0 : 1;
            case BOOST -> in.buttons = Input.BOOST;
            case HEAT ->
                in.buttons =
                        p.ventT <= 0 ? Input.FIRE : Weapons.canReset(p) && seed % 3 != 0 ? Input.RESET | Input.FIRE : 0;
            case MISSILE -> in.buttons = p.lockT >= 1 && w.tick % 8 == 0 ? Input.MISSILE : 0;
            case ROLL -> in.buttons = w.tick % 90 < 5 ? Input.ROLL : 0;
            case GUNS, LEAD, HUNT, FIGHT -> {
                boolean fire = marked && w.targeting.onCourse(p, p.target) && p.heat < .9f;
                in.buttons = fire ? Input.FIRE : 0;
                if (w.missiles.stream().anyMatch(x -> x.target == p.id && x.pos.dist(p.pos) < 200)) {
                    in.buttons |= w.tick % 8 < 4 ? Input.ROLL : 0;
                }
            }
            default -> {}
        }
    }

    /** A cloak ends with the first shot, a warhead hits a ship once, and a defense matrix softens it. */
    static void modules() {
        World w = pair(1, 0, 0);
        Ship a = w.ships.get(0), b = w.ships.get(1);
        a.setLoadout(new Loadout(1, 0, 0, ShipModule.CLOAK));
        w.spawner.spawn(a, true);
        a.in.buttons = Input.CLOAK;
        w.step();
        boolean hidden = a.cloaked();
        a.in.buttons = 0;
        for (int i = 0; i < 60; i++) {
            w.step();
        }
        hidden &= a.cloaked();
        a.in.buttons = Input.FIRE;
        w.step();
        check(hidden && !a.cloaked(), "A cloak hides a ship until it shoots");
        float[] took = new float[2];
        for (int matrix = 0; matrix < 2; matrix++) {
            b.setLoadout(new Loadout(3, 0, 0, matrix == 1 ? ShipModule.MATRIX : 0));
            w.spawner.spawn(b, true);
            Missile m = new Missile();
            m.owner = a.id;
            m.team = a.team;
            m.kind = Secondary.ANTIMATTER;
            m.target = -1;
            m.life = 5;
            m.dmg = Secondary.ALL[m.kind].damage;
            m.blast = Secondary.ALL[m.kind].blast;
            m.pos.set(b.pos);
            w.missiles.clear();
            w.missiles.add(m);
            a.in.buttons = 0;
            b.regenDelay = 9;
            w.step();
            took[matrix] = b.st.hull + b.st.shield - b.hull - b.shield;
        }
        check(
                Math.abs(took[0] - 110) < .1f && Math.abs(took[1] - 66) < .1f,
                "An anti-matter missile hits once for 110, and a defense matrix takes 40% off (" + took[0] + ", "
                        + took[1] + ")");
    }

    /** Torpedoes are for things that stand still. */
    static void torpedoes() {
        World w = pair(1, 0, 0);
        Ship a = w.ships.get(0);
        a.setLoadout(new Loadout(1, 0, Secondary.TORPEDO));
        w.spawner.spawn(a, true);
        w.ships.get(1).pos.set(0, 900, 900);
        Body t = w.addBody(Body.TURRET, 1, 0, 0, -400, 12, 3000, "T"),
                near = w.addBody(Body.TURRET, 1, 85, 0, -400, 12, 3000, "N");
        for (int i = 0; i < 60 * 8; i++) {
            a.pos.set(0, 2, 0);
            a.yaw = a.pitch = a.bank = 0;
            a.rot.set(new Quat());
            a.in.throttle = 0;
            a.in.buttons = i == 2 ? Input.MISSILE : 0;
            w.step();
        }
        check(
                3000 - t.hp >= 480 && 3000 - near.hp == 240,
                "A torpedo does double damage to a turret (" + (3000 - t.hp) + "), and to one beside it ("
                        + (3000 - near.hp) + ")");
    }

    // ---- The table after a match ----

    /** Everyone gets a line in the table, titles go to one pilot, and they are true. */
    static void remarks() {
        java.util.EnumMap<Remark, Integer> seen = new java.util.EnumMap<>(Remark.class);
        boolean all = true, once = true, fair = true;
        for (int m = 0; m < 6; m++) {
            Config c = new Config();
            c.mode = m % 3 == 0 ? World.MODE_TDM : m % 3 == 1 ? World.MODE_KOTH : World.MODE_CTF;
            c.env = m;
            c.seed = m;
            c.scoreLimit = 12;
            for (int i = 0; i < 10; i++) {
                c.roster.add(new Slot("B" + i, i % 2, new Loadout(i % 4, i % 3, i % 2), true));
            }
            World w = new World(c, true);
            for (int t = 0; t < 60 * 200 && w.state == World.RUNNING; t++) {
                w.step();
            }
            Remark.giveAll(w);
            java.util.EnumSet<Remark> here = java.util.EnumSet.noneOf(Remark.class);
            double top = 0;
            for (Ship s : w.standings()) {
                top = Math.max(top, s.dealt);
            }
            for (Ship s : w.standings()) {
                String line = Remark.of(w, s);
                all &= !line.isEmpty() && !line.contains("#") && !line.contains("@");
                once &= s.remark == Remark.RIVAL || here.add(s.remark) || s.remark.compareTo(Remark.PREY) >= 0;
                fair &= s.remark != Remark.DAMAGE || s.dealt == top;
                fair &= s.remark != Remark.UNTOUCHED || s.deaths == 0;
                seen.merge(s.remark, 1, Integer::sum);
                if (m == 0) {
                    System.out.println("     " + s.name + ": " + line);
                }
            }
        }
        check(all && once && fair, "Every pilot gets a true line after a match, and no title goes out twice " + seen);
    }

    // ---- Running into things ----

    static void shipRam() {
        for (int boost = 0; boost < 2; boost++) {
            for (float off : new float[] {0, 6, 40}) {
                World w = pair(1, boost == 1 ? 150 : 98, off);
                Ship a = w.ships.get(0), b = w.ships.get(1);
                float had = a.hull + a.shield, near = 999, back = 0;
                int hits = 0, seq = 0, ram = 0;
                for (int t = 0; t < 60 * 4; t++) {
                    for (Ship s : w.ships) {
                        s.in.throttle = 1;
                        s.fuel = 1;
                        s.in.buttons = boost == 1 ? Input.BOOST : 0;
                    }
                    w.step();
                    near = Math.min(near, a.pos.dist(b.pos));
                    for (Event v : w.events) {
                        if (v.seq > seq) {
                            seq = v.seq;
                            if (v.type == Event.HIT && v.a == 5) {
                                hits++;
                            }
                            if (v.type == Event.KILL) {
                                ram += v.vx == 1 ? 1 : 100;
                            }
                        }
                    }
                    if (hits == 2 && a.alive) {
                        back = Math.max(back, a.vel.z);
                    }
                    if (!a.alive || !b.alive) {
                        break;
                    }
                }
                float la = a.alive ? had - a.hull - a.shield : had, lb = b.alive ? had - b.hull - b.shield : had;
                boolean ok = off == 40
                        ? hits == 0 && la == 0
                        : hits == 2
                                && Math.abs(la - lb) < 3
                                && near > 11.9f
                                && (boost == 1 && off == 0
                                        ? !a.alive && !b.alive && ram == 2 && a.kills == 1 && b.kills == 1
                                        : boost == 1
                                                ? la > 110 && la < 170
                                                : a.alive
                                                        && b.alive
                                                        && la > 50
                                                        && la < 130
                                                        && (off > 0 ? la < 95 : la > 90 && back > 40));
                check(
                        ok,
                        (boost == 1 ? "Boosting" : "Cruising") + " at each other " + (int) off + " m apart: costs "
                                + Math.round(la) + " and " + Math.round(lb) + " of " + Math.round(had)
                                + ", thrown back at " + Math.round(back) + " m a second");
            }
        }
        World w = pair(0, 98, 2);
        Ship a = w.ships.get(0), b = w.ships.get(1);
        float near = 999;
        for (int t = 0; t < 240; t++) {
            a.in.throttle = b.in.throttle = 1;
            w.step();
            near = Math.min(near, a.pos.dist(b.pos));
        }
        check(
                a.hull == a.st.hull && a.shield == a.st.shield && near > 11.9f && a.pos.z < 0 && b.pos.z > 0,
                "Teammates shove past each other unhurt (" + near + " m, at " + Math.round(a.pos.z) + ")");
        // One nearly dead, one healthy: the healthy one lives and gets the kill.
        w = pair(1, 98, 0);
        a = w.ships.get(0);
        b = w.ships.get(1);
        b.hull = 20;
        b.shield = 0;
        for (int t = 0; t < 180 && b.alive; t++) {
            a.in.throttle = b.in.throttle = 1;
            b.regenDelay = 9;
            w.step();
        }
        check(
                !b.alive && a.alive && a.kills == 1 && w.score[0] == 1,
                "Ramming a crippled ship finishes it and counts as your kill");
        // A guest is told by the host, and its ship goes the same way.
        World h = pair(1, 98, 3);
        Config c = new Config();
        c.mode = World.MODE_TDM;
        c.roster.add(new Slot("A", 0, new Loadout(1, 0, 0), false));
        c.roster.add(new Slot("B", 1, new Loadout(1, 0, 0), false));
        World g = new World(c, false);
        g.rocks.clear();
        Ship ha = h.ships.get(0), ga = g.ships.get(0), gb = g.ships.get(1);
        ga.pos.set(ha.pos);
        ga.yaw = ha.yaw;
        ga.rot.set(ha.rot);
        ga.vel.set(ha.vel);
        ga.speed = ha.speed;
        ga.alive = ga.active = true;
        gb.alive = false;
        int seq = 0;
        float apart = 0, turned = 0;
        java.util.ArrayDeque<Event> late = new java.util.ArrayDeque<>();
        java.util.ArrayDeque<Integer> due = new java.util.ArrayDeque<>();
        for (int t = 0; t < 240; t++) {
            h.ships.get(1).in.throttle = ha.in.throttle = ga.in.throttle = 1;
            h.step();
            for (Event v : h.events) {
                if (v.seq > seq) {
                    seq = v.seq;
                    if (v.type == Event.HIT && v.b == 0) {
                        late.add(v);
                        due.add(t + 3);
                    }
                }
            }
            while (!due.isEmpty() && due.peek() <= t) {
                due.poll();
                g.applyRemoteEvent(late.poll());
            }
            g.step();
            apart = Math.max(apart, ga.pos.dist(ha.pos));
            turned = (float) Math.toDegrees(Math.acos(V3.clamp(ga.rot.forward().dot(ha.rot.forward()), -1, 1)));
        }
        check(
                apart < 25 && turned < 8,
                "A guest who is rammed bounces the way the host saw it (" + apart
                        + " m apart at most without corrections, " + turned + " degrees)");
        // Computer pilots get out of the way.
        int rams = 0;
        long ticks = 0;
        for (int env = 0; env < Env.ALL.length; env++) {
            Config q = new Config();
            q.mode = World.MODE_TDM;
            q.env = env;
            q.scoreLimit = 999;
            for (int i = 0; i < 8; i++) {
                q.roster.add(new Slot("B" + i, i % 2, new Loadout(i % 4, i % 3, i % 3), true));
            }
            w = new World(q, true);
            seq = 0;
            for (int t = 0; t < 60 * 180; t++) {
                w.step();
                ticks += 8;
                for (Event v : w.events) {
                    if (v.seq > seq) {
                        seq = v.seq;
                        if (v.type == Event.HIT && v.a == 5) {
                            rams++;
                        }
                    }
                }
            }
        }
        check(
                rams / 2 < ticks / 3600 / 8,
                "Computer pilots ram each other " + rams / 2 + " times in " + ticks / 3600 + " minutes of flying");
        int hit = 0;
        for (int run = 0; run < 40; run++) {
            w = pair(1, 98, (run / 4 % 5) * 4);
            a = w.ships.get(0);
            b = w.ships.get(1);
            b.setLoadout(new Loadout(run % 4, 0, 0));
            b.bot = true;
            b.human = false;
            b.aim = .8f;
            a.pos.z = 300 + run;
            b.pos.z = -300;
            for (int t = 0; t < 60 * 6; t++) {
                float[] st = Bot.steer(a, b.pos.plus(b.vel.minus(a.vel).times(a.pos.dist(b.pos) / 220)));
                a.in.pitch = st[0];
                a.in.roll = st[1];
                a.in.throttle = 1;
                a.in.buttons = Input.BOOST;
                a.fuel = 1;
                a.hull = 100;
                a.shield = 90;
                b.hull = 100;
                w.step();
                if (a.crashT > .5f) {
                    hit++;
                    break;
                }
            }
        }
        check(hit >= 10 && hit <= 34, "Boosting head-on to ram a computer pilot works in " + hit + " of 40 tries");
    }

    /**
     * The sides of the zone are solid: nobody gets through, a crash bounces and hurts a little, a graze slides, and the
     * way back in stays open.
     */
    static void walls() {
        for (int env : new int[] {0, 6}) {
            for (int fighter = 0; fighter < 2; fighter++) {
                for (int face = 0; face < 6; face++) {
                    // The ground is the floor there.
                    if (env == 6 && face == 4) {
                        continue;
                    }
                    float worst = 0, first = 0, flip = 0, graze = 0;
                    int back = 0;
                    for (int run = 0; run < 3; run++) {
                        // 0 holds straight on at full boost, 1 grazes, 2 steers away after the crash.
                        Config c = new Config();
                        c.mode = World.MODE_TDM;
                        c.env = env;
                        Loadout l = new Loadout(0, 0, 0, ShipModule.BURNER);
                        l.fighter = fighter == 1;
                        c.roster.add(new Slot("P", 0, l, false));
                        World w = new World(c, true);
                        w.rocks.clear();
                        Ship p = w.ships.get(0);
                        float[] lim = w.collisions.zone();
                        int axis = face / 2, sign = face % 2 == 0 ? 1 : -1;
                        if (axis == 2) {
                            axis = 1;
                            sign = -sign;
                        } else if (axis == 1) {
                            axis = 2;
                        }
                        V3 out = new V3(axis == 0 ? sign : 0, axis == 1 ? sign : 0, axis == 2 ? sign : 0);
                        p.pos.set(
                                axis == 0
                                        ? new V3(sign * (lim[0] - 150), 420, 0)
                                        : axis == 1
                                                ? new V3(0, sign * (lim[1] - 150), 0)
                                                : new V3(0, 420, sign * (lim[2] - 150)));
                        float off = run == 1 ? .25f : 0; // Nearly along it.
                        if (run == 1) {
                            if (axis == 1) {
                                p.yaw = 0;
                                p.pitch = sign * off;
                            } else {
                                p.yaw = (float) Math.atan2(-out.x, -out.z) + 1.5708f - off;
                            }
                        } else {
                            p.yaw = axis == 1 ? 0 : (float) Math.atan2(-out.x, -out.z);
                            p.pitch = axis == 1 ? sign * 1.39f : 0;
                        }
                        p.rot.set(Quat.yawPitchBank(p.yaw, p.pitch, 0));
                        p.speed = 100;
                        p.vel.set(p.rot.forward().times(100));
                        float start = p.hull + p.shield;
                        int hitAt = -1;
                        V3 was = null;
                        for (int t = 0; t < 60 * (run == 1 ? 6 : 14); t++) {
                            p.in.throttle = 1;
                            p.in.buttons = run == 1 ? 0 : Input.BOOST;
                            p.fuel = 1;
                            p.in.roll = p.in.pitch = 0;
                            if (run == 2 && hitAt >= 0) {
                                float[] st = Bot.steer(p, new V3(0, 200, 0));
                                p.in.roll = st[1];
                                p.in.pitch = st[0];
                            }
                            was = p.rot.forward();
                            w.step();
                            if (!p.alive) {
                                if (run == 2) {
                                    back = -999;
                                }
                                break;
                            }
                            float o = Math.max(
                                    Math.abs(p.pos.x) - lim[0],
                                    Math.max(Math.abs(p.pos.y) - lim[1], Math.abs(p.pos.z) - lim[2]));
                            worst = Math.max(worst, o + World.SHIP_RADIUS);
                            flip = Math.max(flip, (float)
                                    Math.toDegrees(Math.acos(V3.clamp(was.dot(p.rot.forward()), -1, 1))));
                            if (hitAt < 0 && p.boundaryT > 0) {
                                hitAt = t;
                                if (run == 0) {
                                    first = start - p.hull - p.shield;
                                }
                                if (run == 0 && p.vel.dot(out) > 0) {
                                    first = -99;
                                }
                            }
                            if (run == 2 && hitAt >= 0 && back == 0 && o < -200) {
                                back = t - hitAt;
                            }
                        }
                        if (run == 1) {
                            graze = start - p.hull - p.shield;
                        }
                    }
                    check(
                            worst < .1f
                                    && first > 5
                                    && first <= 25.1f
                                    && graze < .1f
                                    && back > 0
                                    && back < 60 * 6
                                    && flip < 12,
                            Env.ALL[env].name + " wall " + face + (fighter == 1 ? " fighter" : " interceptor") + ": "
                                    + worst + " m through, a crash costs " + Math.round(first) + ", a graze " + graze
                                    + ", 200 m clear " + back / 60f + " s later, nose moves at most " + Math.round(flip)
                                    + " degrees a frame");
                }
            }
        }
        // Computer pilots turn in time, and nothing they shoot leaves.
        int crashes = 0, seq = 0;
        float shot = 0;
        long ticks = 0;
        for (int env = 0; env < Env.ALL.length; env++) {
            World w = solo(3);
            Config c = new Config();
            c.mode = World.MODE_TDM;
            c.env = env;
            c.scoreLimit = 999;
            for (int i = 0; i < 8; i++) {
                c.roster.add(new Slot("B" + i, i % 2, new Loadout(i % 4, i % 3, i % 3), true));
            }
            w = new World(c, true);
            float[] lim = w.collisions.zone();
            seq = 0;
            for (int t = 0; t < 60 * 180; t++) {
                w.step();
                ticks += 8;
                for (Event v : w.events) {
                    if (v.seq > seq) {
                        seq = v.seq;
                        if (v.type == Event.HIT
                                && v.a == 4
                                && Math.max(
                                                Math.abs(v.x) - lim[0],
                                                Math.max(Math.abs(v.y) - lim[1], Math.abs(v.z) - lim[2]))
                                        > -2) {
                            crashes++;
                        }
                    }
                }
                for (Bolt b : w.bolts) {
                    shot = Math.max(
                            shot,
                            Math.max(
                                    Math.abs(b.pos.x) - lim[0],
                                    Math.max(Math.abs(b.pos.y) - lim[1], Math.abs(b.pos.z) - lim[2])));
                }
            }
        }
        check(
                crashes < ticks / 3600 / 5 && shot <= 0,
                "Computer pilots hit the walls " + crashes + " times in " + ticks / 3600
                        + " minutes of flying, and no shot leaves the zone");
    }

    // ---- Aim ----

    /** Anything solid that comes between breaks every lock, yours and theirs, and shots fly straight. */
    static void lineOfSight() {
        String[] what = {"A rock", "A shipyard frame", "A freighter's hull"};
        for (int k = 0; k < 3; k++) {
            for (int ai = 0; ai < 2; ai++) {
                World w = solo(3);
                Ship p = w.ships.get(0);
                for (Ship s : w.ships) {
                    if (s != p) {
                        s.active = false;
                        s.alive = false;
                    }
                }
                Ship e = w.addShip("E", 1, new Loadout(1, 0, 0), false);
                e.human = ai == 1;
                w.spawner.spawn(e, true);
                w.rocks.clear();
                p.bot = false;
                p.human = ai == 0;
                V3 home = new V3(0, 0, 0), there = new V3(0, 0, -400);
                boolean had = false, broke = false, soft = false, straight = true, again = false;
                int gone = -1;
                for (int t = 0; t < 60 * 8; t++) {
                    p.pos.set(home);
                    p.vel.set(0, 0, 0);
                    p.yaw = p.pitch = p.bank = 0;
                    p.over = 0;
                    p.rot.set(Quat.yawPitchBank(.03f, 0, 0));
                    p.yaw = .03f;
                    p.hull = p.st.hull;
                    e.hull = e.st.hull;
                    e.shield = e.st.shield;
                    p.shield = p.st.shield;
                    p.heat = 0;
                    p.calmT = e.calmT = 0;
                    // No reinforcements.
                    for (Ship o : w.ships) {
                        if (o != p && o != e) {
                            o.alive = o.active = false;
                        }
                    }
                    e.pos.set(there);
                    e.vel.set(0, 0, 0);
                    e.in.throttle = p.in.throttle = 0;
                    p.in.pitch = p.in.roll = 0;
                    p.in.buttons = 0;
                    if (t == 240) {
                        V3 mid = new V3(0, 0, -200);
                        if (k < 2) {
                            Rock r = new Rock();
                            r.pos.set(mid);
                            r.radius = k == 0 ? 25 : 60;
                            r.kind = k;
                            r.shape = 0;
                            w.rocks.add(r);
                        } else {
                            w.addBody(Body.TRANSPORT, 0, 0, 0, -200, 32, 700, "T");
                        }
                    }
                    if (t == 360) {
                        w.rocks.clear();
                        for (Body b : w.bodies) {
                            b.alive = false;
                        }
                    }
                    int shots = w.bolts.size();
                    if (t == 220 || t == 340) {
                        p.in.buttons = Input.FIRE;
                    }
                    w.step();
                    p.bot = false;
                    if (t == 220) {
                        soft = w.targeting.softLock(p, p.target)
                                && lastShot(w, p.id).vel.norm().x > -.02f;
                    }
                    if (t == 340) {
                        straight = !w.targeting.softLock(p, e.id)
                                && lastShot(w, p.id).vel.norm().x < -.028f;
                    }
                    if (t == 239) {
                        had = p.lockT >= 1;
                    }
                    if (t == 241) {
                        broke = p.lockT == 0;
                    }
                    if (t > 241 && t < 360) {
                        broke &= p.lockT == 0;
                    }
                    if (t == 360 + 60) {
                        again = p.lockT >= 1;
                    }
                }
                if (ai == 0) {
                    check(
                            had && broke && again && soft && straight,
                            what[k]
                                    + " in the way breaks the missile lock and the soft lock, and both come back after"
                                    + " it ("
                                    + had + broke + again + soft + straight + ")"
                                    + (broke ? "" : " lock " + p.lockT + " target " + p.target + " of " + e.id));
                }
            }
        }
        // The enemy's lock on you, in a real fight: never through anything solid.
        int locks = 0, through = 0;
        for (int m = 5; m < 18; m += 4) {
            for (int seed = 0; seed < 3; seed++) {
                Config c = new Config();
                c.mode = World.MODE_CAMPAIGN;
                c.mission = m;
                c.seed = seed;
                c.difficulty = 2;
                c.roster.add(new Slot("P", 0, new Loadout(1, 0, 0), true));
                World w = new World(c, true);
                Ship p = w.ships.get(0);
                p.human = true;
                p.lives = 9;
                for (int t = 0; t < 60 * 90 && w.state == World.RUNNING; t++) {
                    float[] was = new float[w.ships.size()];
                    boolean[] hid = new boolean[was.length];
                    for (Ship s : w.ships) {
                        if (s.alive && s.active && s.target >= 0 && w.targeting.alive(s.target)) {
                            hid[s.id] = w.targeting.hidden(s, s.target);
                        }
                    }
                    w.step();
                    for (Ship s : w.ships) {
                        if (s.alive && s.active && s.lockT > .2f && s.target >= 0 && w.targeting.alive(s.target)) {
                            locks++;
                            if (hid[s.id] && w.targeting.hidden(s, s.target)) {
                                through++;
                            }
                        }
                    }
                }
            }
        }
        check(
                locks > 1000 && through * 500 < locks,
                "Nobody holds a lock through something solid (" + through + " of " + locks + " frames)");
    }

    /** The box leads a turning target, and green means a clear shot. */
    static void theBox() {
        int[] hit = new int[2], shot = new int[2];
        for (int turning = 0; turning < 2; turning++) {
            for (int far = 200; far <= 500; far += 100) {
                for (int side = -1; side < 2; side += 2) {
                    World w = solo(3);
                    Ship p = w.ships.get(0);
                    for (Ship s : w.ships) {
                        if (s != p) {
                            s.active = false;
                            s.alive = false;
                        }
                    }
                    Ship e = w.addShip("E", 1, new Loadout(1, 0, 0), false);
                    e.human = false;
                    w.spawner.spawn(e, true);
                    e.yaw = p.yaw + 1.2f * side;
                    e.pos.set(p.pos.plus(p.rot.forward().times(far)));
                    int seq = 0;
                    V3 home = new V3(p.pos.x, p.pos.y, p.pos.z);
                    for (int t = 0; t < 60 * 6; t++) {
                        p.pos.set(home);
                        p.vel.set(0, 0, 0);
                        e.hull = e.st.hull;
                        e.shield = e.st.shield;
                        e.in.throttle = .8f;
                        e.in.roll = turning * side;
                        p.hull = p.st.hull;
                        p.shield = p.st.shield;
                        V3 at = w.targeting.intercept(p, e.id).minus(p.pos).norm();
                        p.yaw = (float) Math.atan2(-at.x, -at.z);
                        p.pitch = (float) Math.asin(at.y);
                        p.bank = 0;
                        p.rot.set(Quat.yawPitchBank(p.yaw, p.pitch, 0));
                        p.heat = 0;
                        p.in.pitch = p.in.roll = 0;
                        p.in.buttons = t > 60 && t < 240 && w.targeting.onCourse(p, e.id) && e.pos.dist(p.pos) < 500
                                ? Input.FIRE
                                : 0;
                        w.step();
                        for (Event v : w.events) {
                            if (v.seq > seq) {
                                seq = v.seq;
                                if (v.type == Event.SHOT && v.a == p.id) {
                                    shot[turning]++;
                                }
                                if (v.type == Event.HIT && v.a == 2 && (int) v.vx == p.id) {
                                    hit[turning]++;
                                }
                            }
                        }
                    }
                }
            }
        }
        check(
                shot[0] > 40 && hit[0] > shot[0] * .9f,
                "On green, shots at a target flying straight land (" + hit[0] + " of " + shot[0] + ")");
        check(
                shot[1] > 40 && hit[1] > shot[1] * .8f,
                "And so do shots at one in a full turn (" + hit[1] + " of " + shot[1] + ")");
        int same = 0, differ = 0, lit = 0; // The same fight with full racks and with empty ones
        for (int gun = 0; gun < Gun.ALL.length; gun++) {
            World full = solo(4), none = solo(4);
            Ship[] ps = {full.ships.get(0), none.ships.get(0)};
            for (Ship q : ps) {
                q.setLoadout(new Loadout(1, gun, 0));
            }
            for (int t = 0; t < 60 * 60 && full.state == World.RUNNING; t++) {
                for (int i = 0; i < 2; i++) {
                    World g = i == 0 ? full : none;
                    Ship q = ps[i];
                    q.ammo = i == 0 ? q.st.ammo : 0;
                    q.reload = 0;
                    q.hull = q.st.hull;
                    q.shield = q.st.shield;
                    q.in.buttons = 0;
                    q.in.throttle = .7f;
                    V3 at = q.target >= 0 && g.targeting.intercept(q, q.target) != null
                            ? g.targeting.intercept(q, q.target)
                            : new V3(0, 0, 0);
                    float[] st = Bot.steer(q, at);
                    q.in.pitch = st[0];
                    q.in.roll = st[1];
                    g.step();
                }
                boolean a = ps[0].target >= 0 && full.targeting.onCourse(ps[0], ps[0].target),
                        b = ps[1].target >= 0 && none.targeting.onCourse(ps[1], ps[1].target);
                if (a == b && ps[0].target == ps[1].target) {
                    same++;
                } else {
                    differ++;
                }
                if (b) {
                    lit++;
                }
            }
        }
        check(
                differ == 0 && lit > 600,
                "The box is just as green with no missiles left (" + lit / 60 + " s green, " + differ
                        + " frames different)");
        // A day with a dreadnought
        World w = new World(new Daily(20817).config("P", new Loadout(1, 0, 0)), true);
        Ship p = w.ships.get(0);
        int wasted = 0, green = 0, hid = 0;
        for (int i = 0; i < 60 * 40; i++) {
            w.step();
        }
        Body h = w.dreadnought.hull();
        for (int k = 0; k < 24; k++) {
            for (Body b : w.bodies) {
                if (b.parent == h.id && b.targetable()) {
                    p.pos.set(h.pos.plus(
                            new V3((float) Math.cos(k * .2618f) * 420, 60, (float) Math.sin(k * .2618f) * 420)));
                    p.vel.set(h.vel);
                    V3 at = w.targeting.intercept(p, World.BODY_ID + b.id);
                    if (at == null) {
                        continue;
                    }
                    at = at.minus(p.pos).norm();
                    p.rot.set(Quat.yawPitchBank((float) Math.atan2(-at.x, -at.z), (float) Math.asin(at.y), 0));
                    if (w.targeting.onCourse(p, World.BODY_ID + b.id)) {
                        green++;
                    } else {
                        hid++;
                    }
                }
            }
        }
        check(
                green > 40 && hid > 40,
                "Around a dreadnought, green shows for parts in the open (" + green
                        + ") and not for those behind its hull (" + hid + ")");
    }

    /** Green says that a shot will hit, from near and far, whatever it is aimed at, however badly it is aimed. */
    static void greenIsTrue() {
        java.util.Random r = new java.util.Random(5);
        for (int gun = 0; gun < Gun.ALL.length; gun++) {
            int[] shots = new int[2], hits = new int[2]; // Amber, green
            for (int n = 0; n < 900; n++) {
                World w = solo(n % 3 == 2 ? 6 : 3);
                Ship p = w.ships.get(0);
                p.setLoadout(new Loadout(n % 4, gun, 0));
                for (Ship s : w.ships) {
                    s.active = s.alive = s == p;
                }
                w.rocks.clear();
                w.bodies.clear();
                int target;
                V3 at = p.pos.plus(
                        p.rot.forward().times(80 + r.nextFloat() * Gun.ALL[gun].speed * Gun.ALL[gun].life * 1.05f));
                Ship e = null;
                Body b = null;
                if (n % 3 < 2) {
                    e = w.addShip("E", 1, new Loadout(1, 0, 0), false);
                    e.human = false;
                    w.spawner.spawn(e, true);
                    target = e.id;
                } else {
                    int[] kinds = {Body.GENERATOR, Body.TURRET, Body.FRIGATE};
                    float[] sizes = {26, 12, 60};
                    int k = n / 3 % 3;
                    b = w.addBody(kinds[k], 1, at.x, at.y, at.z, sizes[k], 1e6f, "B");
                    b.cd = 99;
                    target = World.BODY_ID + b.id;
                }
                double off = Math.toRadians(r.nextFloat() * 7), way = r.nextFloat() * 6.2832;
                V3 aim = at.minus(p.pos).norm();
                V3 side = p.rot.right()
                        .times((float) Math.cos(way))
                        .plus(p.rot.up().times((float) Math.sin(way)));
                V3 nose = aim.times((float) Math.cos(off)).plus(side.times((float) Math.sin(off)));
                p.yaw = (float) Math.atan2(-nose.x, -nose.z);
                p.pitch = (float) Math.asin(nose.y);
                p.bank = 0;
                p.rot.set(Quat.yawPitchBank(p.yaw, p.pitch, 0));
                V3 home = p.pos.plus(new V3(0, 0, 0)), drift = side.times(r.nextFloat() * 60);
                int green = 0, seq = 0;
                boolean hit = false;
                for (int t = 0; t < 150 && !hit; t++) {
                    // Both hold still or drift, so that only the aim matters.
                    p.pos.set(home);
                    p.vel.set(0, 0, 0);
                    p.rot.set(Quat.yawPitchBank(p.yaw, p.pitch, 0));
                    if (e != null) {
                        e.pos.set(at.plus(drift.times(t * World.DT)));
                        e.vel.set(drift);
                    }
                    if (t == 10) {
                        green = w.targeting.onCourse(p, target) ? 1 : 0;
                        shots[green]++;
                    }
                    p.in.buttons = t == 10 ? Input.FIRE : 0;
                    w.step();
                    for (Event v : w.events) {
                        if (v.seq > seq) {
                            seq = v.seq;
                            hit |= v.type == Event.HIT
                                    && (v.a == Event.HIT_SHIP || v.a == Event.HIT_BODY)
                                    && v.vx == p.id;
                        }
                    }
                }
                if (hit) {
                    hits[green]++;
                }
            }
            check(
                    shots[1] > 100
                            && hits[1] >= shots[1] * .97f
                            && hits[0] < shots[0] * (gun == Gun.SCATTER ? .3f : .12f), // Scattered shots can be lucky
                    Gun.ALL[gun].name + ": green shots hit (" + hits[1] + " of " + shots[1] + "), amber ones miss ("
                            + hits[0] + " of " + shots[0] + " hit)");
        }
    }

    // ---- Flying over the top ----

    /** An interceptor turns as fast straight up as it does level, loops, and rolls itself upright when you let go. */
    static void overTheTop() {
        String[] what = {"Pulling up", "Pushing down", "Pulling up with some turn", "A full turn while climbing steeply"
        };
        for (int k = 0; k < 4; k++) {
            World w = solo(3);
            Ship p = w.ships.get(0);
            float least = 9;
            int upright = -1;
            boolean finite = true;
            float up = k == 1 ? -1 : 1, right = k == 2 ? .5f : 0, full = p.st.turn * .8f;
            if (k == 3) {
                for (int t = 0; t < 130; t++) {
                    p.in.pitch = 1;
                    p.in.roll = 0;
                    w.flight.fly(p, World.DT);
                    p.pos.set(0, 0, 0);
                }
            }
            for (int t = 0; t < 60 * 9; t++) {
                p.in.pitch = k == 3 ? 0 : up;
                p.in.roll = k == 3 ? 1 : right;
                V3 b = p.rot.forward();
                w.flight.fly(p, World.DT);
                p.pos.set(0, 0, 0);
                if (t > 40) {
                    least = Math.min(least, b.minus(p.rot.forward()).len() * 60);
                }
                finite &= p.pitch == p.pitch && p.yaw == p.yaw && p.over == p.over;
            }
            check(
                    finite && least > full * .95f,
                    String.format(
                            "%s for nine seconds never stops turning the ship (%.2f of %.2f a second)",
                            what[k], least, full));
            for (int t = 0; t < 60 * 6 && upright < 0; t++) { // Off the vertical, then hands off
                p.in.roll = 0;
                p.in.pitch = Math.abs(p.pitch) > 1 ? -Math.signum(p.pitch) * (Math.cos(p.over) < 0 ? -1 : 1) : 0;
                w.flight.fly(p, World.DT);
                p.pos.set(0, 0, 0);
                if (p.in.pitch == 0 && Math.abs(p.over) < .02f && Math.abs(p.bank) < .05f) {
                    upright = t;
                }
            }
            check(upright >= 0, "Let go, and it levels itself (" + upright / 60f + " s)");
        }
    }

    // ---- Heat and reloading ----

    /**
     * Held down, a gun cooks off after its own time and comes back after a wait, or at once with a reset. Bursts never
     * do.
     */
    static void overheat() {
        for (int g = 0; g < Gun.ALL.length; g++) {
            for (int ship = 1; ship < 3; ship++) {
                World w = solo(3);
                Ship p = w.ships.get(0);
                p.setLoadout(new Loadout(ship, g, 0));
                w.spawner.spawn(p, true);
                for (Ship s : w.ships) {
                    if (s != p) {
                        s.active = false;
                        s.alive = false;
                    }
                }
                Ship e = w.addShip("E", 1, new Loadout(1, 0, 0), false);
                e.human = false;
                w.spawner.spawn(e, true);
                e.in.throttle = 0;
                V3 home = new V3(p.pos.x, p.pos.y, p.pos.z);
                float cooked = -1, back = -1, again = -1, quick = -1;
                int quiet = 0, seq = 0;
                boolean slip = false;
                for (int t = 0; t < 60 * 22 && quick < 0; t++) {
                    p.pos.set(home);
                    p.hull = p.st.hull;
                    p.shield = p.st.shield;
                    e.pos.set(home.plus(new V3(0, 900, 0)));
                    p.in.throttle = 0;
                    boolean was = p.ventT > 0;
                    p.in.buttons = Input.FIRE | (again > 0 && Weapons.canReset(p) ? Input.RESET : 0);
                    w.step();
                    boolean is = p.ventT > 0;
                    for (Event v : w.events) {
                        if (v.seq > seq) {
                            seq = v.seq;
                            if (v.type == Event.SHOT && v.a == p.id && was && is) {
                                slip = true;
                            }
                        }
                    }
                    if (is && !was) {
                        if (cooked < 0) {
                            cooked = t / 60f;
                        } else {
                            again = t / 60f;
                        }
                    }
                    if (was && !is) {
                        if (back < 0) {
                            back = t / 60f;
                        } else {
                            quick = t / 60f;
                        }
                    }
                }
                if (ship == 1) {
                    check(
                            Math.abs(cooked - Gun.ALL[g].heat) < .45f
                                    && Math.abs(back - cooked - Gun.ALL[g].vent) < .05f,
                            Gun.ALL[g].name + " cooks off after " + cooked + " s and is back " + (back - cooked)
                                    + " s later");
                } else {
                    check(
                            Math.abs(cooked - Gun.ALL[g].heat) < .45f,
                            "Four barrels heat up as fast as two (" + cooked + " s)");
                }
                check(
                        !slip && Math.abs(quick - again - Gun.ALL[g].resetAt) < .05f && p.heat < .2f,
                        "Cooked off guns are silent, and a timed reset brings them back after " + (quick - again)
                                + " s");
                p.ventT = 0;
                p.heat = 0;
                boolean never = true;
                for (int t = 0; t < 60 * 30; t++) {
                    p.pos.set(home);
                    p.hull = p.st.hull;
                    p.shield = p.st.shield;
                    e.pos.set(home.plus(new V3(0, 900, 0)));
                    p.in.buttons = t % (g == Gun.LANCE ? 180 : 120) < 38 ? Input.FIRE : 0;
                    w.step();
                    never &= p.ventT <= 0;
                }
                check(never, "Short bursts never overheat it");
            }
        }
    }

    /** Used missiles come back one at a time, at the pace of their kind, and never past a full rack. */
    static void reloads() {
        for (int k = 0; k < Secondary.ALL.length; k++) {
            World w = solo(3);
            Ship p = w.ships.get(0);
            p.setLoadout(new Loadout(ShipClass.TALON, 0, k));
            w.spawner.spawn(p, true);
            for (Ship s : w.ships) {
                if (s != p) {
                    s.active = false;
                    s.alive = false;
                }
            }
            int full = p.st.ammo, wait = Math.round(Secondary.ALL[k].reload * 60);
            p.ammo = full - 2;
            p.reload = 0;
            V3 home = new V3(p.pos.x, p.pos.y, p.pos.z);
            // Someone to keep the mission open.
            Ship e = w.addShip("E", 1, new Loadout(1, 0, 0), false);
            e.human = false;
            w.spawner.spawn(e, true);
            e.in.throttle = 0;
            boolean ok = full == 2 * Secondary.ALL[k].perPylon;
            for (int t = 0; t < wait * 3; t++) {
                p.pos.set(home);
                p.hull = p.st.hull;
                p.shield = p.st.shield;
                e.pos.set(home.plus(new V3(0, 900, 0)));
                p.in.throttle = 0;
                w.step();
                if (t == wait - 5) {
                    ok &= p.ammo == full - 2;
                }
                if (t == wait + 5) {
                    ok &= p.ammo == full - 1;
                }
            }
            check(
                    ok && p.ammo == full,
                    Secondary.ALL[k].name + " reloads: " + full + " carried, one back every "
                            + (int) Secondary.ALL[k].reload + " s");
        }
    }

    /** A missile press just before the lock closes still fires; one long before it doesn't. */
    static void asks() {
        for (int early = 0; early < 2; early++) {
            World w = solo(3);
            Ship p = w.ships.get(0);
            for (Ship s : w.ships) {
                if (s != p) {
                    s.active = false;
                    s.alive = false;
                }
            }
            Ship e = w.addShip("E", 1, new Loadout(1, 0, 0), false);
            e.human = false;
            w.spawner.spawn(e, true);
            e.in.throttle = 0;
            e.pos.set(p.pos.plus(p.rot.forward().times(500)));
            int ammo = p.ammo, press = early == 0 ? 38 : 10; // The lock takes 48 steps.
            for (int t = 0; t < 70; t++) {
                e.pos.set(p.pos.plus(p.rot.forward().times(500)));
                p.in.buttons = t >= press && t < press + 4 ? Input.MISSILE : 0;
                w.step();
            }
            check(
                    early == 0 ? p.ammo == ammo - 1 : p.ammo == ammo,
                    early == 0
                            ? "A missile press a moment early still fires"
                            : "A press long before the lock does nothing");
        }
    }

    // ---- All of it ----

    public static void main(String[] a) {
        // Team deathmatch in every environment, all 8 ships, all gun and missile types.
        for (int e = 0; e < Env.ALL.length; e++) {
            World w = pvp(World.MODE_TDM, e, 11 + e);
            int ticks = 0, shots = 0, last = 0;
            while (w.state == World.RUNNING && ticks < 60 * 300) {
                w.step();
                ticks++;
                for (Event ev : w.events) {
                    if (ev.seq > last) {
                        if (ev.type == Event.SHOT) {
                            shots++;
                        }
                        last = ev.seq;
                    }
                }
                if (ticks % 600 == 0) {
                    nanCheck(w, Env.ALL[e].name);
                }
            }
            int kills = 0;
            for (Ship s : w.ships) {
                kills += s.kills;
            }
            check(
                    kills >= 3,
                    String.format(
                            "TDM %-15s %4.0fs score %d-%d kills %d shots %d",
                            Env.ALL[e].name, ticks / 60f, w.score[0], w.score[1], kills, shots));
        }
        // CTF: bots must carry a flag home at least once.
        {
            World w = pvp(World.MODE_CTF, Env.ORBIT, 5);
            int t = 0;
            while (w.state == World.RUNNING && t < 60 * 300) {
                w.step();
                t++;
            }
            check(
                    w.score[0] + w.score[1] >= 1,
                    String.format("CTF %4.0fs score %d-%d", t / 60f, w.score[0], w.score[1]));
        }
        // Survival with a bot standing in as the player.
        {
            Config c = new Config();
            c.mode = World.MODE_SURVIVAL;
            c.env = Env.BELT;
            c.seed = 3;
            for (int i = 0; i < 3; i++) {
                c.roster.add(new Slot("P" + i, 0, new Loadout(i + 1, 0, 0, ShipModule.SHIELD), true));
            }
            World w = new World(c, true);
            int t = 0;
            while (w.state == World.RUNNING && t < 60 * 240) {
                w.step();
                t++;
            }
            check(w.wave >= 3, "Survival reached wave " + w.wave + " in " + t / 60 + "s, kills " + w.score[0]);
        }
        // Campaign, with a capable bot flying the player's slot.
        int wins = 0;
        for (int m = Mission.FIRST; m < Mission.ALL.length; m++) {
            Config c = new Config();
            c.mode = World.MODE_CAMPAIGN;
            c.mission = m;
            c.seed = 21 + m;
            c.difficulty = 0;
            c.roster.add(new Slot(
                    "YOU",
                    0,
                    new Loadout(1, 0, m >= 14 && m < 17 ? Secondary.TORPEDO : 0, ShipModule.SHIELD, ShipModule.BURNER),
                    true));
            World w = new World(c, true);
            Ship p = w.ships.get(0);
            p.lives = 3;
            p.human = true;
            p.aim = 1;
            int t = 0;
            while (w.state == World.RUNNING && t < 60 * 420) {
                w.step();
                t++;
                if (w.mission.objective == Mission.CORE_RUN && w.escapeT >= 0 && p.alive) {
                    // Scripted escape: the bot flies away from the core.
                    p.bot = false;
                    float[] st = Bot.steer(p, p.pos.norm().times(1400));
                    p.in.pitch = st[0];
                    p.in.roll = st[1];
                    p.in.throttle = 1;
                }
            }
            boolean won = w.state == World.TEAM0_WON;
            if (won) {
                wins++;
            }
            System.out.printf(
                    "     mission %2d %-22s %-5s %3ds wave %d%n",
                    m, Mission.ALL[m].name, won ? "win" : (w.state == World.RUNNING ? "TIME" : "lost"), t / 60, w.wave);
            nanCheck(w, Mission.ALL[m].name);
        }
        check(
                wins >= 8,
                "A bot pilot on Cadet finished " + wins + "/" + (Mission.ALL.length - Mission.FIRST) + " missions");
        // Interceptor and fighter flight models respond the right way round.
        {
            Config c = new Config();
            c.mode = World.MODE_TDM;
            c.env = 0;
            c.roster.add(new Slot("I", 0, new Loadout(1, 0, 0), false));
            Loadout fl = new Loadout(1, 0, 0);
            fl.fighter = true;
            c.roster.add(new Slot("F", 0, fl, false));
            World w = new World(c, true);
            Ship i = w.ships.get(0), f = w.ships.get(1);
            V3 i0 = new V3(i.pos), f0 = new V3(f.pos);
            i.in.roll = 1;
            f.in.pitch = 1;
            for (int t = 0; t < 60; t++) {
                w.step();
            }
            check(i.pos.x > i0.x + 10, "Interceptor stick right turns right (dx " + (i.pos.x - i0.x) + ")");
            check(f.pos.y > f0.y + 10, "Fighter stick back climbs (dy " + (f.pos.y - f0.y) + ")");
        }
        walls();
        changeFlight();
        railgun();
        slugAim();
        slugMark();
        modules();
        lessons();
        lance();
        torpedoes();
        remarks();
        shipRam();
        capital();
        ramming();
        coreAndLocks();
        pressure();
        upgrades();
        orders();
        modes();
        endings();
        daily();
        asks();
        softLock();
        greenIsTrue();
        reloads();
        overheat();
        overTheTop();
        theBox();
        lineOfSight();
        missileSides();
        // Loadouts change stats and network garbage is rejected.
        {
            Loadout l = new Loadout(3, 1, 2, ShipModule.SHIELD, ShipModule.ARMOR);
            l.fighter = true;
            Stats st = new Stats(l), base = new Stats(new Loadout(3, 0, 0));
            check(
                    st.hull > base.hull && st.shield > base.shield && st.ammo == Secondary.ALL[2].perPylon,
                    "Loadout modules change stats");
            Loadout b = Loadout.decode("99,-3,77,50,1,1,1");
            check(b.ship == 1 && b.gun == 0 && b.mods[0] == 0, "Bad loadout data is sanitized");
            check(Loadout.decode(l.encode()).encode().equals(l.encode()), "Loadout survives save and load");
        }
        {
            Loadout l = new Loadout(2, 0, 0);
            l.paint = 5;
            check(
                    Loadout.decode(l.encode()).paint == 5
                            && Loadout.decode("1,0,0,0,0,0,0,0").paint == 0
                            && Loadout.decode("1,0,0,0,0,0,0,0,99").paint == 0,
                    "Paint survives saving, and old or bad data gets the default");
            int[] gold = new int[Mission.ALL.length];
            java.util.Arrays.fill(gold, 3);
            gold[0] = 0;
            check(
                    PaintJob.medalPoints(gold) == PaintJob.MOST_POINTS
                            && PaintJob.ALL[PaintJob.ALL.length - 1].points() <= PaintJob.MOST_POINTS,
                    "Every paint can be earned");
        }
        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
