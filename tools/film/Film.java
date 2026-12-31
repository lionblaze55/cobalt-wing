package io.github.lionblaze55.cobaltwing.game;

import android.opengl.GLES30;
import io.github.lionblaze55.cobaltwing.content.*;
import io.github.lionblaze55.cobaltwing.core.*;
import io.github.lionblaze55.cobaltwing.core.Config;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.Slot;
import io.github.lionblaze55.cobaltwing.net.*;
import io.github.lionblaze55.cobaltwing.render.Ui;
import io.github.lionblaze55.cobaltwing.sound.*;
import java.io.*;
import java.net.InetAddress;
import java.util.*;

/**
 * Films the trailer: sets up battles shot by shot, plays them in the real game, and writes down what it draws and the
 * sound it makes. film.js turns the drawing into films. Run film.sh, which does it all. The shots are in Shots.java.
 */
public final class Film {
    static final int FPS = 30;
    static final float DT = 1f / FPS;
    /** The trailer runs to one piece of music, and every cut falls on the first beat of a bar. */
    static final int MUSIC = Synth.M_INTERCEPT;

    static final float BAR = 4 * 60 / 124f;

    interface Act {
        void at(float t);
    }

    /** One shot. Without a camera of its own it shows what the player sees. */
    static final class Shot {
        final String name;
        final int bars;
        final String caption;
        /** Seconds that play before it starts, and how much of the music's battle layers there is. */
        float lead = 1, heat = 1;
        /** Sets the scene, runs before every picture, and points the camera. */
        Runnable set;

        Act act, camera;
        boolean card;
        /** Where the words go, if not in the middle at the bottom. */
        float[] place;

        void at(float x, float y) {
            place = new float[] {x, y};
        }

        Shot(String name, int bars, String caption) {
            this.name = name;
            this.bars = bars;
            this.caption = caption;
        }

        /** Shots without words also make up the loop at the top of the website. */
        boolean loop() {
            return caption.isEmpty() && !card;
        }
    }

    static App app;
    static Phone phone;
    static int w, h;
    static World world;
    static Ship me;

    static final class Phone implements Platform {
        final float[] tilt = {0, 0};
        boolean sensor = true;
        final Update update = new Update();

        @Override
        public String loadSave() {
            return null;
        }

        @Override
        public void writeSave(String t) {}

        @Override
        public void promptText(String a, String c, java.util.function.Consumer<String> d) {}

        @Override
        public void vibrate(int ms) {}

        @Override
        public float[] tilt() {
            return sensor ? tilt : null;
        }

        @Override
        public void recenterTilt() {}

        @Override
        public boolean consumeShake() {
            return false;
        }

        @Override
        public void setMaxRefresh(boolean on) {}

        @Override
        public Update update() {
            return update;
        }

        @Override
        public void checkForUpdate() {}

        @Override
        public void installUpdate() {}

        @Override
        public String version() {
            return "";
        }

        @Override
        public void openUrl(String u) {}

        @Override
        public void p2pStartHost() {}

        @Override
        public void p2pStartScan() {}

        @Override
        public void p2pConnect(String a) {}

        @Override
        public void p2pStop() {}

        @Override
        public void requestP2pPermission() {}

        @Override
        public List<Peer> p2pPeers() {
            return new ArrayList<>();
        }

        @Override
        public InetAddress p2pOwnerAddress() {
            return null;
        }

        @Override
        public String p2pStatus() {
            return "WI-FI DIRECT READY";
        }
    }

    /** The picture a shot begins with, counted from the start of the trailer, so rounding never adds up. */
    static int pictures(int bars) {
        return Math.round(bars * BAR * FPS);
    }

    public static void main(String[] a) throws Exception {
        File dir = new File(a[0]);
        w = Integer.parseInt(a[1]);
        h = Integer.parseInt(a[2]);
        boolean draft = a[3].equals("draft");
        List<String> names = Arrays.asList(a).subList(4, a.length);
        if (a[3].equals("names")) {
            for (Shot s : Shots.all()) {
                System.out.println(s.name + (s.loop() ? " loop" : ""));
            }
            return;
        }
        if (a[3].equals("sound")) {
            sound(dir);
            return;
        }
        int bar = 0;
        for (Shot s : Shots.all()) {
            if (names.isEmpty() || names.contains(s.name)) {
                shoot(s, pictures(bar + s.bars) - pictures(bar), dir, draft);
            }
            bar += s.bars;
        }
        System.exit(0);
    }

    private static void shoot(Shot s, int n, File dir, boolean draft) throws Exception {
        try (PrintWriter out =
                        new PrintWriter(new BufferedWriter(new FileWriter(new File(dir, s.name + ".calls")), 1 << 20));
                OutputStream pcm = new BufferedOutputStream(new FileOutputStream(new File(dir, s.name + ".pcm")))) {
            GLES30.out = out;
            GLES30.resourcesOnly = true;
            phone = new Phone();
            app = new App(phone);
            app.synth.await();
            app.synth.musicOn = false;
            app.prefs.named = true;
            app.prefs.autoUpdate = false;
            app.prefs.killCam = false;
            app.prefs.view = 0;
            app.prefs.difficulty = 1;
            app.surfaceCreated();
            app.surfaceChanged(w, h);
            app.frame(DT);
            s.set.run();
            int before = Math.round(s.lead * FPS);
            for (int i = -before; i < n; i++) {
                float t = i * DT;
                world = app.world;
                me = app.me;
                if (s.act != null) {
                    s.act.at(t);
                }
                boolean on = i >= 0 && (!draft || i % 10 == 5);
                // With a camera of its own, the game's picture is thrown away and the same moment drawn from there.
                if (on && s.camera == null) {
                    GLES30.resourcesOnly = false;
                }
                app.frame(DT);
                hear(app.synth, i >= 0 ? pcm : null, RATE_STEP);
                if (on) {
                    GLES30.resourcesOnly = false;
                    if (s.camera != null) {
                        draw(s, t);
                    }
                    words(s, t, n * DT);
                    out.println("[\"picture\"]");
                }
                GLES30.resourcesOnly = true;
            }
            app.shutdown();
            System.out.println(s.name + ": " + n + " pictures");
        }
    }

    private static void draw(Shot s, float t) {
        World v = app.world;
        app.smoother.blendIn(v, 1 - V3.clamp(app.acc / World.DT, 0, 1));
        app.scene.camera.setFov(50);
        s.camera.at(t);
        app.scene.drawBackdrop(v.env);
        app.scene.drawWorld(v);
        app.scene.drawEffects(v, null);
        app.scene.drawLensFlare(v.env);
        app.smoother.blendOut();
    }

    /** What is written over the picture, in the game's own letters. */
    private static void words(Shot s, float t, float secs) {
        Ui ui = app.ui;
        float W = ui.w, H = ui.h;
        if (s.caption.isEmpty() && !s.card && finger == null) {
            return;
        }
        ui.begin();
        if (finger != null && t < finger[2]) {
            ui.disc(finger[0], finger[1], 15, 0xFFFFFF, .45f * V3.clamp((finger[2] - t) / .15f, 0, 1));
        }
        if (!s.caption.isEmpty()) {
            float a = V3.clamp(Math.min((t - .1f) / .25f, (secs - .15f - t) / .25f), 0, 1);
            if (s.place == null) {
                ui.gradV(0, H * .7f, W, H * .3f, 0x020814, 0, .97f * a);
            }
            ui.text(
                    s.caption,
                    s.place == null ? W / 2 : s.place[0],
                    s.place == null ? H - 32 : s.place[1],
                    s.place == null ? 13 : 12,
                    0xFFFFFF,
                    a,
                    1);
        }
        if (s.card) {
            float a = V3.clamp((t - .1f) / .4f, 0, 1), b = V3.clamp((t - .7f) / .4f, 0, 1), x = W * .09f;
            ui.gradH(0, 0, W * .75f, H, 0x020814, .85f, 0);
            ui.text("COBALT", x, 96, 50, 0xFFFFFF, a, 0);
            ui.text("WING", x, 156, 50, Ui.COBALT, a, 0);
            ui.gradH(x, 216, 290, 1, Ui.AMBER, a, 0);
            ui.text("FREE AND OPEN SOURCE, FOR ANDROID", x, 230, 9.5f, Ui.INK, b, 0);
            ui.text("LIONBLAZE55.GITHUB.IO/COBALT-WING", x, 250, 9.5f, Ui.AMBER, b, 0);
            ui.rect(0, 0, W, H, 0x000000, V3.clamp((t - secs + .6f) / .5f, 0, 1));
        }
        ui.end();
    }

    // ---- For the shots with buttons: a finger on the screen ----------------------------------

    /** Where the finger was last, and until when it shows. */
    private static float[] finger;

    private static final Set<Float> tapped = new HashSet<>();
    /** Taps at a moment of the shot, once. Call it before every picture. */
    static void tap(float t, float when, float x, float y) {
        if (t < when || !tapped.add(when * 1000 + x)) {
            return;
        }
        float k = w / app.ui.w;
        app.touchEvent(0, 5, x * k, y * k);
        app.touchEvent(2, 5, x * k, y * k);
        finger = new float[] {x, y, when + .35f};
    }

    static void forget() {
        finger = null;
        tapped.clear();
    }

    // ---- Sound -------------------------------------------------------------------------------

    private static final int RATE_STEP = Synth.RATE / FPS;
    private static final short[] buf = new short[RATE_STEP * 2];

    private static void hear(Synth s, OutputStream to, int n) throws IOException {
        s.fill(buf, n);
        if (to != null) {
            for (int i = 0; i < n * 2; i++) {
                to.write(buf[i] & 255);
                to.write(buf[i] >> 8 & 255);
            }
        }
    }

    /** One music track under the sound of every shot. The music steps back for a moment under anything loud. */
    private static void sound(File dir) throws Exception {
        Synth music = new Synth();
        music.await();
        music.track = MUSIC;
        music.masterVolume = 1;
        music.musicVolume = .62f;
        int total = 0;
        for (Shot s : Shots.all()) {
            total += s.bars;
        }
        float duck = 0;
        int at = 0, end = pictures(total), bar = 0;
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(new File(dir, "trailer.pcm")))) {
            for (Shot s : Shots.all()) {
                byte[] d = java.nio.file.Files.readAllBytes(new File(dir, s.name + ".pcm").toPath());
                music.intensity = s.heat;
                bar += s.bars;
                for (int p = 0; at < pictures(bar); p++, at++) {
                    music.fill(buf, RATE_STEP);
                    float loud = 0;
                    int from = p * RATE_STEP * 4;
                    for (int i = 0; i < RATE_STEP * 2; i += 8) {
                        loud = Math.max(
                                loud, Math.abs((short) (d[from + i * 2] & 255 | d[from + i * 2 + 1] << 8)) / 32768f);
                    }
                    float want = V3.clamp((loud - .35f) * .9f, 0, .4f), was = duck;
                    duck = want > duck ? want : duck + (want - duck) * .12f;
                    float edge = Math.min(1, Math.min((at + 1) / 8f, (end - at) / 45f));
                    for (int i = 0; i < RATE_STEP * 2; i++) {
                        float k = i / (RATE_STEP * 2f),
                                v =
                                        (buf[i] * (1 - was - (duck - was) * k)
                                                        + (short) (d[from + i * 2] & 255 | d[from + i * 2 + 1] << 8)
                                                                * .8f)
                                                / 32768f
                                                * edge;
                        int q = (int) (Math.tanh(v) * 32000);
                        out.write(q & 255);
                        out.write(q >> 8 & 255);
                    }
                }
            }
        }
    }

    // ---- Setting a scene -----------------------------------------------------------------------

    /** An empty arena with the player in it. */
    static void arena(int env, int ship) {
        Config c = new Config();
        c.mode = World.MODE_TDM;
        c.env = env;
        c.scoreLimit = 99;
        c.seed = 5;
        c.roster.add(new Slot("PILOT", 0, fit(ship), false));
        World v = new World(c, true);
        app.beginMatch(v, v.ships.get(0));
        world = v;
        me = app.me;
    }

    static void mission(int m, int ship) {
        app.prefs.currentShip = ship;
        app.missionIdx = m;
        app.startMission(m);
        app.cams.introT = 0;
        world = app.world;
        me = app.me;
        for (Ship s : world.ships) {
            if (s != me) {
                s.active = false;
                s.alive = false;
            }
        }
        app.hud.comms.queue.clear();
    }

    static Loadout fit(int ship) {
        Loadout l = new Loadout(ship, Gun.PULSE, Secondary.MISSILE, ShipModule.SHIELD, ShipModule.BURNER);
        l.sanitize();
        return l;
    }

    /** Another ship. Hollow ones are team 1. It flies itself if it is a bot, and otherwise does what the shot says. */
    static Ship add(String name, int team, int ship, boolean bot) {
        Ship s = world.addShip(name, team, fit(ship), true);
        s.bot = bot;
        s.alive = true;
        s.hull = s.st.hull;
        s.shield = s.st.shield;
        s.ammo = s.st.ammo;
        s.evades = s.st.evades;
        s.respawnT = 0;
        return s;
    }

    static void put(Ship s, V3 at, V3 facing) {
        V3 d = facing.minus(at).norm();
        s.pos.set(at);
        s.yaw = (float) Math.atan2(-d.x, -d.z);
        s.pitch = (float) Math.asin(d.y);
        s.bank = 0;
        s.rot.set(Quat.yawPitchBank(s.yaw, s.pitch, 0));
        s.speed = s.st.speed * .8f;
        s.vel.set(d.times(s.speed));
    }

    /** Steers a ship toward a point, whoever flies it. */
    static void steer(Ship s, V3 to, float throttle) {
        float[] st = Bot.steer(s, to);
        s.in.throttle = throttle;
        s.in.pitch = st[0];
        s.in.roll = st[1];
        if (s == me) {
            phone.tilt[0] = st[0] * .31f;
            phone.tilt[1] = st[1] * .31f;
            app.controls.throttleSet = throttle;
        }
    }

    static void hold(Ship s, int button, boolean down) {
        if (down) {
            s.in.buttons |= button;
        } else {
            s.in.buttons &= ~button;
        }
    }

    static V3 v(double x, double y, double z) {
        return new V3((float) x, (float) y, (float) z);
    }

    /** A point beside a ship, in its own directions but level: right, up, back. */
    static V3 beside(Ship s, double right, double up, double back) {
        V3 f = s.vel.len() > 1 ? s.vel.norm() : s.rot.forward(),
                r = f.cross(v(0, 1, 0)).norm();
        return s.pos.plus(r.times((float) right)).plus(v(0, up, 0)).plus(f.times((float) -back));
    }

    static float ease(float a, float b, float t, float secs) {
        float k = V3.clamp(t / secs, 0, 1);
        return a + (b - a) * k * k * (3 - 2 * k);
    }
}
