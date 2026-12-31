package io.github.lionblaze55.cobaltwing.game;

import static io.github.lionblaze55.cobaltwing.game.Film.*;

import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Dreadnought;
import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.Missile;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.game.Film.Shot;
import io.github.lionblaze55.cobaltwing.net.Client;
import java.util.ArrayList;
import java.util.List;

/** The shots of the trailer, in order. */
final class Shots {
    static List<Shot> all() {
        List<Shot> l = new ArrayList<>();
        l.add(rings());
        l.add(lock());
        l.add(dogfight());
        l.add(cockpit());
        l.add(titan());
        l.add(roll());
        l.add(dreadnought());
        l.add(trench());
        l.add(breakup());
        l.add(hangar());
        l.add(lobby());
        l.add(finale());
        l.add(card());
        return l;
    }

    private static Ship a, b, c, d;

    private static void gun(boolean down) {
        press(9, Controls.B_GUN, down);
    }

    /** Holds one of the player's buttons down, or lets it go. */
    private static void press(int finger, int button, boolean down) {
        float[] p = app.controls.place(button);
        float k = w / app.ui.w;
        app.touchEvent(down ? 0 : 2, finger, p[0] * k, p[1] * k);
    }

    /** Swings around a ship, by degrees from right behind it, positive to its right, while looking at it. */
    private static void swing(Ship s, float far, float from, float to, float up, float ahead, float t, float secs) {
        double k = Math.toRadians(ease(from, to, t, secs));
        V3 p = beside(s, far * Math.sin(k), up, far * Math.cos(k));
        if (world.env.ground) {
            p.y = Math.max(p.y, world.height(p.x, p.z) + 7);
        }
        app.scene.camera.lookAt(p, beside(s, 0, 1, -ahead));
    }

    private static boolean once(float t, float when) {
        return t >= when && t - DT < when;
    }

    static Shot rings() {
        Shot s = new Shot("rings", 2, "TILT YOUR PHONE TO FLY");
        s.heat = .3f;
        s.lead = 1.5f;
        s.set = () -> {
            arena(Env.RINGS, ShipClass.TALON);
            world.rocks.removeIf(r -> Math.abs(r.pos.x) < 45 + r.radius && r.pos.z < 700);
            put(me, v(0, 20, 500), v(0, 20, 0));
            b = add("VOSS", 0, ShipClass.DART, false);
            put(b, v(34, 14, 526), v(34, 14, 0));
            c = add("TANAKA", 0, ShipClass.BROADSIDE, false);
            put(c, v(-36, 26, 540), v(-36, 26, 0));
        };
        s.act = t -> {
            float x = 26 * (float) Math.sin(t * 1.5f);
            steer(me, v(x, 20, me.pos.z - 90), .62f);
            steer(b, v(x + 34, 14, b.pos.z - 90), .55f);
            steer(c, v(x - 36, 26, c.pos.z - 90), .64f);
        };
        s.camera = t -> swing(me, ease(40, 34, t, 3.9f), 150, 14, 8, ease(0, 24, t, 3.9f), t, 3.9f);
        return s;
    }

    /** What the player sees: a Hollow raider slides into the ring, the brackets close, the missile goes. */
    static Shot lock() {
        Shot s = new Shot("lock", 3, "HOLD THEM IN THE RING TO LOCK ON");
        s.heat = .7f;
        s.lead = 1;
        s.set = () -> {
            arena(Env.RINGS, ShipClass.TALON);
            world.rocks.removeIf(r -> r.pos.x > -60 - r.radius && r.pos.x < 210 + r.radius);
            put(me, v(0, 10, 700), v(0, 10, 0));
            a = add("HOLLOW 1", 1, ShipClass.RAIDER, false);
            put(a, v(60, 40, 440), v(60, 40, 0));
            a.shield = 0;
            a.hull = 30;
            b = add("HOLLOW 2", 1, ShipClass.HUNTER, false);
            put(b, v(-150, -30, 300), v(-150, 0, -400));
        };
        s.act = t -> {
            a.shield = 0;
            steer(a, v(60 + 90 * Math.sin(t * .9f), 40 + 25 * Math.sin(t * 1.3f), a.pos.z - 120), .8f);
            steer(b, v(-150, 20, b.pos.z - 120), .7f);
            V3 to = a.alive ? a.pos : b.pos;
            float off = t < .3f ? 60 : Math.max(0, 60 - (t - .3f) * 90);
            steer(me, v(to.x - off, to.y - off * .4f, to.z), .75f);
            press(8, Controls.B_MSL, me.lockT >= 1 && t > 2.3f && a.alive && world.missiles.isEmpty());
        };
        return s;
    }

    static Shot dogfight() {
        Shot s = new Shot("dogfight", 2, "");
        s.lead = .8f;
        s.set = () -> {
            arena(Env.ORBIT, ShipClass.TALON);
            put(me, v(0, 0, 200), v(0, 0, 0));
            a = add("HOLLOW 1", 1, ShipClass.HUNTER, false);
            put(a, v(10, 14, 90), v(10, 14, -100));
            a.shield = 0;
            a.hull = 55;
            b = add("VOSS", 0, ShipClass.BROADSIDE, false);
            put(b, v(-170, 50, 20), v(120, 0, -160));
            c = add("HOLLOW 2", 1, ShipClass.RAIDER, false);
            put(c, v(-90, 36, -40), v(200, -10, -240));
            c.shield = 0;
            c.hull = 40;
            d = add("HOLLOW 3", 1, ShipClass.RAIDER, false);
            put(d, v(60, 50, -620), v(0, 10, 0));
            d.shield = 0;
            d.hull = 25;
        };
        s.act = t -> {
            steer(a, v(10 + 60 * Math.sin(t * 1.4f), 14 + 30 * Math.sin(t * 1.1f), a.pos.z - 80), .8f);
            Ship prey = a.alive ? a : d;
            boolean near = prey.pos.dist(me.pos) < 60 || !prey.alive;
            steer(
                    me,
                    near ? v(40, 40, me.pos.z - 200) : prey.pos.plus(prey.vel.times(prey.pos.dist(me.pos) / 500)),
                    .8f);
            gun(!near && t > -.2f && (a.alive || t > 1.7f));
            steer(c, v(260, -20, -280), .8f);
            steer(b, c.pos.plus(c.vel.times(.2f)), .9f);
            hold(b, Input.FIRE, c.alive && t > .2f);
            steer(d, me.pos.plus(v(26, 16, 0)), .8f);
            hold(d, Input.FIRE, t > 1);
        };
        s.camera = t -> app.scene.camera.lookAt(beside(me, ease(13, -9, t, 3.8f), 7, 25), beside(me, 0, 4, -60));
        return s;
    }

    static Shot cockpit() {
        Shot s = new Shot("cockpit", 2, "FIRST PERSON, COCKPIT OR CHASE VIEW");
        s.lead = 1;
        s.set = () -> {
            arena(Env.BELT, ShipClass.TALON);
            app.prefs.view = 1;
            world.rocks.removeIf(r -> Math.abs(r.pos.x) < 45 + r.radius);
            put(me, v(0, 0, 600), v(0, 0, 0));
            a = add("HOLLOW 1", 1, ShipClass.RAIDER, false);
            put(a, v(0, 6, 420), v(0, 6, 0));
            a.shield = 0;
            a.hull = 55;
        };
        s.act = t -> {
            steer(a, v(50 * Math.sin(t * 1.5f), 6 + 20 * Math.sin(t), a.pos.z - 90), .7f);
            steer(me, a.alive ? a.pos.plus(a.vel.times(a.pos.dist(me.pos) / 460)) : v(30, 20, me.pos.z - 200), .8f);
            gun(a.alive && t > 1.1f);
        };
        return s;
    }

    static Shot titan() {
        Shot s = new Shot("titan", 2, "");
        s.lead = 1;
        s.set = () -> {
            arena(Env.SURFACE, ShipClass.DART);
            put(me, v(0, world.height(0, 700) + 40, 700), v(0, world.height(0, 500) + 40, 500));
            b = add("VOSS", 0, ShipClass.TALON, false);
            put(b, v(40, world.height(40, 740) + 50, 740), v(40, world.height(40, 500) + 50, 500));
        };
        s.act = t -> {
            low(me, 60 * Math.sin(t * 1.2f), 24, .8f);
            low(b, 45 + 60 * Math.sin(t * 1.2f - .3f), 34, .8f);
        };
        s.camera = t -> swing(me, ease(32, 30, t, 3.8f), -125, -10, 8, ease(0, 26, t, 3.8f), t, 3.8f);
        return s;
    }

    /** Follows the ground. */
    private static void low(Ship s, double x, float over, float throttle) {
        float z = s.pos.z - 70, top = Math.max(world.height((float) x, z), world.height((float) x, z - 50));
        steer(s, v(x, top + over, z), throttle);
    }

    static Shot roll() {
        Shot s = new Shot("roll", 2, "ROLL TO SHAKE OFF MISSILES");
        s.lead = 1;
        s.set = () -> {
            arena(Env.NEBULA, ShipClass.TALON);
            world.rocks.removeIf(r -> Math.abs(r.pos.x) < 80 + r.radius);
            put(me, v(0, 0, 600), v(0, 0, 0));
            a = add("HOLLOW 1", 1, ShipClass.HUNTER, false);
            put(a, v(30, 16, 800), v(0, 0, 0));
        };
        s.act = t -> {
            steer(me, v(t > .95f ? 120 : 0, 0, me.pos.z - 120), .7f);
            steer(a, me.pos, .7f);
            if (once(t, 0)) {
                for (int i = 0; i < 2; i++) {
                    Missile m = new Missile();
                    m.id = world.weapons.nextMissileId++;
                    m.target = me.id;
                    m.owner = a.id;
                    m.team = 1;
                    m.kind = Secondary.MISSILE;
                    m.pos.set(beside(me, -8 + 14 * i, 3, 210 + 30 * i));
                    m.vel.set(me.pos.minus(m.pos).norm().times(250));
                    m.life = 5;
                    m.dmg = 1;
                    world.missiles.add(m);
                }
            }
            press(8, Controls.B_ROLL, t > 1 && t < 1.15f);
        };
        s.camera = t -> app.scene.camera.lookAt(
                beside(me, ease(15, 21, t, 3.8f), 7, ease(-24, -28, t, 3.8f)), beside(me, 0, 0, 12));
        return s;
    }

    static Shot dreadnought() {
        Shot s = new Shot("dreadnought", 3, "HUNT DREADNOUGHTS");
        s.lead = 1;
        s.set = () -> {
            mission(18, ShipClass.TALON);
            Body h = world.dreadnought.hull();
            V3 to = on(h, 0, 30, 0);
            put(me, on(h, 300, 46, -300), to);
            b = add("VOSS", 0, ShipClass.DART, false);
            put(b, on(h, 312, 52, -314), to);
            c = add("TANAKA", 0, ShipClass.BROADSIDE, false);
            put(c, on(h, 318, 40, -298), to);
        };
        s.act = t -> {
            calm();
            Body h = world.dreadnought.hull();
            steer(me, on(h, 0, 50, 40), .8f);
            steer(b, on(h, 0, 66, 20), .8f);
            steer(c, on(h, 0, 40, 70), .8f);
        };
        s.camera = t -> app.scene.camera.lookAt(
                beside(me, ease(-22, 16, t, 5.7f), ease(2, 11, t, 5.7f), ease(34, 44, t, 5.7f)),
                beside(me, 0, 6, -160));
        return s;
    }

    /** A place on the dreadnought, in its plan's units: right, up, toward the stern. */
    private static V3 on(Body h, double x, double y, double z) {
        return h.pos.plus(h.rot.rot((float) x, (float) y, (float) z).times(Dreadnought.SCALE));
    }

    /** No waves of enemies, no radio, and nobody dies. */
    private static void calm() {
        world.waveDelay = 9;
        app.hud.comms.queue.clear();
        me.hull = me.st.hull;
        me.shield = me.st.shield;
    }

    static Shot trench() {
        Shot s = new Shot("trench", 2, "");
        s.lead = .6f;
        s.set = () -> {
            mission(17, ShipClass.TALON);
            Body h = world.dreadnought.hull();
            put(me, on(h, 0, 19, -175), on(h, 0, 15, 0));
        };
        s.act = t -> {
            calm();
            Body h = world.dreadnought.hull();
            V3 p = h.rot.conj().rot(me.pos.minus(h.pos)).times(1 / Dreadnought.SCALE);
            steer(me, on(h, 3 * Math.sin(t * 1.6f), 15, p.z + 40), .9f);
            gun(t > 1.6f);
        };
        s.camera = t -> {
            V3 p = beside(me, 0, 4.5, ease(20, 26, t, 3.8f));
            app.scene.camera.lookAt(p, beside(me, 0, 1, -60));
        };
        return s;
    }

    static Shot breakup() {
        Shot s = new Shot("breakup", 2, "");
        s.lead = 1.2f;
        s.set = () -> {
            mission(17, ShipClass.TALON);
            Body h = world.dreadnought.hull();
            h.dyingT = 2.7f;
            for (Body p : world.bodies) {
                if (p.kind == Body.ENGINE || p.kind == Body.REACTOR) {
                    p.alive = false;
                }
            }
            put(me, on(h, 60, 60, 0), on(h, 260, 90, -60));
            b = add("VOSS", 0, ShipClass.DART, false);
            put(b, on(h, 66, 74, 12), on(h, 260, 100, -50));
        };
        s.act = t -> {
            calm();
            Body h = world.dreadnought.hull();
            steer(me, on(h, 500, 110, -150), 1);
            steer(b, on(h, 500, 125, -140), 1);
        };
        s.camera = t -> app.scene.camera.lookAt(
                beside(me, ease(-14, -20, t, 3.8f), 6, ease(-44, -60, t, 3.8f)), beside(me, 0, 4, 60));
        return s;
    }

    static Shot hangar() {
        Shot s = new Shot("hangar", 2, "FOUR SHIPS TO FIT OUT AND PAINT");
        s.heat = .5f;
        s.lead = .5f;
        s.set = () -> {
            forget();
            java.util.Arrays.fill(app.prefs.medals, 3);
            app.prefs.currentShip = ShipClass.DART;
            app.hangarScreen.openHangar();
            app.time = 3;
        };
        s.act = t -> {
            for (int i = 1; i < 4; i++) {
                tap(t, BAR / 4 * (2 * i - 1), 14 + i * 74.25f + 35, 58);
            }
            tap(t, BAR * 1.5f, 500, 48 + 6 * 36 + 16);
            tap(t, BAR * 1.75f, 500, 48 + 6 * 36 + 16);
        };
        return s;
    }

    /** Real guests, over the network, joining one after the other. */
    static Shot lobby() {
        Shot s = new Shot("lobby", 2, "UP TO EIGHT PHONES, NO INTERNET");
        s.heat = .5f;
        s.lead = .5f;
        s.at(212, 262);
        String[] names = {"MIRA", "THEO", "JUNE", "OTIS"};
        List<Client> guests = new ArrayList<>();
        Input none = new Input();
        s.set = () -> {
            forget();
            app.debug.open("LOBBY");
            app.net.host.setup.setBots(2);
        };
        s.act = t -> {
            try {
                if (guests.size() < names.length && t >= BAR / 4 * (guests.size() + .8f)) {
                    guests.add(new Client(
                            java.net.InetAddress.getByName("127.0.0.1"),
                            app.net.host.port(),
                            names[guests.size()],
                            fit(guests.size())));
                }
                for (Client g : guests) {
                    g.update(DT, none);
                }
                Thread.sleep(15);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            tap(t, BAR * 1.5f, 120, 70 + 4 * 28.5f + 12);
            tap(t, BAR * 1.75f, 300, 70 + 3 * 28.5f + 12);
        };
        return s;
    }

    static Shot finale() {
        Shot s = new Shot("finale", 2, "");
        s.lead = 1;
        s.set = () -> {
            arena(Env.CITADEL, ShipClass.BULWARK);
            world.rocks.removeIf(r -> r.pos.z > 100);
            put(me, v(0, 120, 900), v(0, 90, 0));
            b = add("VOSS", 0, ShipClass.TALON, false);
            put(b, v(36, 112, 930), v(36, 100, 0));
            c = add("TANAKA", 0, ShipClass.DART, false);
            put(c, v(-34, 130, 925), v(-34, 100, 0));
            a = add("HOLLOW 1", 1, ShipClass.HUNTER, false);
            put(a, v(-40, 120, 520), v(0, 120, 900));
            d = add("HOLLOW 2", 1, ShipClass.RAIDER, false);
            put(d, v(60, 140, 500), v(30, 120, 900));
            for (Ship q : new Ship[] {a, d}) {
                q.shield = 0;
                q.hull = 30;
            }
        };
        s.act = t -> {
            boolean near = !a.alive || a.pos.dist(me.pos) < 130;
            steer(me, near ? v(0, 122, me.pos.z - 200) : a.pos, .7f);
            gun(t > 0 && !near);
            steer(b, d.alive ? d.pos : v(40, 110, b.pos.z - 200), .7f);
            hold(b, Input.FIRE, d.alive && t > .1f);
            steer(c, v(-34, 130, c.pos.z - 200), .75f);
            for (Ship q : new Ship[] {a, d}) {
                if (q.alive) {
                    steer(q, q == a ? me.pos.plus(v(-34, 20, 0)) : b.pos.plus(v(30, 16, 0)), .7f);
                    hold(q, Input.FIRE, t > 0);
                }
            }
        };
        s.camera = t -> app.scene.camera.lookAt(
                beside(me, ease(20, -14, t, 3.8f), ease(5, 12, t, 3.8f), ease(30, 44, t, 3.8f)),
                beside(me, 0, 0, -120));
        return s;
    }

    static Shot card() {
        Shot s = new Shot("card", 3, "");
        s.card = true;
        s.heat = .25f;
        s.lead = 1;
        s.set = () -> {
            arena(Env.ORBIT, ShipClass.TALON);
            put(me, v(0, 0, 500), v(0, 0, 0));
        };
        s.act = t -> steer(me, v(0, 0, me.pos.z - 200), .5f);
        s.camera = t -> app.scene.camera.lookAt(
                beside(me, ease(-13, -16, t, 5.8f), 6, ease(30, 34, t, 5.8f)),
                beside(me, ease(-11, -14, t, 5.8f), 0, -30));
        return s;
    }
}
