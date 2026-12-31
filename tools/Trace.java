import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.content.ShipModule;
import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Bolt;
import io.github.lionblaze55.cobaltwing.core.Bot;
import io.github.lionblaze55.cobaltwing.core.Config;
import io.github.lionblaze55.cobaltwing.core.Daily;
import io.github.lionblaze55.cobaltwing.core.Event;
import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.Missile;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.Slot;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.Weapons;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.game.App;
import io.github.lionblaze55.cobaltwing.sound.Synth;

/**
 * Fingerprints of the game: one line for each of about 200 matches, every piece of music and the sound of a few
 * flights. Two versions that print the same lines play the same, down to the last bit. tools/compare.sh runs it on two
 * versions, to show that tidying up changed nothing.
 */
public class Trace {
    static long hash;

    static void add(long x) {
        hash = hash * 1099511628211L ^ x;
    }

    static void add(float x) {
        add((long) Float.floatToRawIntBits(x));
    }

    static void add(boolean x) {
        add(x ? 1L : 0);
    }

    static void add(V3 v) {
        add(v.x);
        add(v.y);
        add(v.z);
    }

    static void add(Quat q) {
        add(q.x);
        add(q.y);
        add(q.z);
        add(q.w);
    }

    static void begin() {
        hash = 1469598103934665603L;
    }

    static void line(String name) {
        System.out.println(name + " " + Long.toHexString(hash));
    }

    public static void main(String[] a) {
        for (int mode = World.MODE_SURVIVAL; mode <= World.MODE_DUEL; mode++) {
            for (int env = 0; env < Env.ALL.length; env++) {
                for (int difficulty = 0; difficulty < 3; difficulty++) {
                    skirmish(mode, env, difficulty);
                }
            }
        }
        for (int m = 0; m < Mission.ALL.length; m++) {
            for (int difficulty = 0; difficulty < 3; difficulty++) {
                mission(m, difficulty);
            }
        }
        for (int day = 0; day < 40; day++) {
            World w = new World(new Daily(20800 + day).config("P", new Loadout(1, 0, 0, ShipModule.SHIELD)), true);
            w.ships.get(0).lives = 99;
            play("daily " + day, w, 60, true);
        }
        music();
        for (int m : new int[] {3, 6, 9, 12, Mission.ALL.length - 1}) {
            flight(m);
        }
        System.exit(0); // The synth has a thread of its own.
    }

    static void skirmish(int mode, int env, int difficulty) {
        Config c = new Config();
        c.mode = mode;
        c.env = env;
        c.seed = 100 + mode * 31 + env * 7 + difficulty;
        c.difficulty = difficulty;
        boolean pilot = difficulty != 1;
        for (int k = 0; k < 8; k++) {
            Loadout l = new Loadout(
                    k % ShipClass.PLAYABLE,
                    k % 3,
                    k / 2 % 3,
                    ShipModule.SHIELD,
                    ShipModule.BURNER,
                    ShipModule.CLOAK,
                    ShipModule.BATTERY);
            l.fighter = k % 3 == 0;
            Slot s = new Slot("P" + k, mode == World.MODE_SURVIVAL ? 0 : k % 2, l, k != 0 || !pilot);
            s.skill = k % 4 - 1;
            c.roster.add(s);
        }
        play("mode " + mode + " arena " + env + " difficulty " + difficulty, new World(c, true), 60, pilot);
    }

    static void mission(int m, int difficulty) {
        Config c = new Config();
        c.mode = World.MODE_CAMPAIGN;
        c.mission = m;
        c.difficulty = difficulty;
        c.seed = 1000 + m;
        Loadout l = new Loadout(
                1 + difficulty,
                difficulty == 2 ? Gun.LANCE : difficulty,
                m % Secondary.ALL.length,
                ShipModule.SHIELD,
                ShipModule.BURNER);
        c.roster.add(new Slot("P", 0, l, false));
        World w = new World(c, true);
        w.ships.get(0).lives = 99;
        play("mission " + m + " difficulty " + difficulty, w, 100, true);
    }

    /** pilot: the first ship is a person's, and a simple hand flies it that uses every button now and then. */
    static void play(String name, World w, int seconds, boolean pilot) {
        begin();
        for (int t = 0; t < seconds * 60; t++) {
            if (pilot) {
                fly(w, w.ships.get(0), t);
            }
            w.step();
            if (t % 3 == 0) {
                state(w);
            }
        }
        line(name);
    }

    static void fly(World w, Ship p, int t) {
        Ship foe = null;
        float d = 1e9f;
        for (Ship s : w.ships) {
            if (s.alive && s.active && s.team != p.team && s.pos.dist(p.pos) < d) {
                d = s.pos.dist(p.pos);
                foe = s;
            }
        }
        float[] stick = Bot.steer(p, foe != null ? foe.pos : new V3());
        p.in.pitch = stick[0];
        p.in.roll = stick[1];
        p.in.throttle = .8f;
        p.in.flight = t / 1500 % 2 == 0 ? Input.INTERCEPTOR : Input.FIGHTER;
        int b = 0;
        b |= foe != null && d < 500 && t % 90 < 50 ? Input.FIRE : 0;
        b |= p.lockT >= 1 && t % 7 == 0 || t % 500 < 75 ? Input.MISSILE : 0;
        b |= t % 400 < 4 ? Input.ROLL : 0;
        b |= t % 900 < 100 ? Input.BOOST : 0;
        b |= t % 1300 < 3 ? Input.ORDER : 0;
        b |= t % 2000 < 3 ? Input.CLOAK | Input.BATTERY : 0;
        b |= Weapons.canReset(p) ? Input.RESET : 0;
        p.in.buttons = b;
        if (w.survival.perkOpen(p)) {
            p.in.pick = 1 + t / 60 % 3;
            p.in.pickWave = w.wave;
        }
    }

    static void state(World w) {
        for (Ship s : w.ships) {
            add(s.pos);
            add(s.vel);
            add(s.rot);
            for (float f : new float[] {
                s.yaw,
                s.pitch,
                s.bank,
                s.speed,
                s.throttle,
                s.hull,
                s.shield,
                s.heat,
                s.ventT,
                s.fuel,
                s.lockT,
                s.charge,
                s.dealt,
                s.goals,
                s.respawnT,
                s.in.pitch,
                s.in.roll,
                s.in.throttle
            }) {
                add(f);
            }
            for (int i : new int[] {
                s.ammo, s.evades, s.target, s.kills, s.deaths, s.shots, s.hits, s.bestStreak, s.lives, s.in.buttons
            }) {
                add((long) i);
            }
            add(s.alive);
            add(s.active);
            add(s.fighter);
        }
        for (Body b : w.bodies) {
            add(b.pos);
            add(b.rot);
            add(b.hp);
            add(b.alive);
            add(b.guarded);
            add(b.dyingT);
        }
        for (Bolt b : w.bolts) {
            add(b.pos);
            add(b.vel);
            add(b.life);
        }
        for (Missile m : w.missiles) {
            add(m.pos);
            add((long) m.target);
            add(m.life);
        }
        for (int i : new int[] {w.eventSeq, w.score[0], w.score[1], w.state, w.wave, w.points, w.commSeq}) {
            add((long) i);
        }
        add(w.time);
        add(w.timeLeft);
        add(w.hill.pos);
        add(w.flags.pos[0]);
        add(w.flags.pos[1]);
        add((long) w.comm.hashCode());
        add((long) w.objectiveText.hashCode());
        for (Event e : w.events) {
            add((long) e.seq);
            add((long) e.type);
            add((long) e.a);
            add((long) e.b);
            add(e.x);
            add(e.vy);
        }
    }

    static void music() {
        Synth s = new Synth();
        s.await();
        short[] out = new short[1024];
        for (int t = 0; t < Synth.M_COUNT; t++) {
            begin();
            s.track = t;
            for (int n = 0; n < 5000; n++) {
                s.intensity = n % 1000 / 1000f;
                s.tension = n % 700 / 700f;
                s.engineLevel = n % 900 < 450 ? 1 : 0;
                s.engineBoost = n % 300 < 50 ? 1 : 0;
                hear(s, out);
            }
            line("music " + t);
        }
    }

    static void hear(Synth s, short[] out) {
        s.fill(out, out.length / 2);
        for (short x : out) {
            add((long) x);
        }
    }

    /** A flight in the real game with a thumb on the trigger, and everything it sounds like. */
    static void flight(int mission) {
        App app = new App(new ShotRec.Fake());
        android.opengl.GLES30.resourcesOnly = true;
        app.synth.await();
        app.surfaceCreated();
        app.surfaceChanged(1560, 720);
        app.debug.mission(mission);
        app.frame(1 / 60f);
        tap(app, 1400, 640);
        app.debug.skipIntro();
        short[] out = new short[2 * Synth.RATE / 60];
        begin();
        for (int t = 0; t < 60 * 60 && app.debug.me() != null; t++) {
            Ship me = app.debug.me();
            if (t % 240 == 0) {
                app.touchEvent(0, 1, 1360, 560); // The gun
            } else if (t % 240 == 150) {
                app.touchEvent(2, 1, 1360, 560);
            }
            if (t % 97 == 0) {
                tap(app, 1230, 460); // Roll
            } else if (t % 61 == 0) {
                tap(app, 140, 640); // Missile
            }
            app.frame(1 / 60f);
            hear(app.synth, out);
            add(me.pos);
        }
        line("flight " + mission);
    }

    static void tap(App app, float x, float y) {
        app.touchEvent(0, 3, x, y);
        app.frame(1 / 60f);
        app.touchEvent(2, 3, x, y);
        app.frame(1 / 60f);
    }
}
