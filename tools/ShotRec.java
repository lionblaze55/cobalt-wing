import android.opengl.GLES30;
import io.github.lionblaze55.cobaltwing.content.*;
import io.github.lionblaze55.cobaltwing.core.*;
import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Dreadnought;
import io.github.lionblaze55.cobaltwing.core.Event;
import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.MatchSetup;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.game.App;
import io.github.lionblaze55.cobaltwing.game.Platform;
import io.github.lionblaze55.cobaltwing.game.Prefs;
import io.github.lionblaze55.cobaltwing.game.Update;
import io.github.lionblaze55.cobaltwing.net.Client;
import io.github.lionblaze55.cobaltwing.net.Host;
import io.github.lionblaze55.cobaltwing.render.Ui;
import java.io.*;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.List;

/** Plays the real App class on a desktop JVM: taps through screens and records GL frames for tools/replay.html. */
public class ShotRec {
    static class Fake implements Platform {
        public String save;
        public float[] tiltV = {0, 0};
        public boolean sensor = true;

        @Override
        public String loadSave() {
            return save;
        }

        @Override
        public void writeSave(String t) {
            save = t;
        }

        @Override
        public void promptText(String a, String c, java.util.function.Consumer<String> d) {
            if (answer != null) {
                d.accept(answer);
            }
        }

        /** The file that was written last, and is picked next. */
        public String file;

        @Override
        public void exportFile(String name, String text, java.util.function.Consumer<Boolean> done) {
            file = text;
            done.accept(true);
        }

        @Override
        public void importFile(java.util.function.Consumer<String> done) {
            done.accept(file);
        }

        /** What is typed when the game asks for a name. */
        public String answer;

        @Override
        public void vibrate(int ms) {}

        @Override
        public float[] tilt() {
            return sensor ? tiltV : null;
        }

        @Override
        public void recenterTilt() {}

        /** What the game last said it needs. */
        public int fps;

        public boolean lit, feeling;

        @Override
        public void pace(int fps) {
            this.fps = fps;
        }

        @Override
        public void keepScreenOn(boolean on) {
            lit = on;
        }

        @Override
        public void feelMotion(boolean on) {
            feeling = on;
        }

        @Override
        public boolean consumeShake() {
            return false;
        }

        @Override
        public void setMaxRefresh(boolean h) {}

        public final Update up = new Update();

        @Override
        public Update update() {
            return up;
        }

        @Override
        public void checkForUpdate() {}

        @Override
        public void installUpdate() {}

        @Override
        public String version() {
            return "0.11.1";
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
            return Arrays.asList(new Peer("GALAXY S24", "aa:bb", true), new Peer("PIXEL 8", "cc:dd", false));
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

    static App app;
    static Fake plat;
    static int W = Integer.getInteger("w", 1560), H = Integer.getInteger("h", 720);
    static File dir;

    // ---- Tapping and taking pictures ----

    static void tap(float vx, float vy) {
        float k = W / vw();
        app.touchEvent(0, 5, vx * k, vy * k);
        app.frame(1 / 60f);
        app.touchEvent(2, 5, vx * k, vy * k);
        app.frame(1 / 60f);
        app.frame(1 / 60f);
    }

    static void shot(String name) throws Exception {
        PrintWriter w = new PrintWriter(new BufferedWriter(new FileWriter(new File(dir, name + ".frame"))));
        GLES30.resourcesOnly = false;
        GLES30.out = w;
        app.frame(1 / 60f);
        GLES30.out = setup;
        GLES30.resourcesOnly = true;
        w.close();
        System.out.println("shot " + name + " screen=" + app.debug.screen());
    }

    static PrintWriter setup;

    static float vw() {
        return Math.max(Ui.MIN_W, 360f * W / H);
    }

    static float vh() {
        return vw() * H / W;
    }

    static void fly(int frames) {
        for (int i = 0; i < frames; i++) {
            World w = app.debug.world();
            if (w == null) {
                break;
            }
            autoFly(w);
            app.frame(1 / 60f);
        }
    }

    // ---- All of it, or one of the sets below ----

    public static void main(String[] a) throws Exception {
        dir = new File(a[0]);
        dir.mkdirs();
        setup = new PrintWriter(new BufferedWriter(new FileWriter(new File(dir, "setup.frame"))));
        GLES30.out = setup;
        GLES30.resourcesOnly = true;
        plat = new Fake();
        app = new App(plat);
        app.debug.seed = 7; // The same pictures every time.
        app.surfaceCreated();
        app.surfaceChanged(W, H);
        for (int i = 0; i < 30; i++) {
            app.frame(1 / 60f);
        }
        float bx = vw() - 214 + 98, k = W / vw();
        shot("01_title");
        ShotRec.a = a;
        if (a.length > 1 && a[1].equals("hud")) { // The flight display in each view, and the stick.
            for (int v = 0; v < 3; v++) {
                start(3, 1, v, 58);
                fly(60 * 6);
                shot("h" + v + "_view");
                leave();
            }
            start(8, 2, 1, 58);
            fly(60 * 9);
            shot("h3_cockpit_rings");
            leave();
            start(7, 3, 1, 58);
            app.debug.throttle = 2;
            for (int f = 0; f < 80; f++) {
                app.frame(1 / 60f);
            }
            shot("h4_cockpit_boost");
            app.debug.throttle = -1;
            leave();
            start(8, 1, 2, 58);
            fly(60 * 3);
            app.touchEvent(0, 9, (vw() - 158) * k, (360 - 134) * k);
            for (int f = 0; f < 14; f++) {
                app.frame(1 / 60f);
            }
            app.debug.kill();
            app.frame(1 / 60f);
            shot("h6_roll_and_kill");
            app.touchEvent(2, 9, 0, 0);
            leave();
            app.prefs.control = Prefs.CTRL_TOUCH;
            start(6, 1, 0, 58);
            fly(60 * 5);
            app.touchEvent(0, 7, 20 * 2, 330 * 2);
            app.frame(1 / 60f);
            app.touchEvent(1, 7, 120 * 2, 300 * 2);
            for (int f = 0; f < 20; f++) {
                app.frame(1 / 60f);
            }
            shot("h5_stick");
            app.touchEvent(2, 7, 0, 0);
            app.frame(1 / 60f);
            leave();
            start(4, 1, 2, 58);
            run(120);
            tap(80, 47);
            run(3);
            shot("h7_fighter");
            app.debug.open("HOWTO");
            run(2);
            shot("h8_howto");
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("extras")) {
            // Paint, medals, music test, and the flight display over Titan.
            app.debug.medals(2);
            for (int p = 1; p < 7; p++) {
                app.debug.paint(p);
                app.debug.ship(p % 4);
                app.debug.hangar(3.6f);
                for (int i = 0; i < 3; i++) {
                    app.frame(.016f);
                }
                shot("e" + p + "_paint");
            }
            tap(vw() * .53f + 60, 217);
            shot("e6b_paint_list");
            app.debug.mission(5);
            app.frame(.016f);
            shot("e7_briefing");
            app.debug.settings();
            app.frame(.016f);
            for (int i = 0; i < 4; i++) {
                tap(vw() - 60, 50 + 5 * 41 + 20);
            }
            shot("e8_music_test");
            app.debug.paint(6);
            app.debug.paint(0);
            start(12, 1, 2, 58);
            fly(60 * 3);
            app.debug.kill();
            shot("e9_titan_chase");
            leave();
            start(12, 1, 0, 58);
            fly(60 * 3);
            for (int i = 0; i < 9; i++) {
                fly(18);
                shot("e9b" + i);
            }
            leave();
            start(1, 1, 1, 58);
            fly(60 * 2);
            World w = app.debug.world();
            Ship me = app.debug.me();
            plat.tiltV = new float[] {0, 0};
            me.pos.set(new V3(0, 0, -(w.collisions.zone()[2] - 260)));
            me.yaw = .5f;
            me.pitch = 0;
            for (int f = 0; f < 70; f++) {
                app.frame(1 / 60f);
            }
            shot("eA_edge_taught");
            leave();
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("end")) {
            ends();
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("zone")) {
            // The edge of the combat zone: ceiling, a wall beside you, a corner, and past it.
            start(0, 1, 2, 58);
            World w = app.debug.world();
            Ship me = app.debug.me();
            float[] lim = w.collisions.zone();
            plat.tiltV = new float[] {0, 0};
            me.pos.set(new V3(0, lim[1] - 430, 0));
            me.yaw = 0;
            me.pitch = 1.1f;
            for (int f = 0; f < 40; f++) {
                app.frame(1 / 60f);
            }
            shot("z0_ceiling_far");
            for (int f = 0; f < 75; f++) {
                app.frame(1 / 60f);
            }
            shot("z1_ceiling_near");
            for (int f = 0; f < 70; f++) {
                app.frame(1 / 60f);
            }
            shot("z2_ceiling_through");
            me.boundaryT = 0;
            me.pos.set(new V3(lim[0] - 140, 0, 0));
            me.yaw = 0;
            me.pitch = 0;
            for (int f = 0; f < 40; f++) {
                app.frame(1 / 60f);
            }
            shot("z3_wall_beside");
            me.boundaryT = 0;
            me.pos.set(new V3(lim[0] - 200, 0, -(lim[2] - 520)));
            me.yaw = 0;
            me.pitch = 0;
            for (int f = 0; f < 40; f++) {
                app.frame(1 / 60f);
            }
            shot("z4_corner");
            app.prefs.view = 1;
            me.boundaryT = 0;
            me.pos.set(new V3(0, 100, -(lim[2] - 330)));
            me.yaw = 0;
            me.pitch = 0;
            for (int f = 0; f < 50; f++) {
                app.frame(1 / 60f);
            }
            shot("z5_cockpit_wall");
            leave();
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("audit")) {
            audit();
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("map")) {
            // The mission map as it opens for players at different points in the campaign.
            for (int done : new int[] {0, 4, 9, 13, 17, 19}) {
                app.debug.progress(done);
                app.debug.settings();
                app.frame(.016f);
                app.back();
                app.frame(.016f);
                app.frame(.016f);
                tap(bx, 22 + 20);
                shot("p" + (done < 10 ? "0" : "") + done + "_map");
                app.back();
                app.frame(.016f);
                app.frame(.016f);
            }
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("chase")) { // Each ship as you see it in flight, firing.
            for (int sh = 0; sh < 4; sh++) {
                for (int v = 2; v >= 1; v--) {
                    start(3, sh, v, 58);
                    fly(60 * 4);
                    app.touchEvent(0, 9, (vw() - 74) * k, 290 * k);
                    fly(50);
                    shot("c" + sh + "_" + v);
                    app.touchEvent(2, 9, 0, 0);
                    app.frame(1 / 60f);
                    leave();
                }
            }
            app.debug.settings();
            app.frame(.016f);
            app.back();
            app.frame(.016f);
            app.frame(.016f);
            shot("c9_title");
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("new")) {
            fresh();
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("exhaust")) {
            exhaust();
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("school")) {
            school();
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("arsenal")) {
            arsenal();
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("menus")) {
            menus();
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("site")) {
            site();
            setup.close();
            System.exit(0);
        }
        if (a.length > 1 && a[1].equals("update")) {
            app.debug.settings();
            shot("u1_settings");
            app.prefs.control = Prefs.CTRL_TOUCH;
            shot("u1_settings_touch");
            for (int i = 0; i < 4; i++) { // Up to the biggest stick
                app.touchEvent(0, 3, W * .42f, 110 * 2);
                app.frame(1 / 60f);
                app.touchEvent(2, 3, W * .42f, 110 * 2);
                app.frame(1 / 60f);
            }
            shot("u1_stick_size");
            app.prefs.stickSize = 1;
            app.prefs.control = Prefs.CTRL_TILT;
            start(3, 1, 2, 55);
            app.back();
            app.frame(.016f);
            shot("u0_pause");
            app.back();
            app.frame(.016f);
            leave();
            app.debug.settings();
            app.frame(.016f);
            plat.up.version = "0.12.0";
            plat.up.notes = Update.cleanNotes("- **New arena.** Fly through the wreck of a colony ship, with\n"
                    + "  tight corridors and a reactor core.\n"
                    + "- **Steadier multiplayer.** Ships no longer jump when the signal drops.\n"
                    + "- Missiles are easier to see against the nebula.");
            plat.up.state = Update.State.AVAILABLE;
            app.back();
            app.frame(.016f);
            plat.up.state = Update.State.AVAILABLE;
            shot("u2_popup");
            plat.up.state = Update.State.DOWNLOADING;
            plat.up.progress = .42f;
            shot("u3_download");
            setup.close();
            System.exit(0);
        }
        if (a.length > 1) { // Ship beauty shots only.
            int[] shapes = {0, 3, 5, 2, 8, 9, 10};
            float[] turns = {6.9f, 11.2f, 8.6f, 13.4f};
            for (int i = 0; i < shapes.length; i++) {
                for (int v = 0; v < turns.length; v++) {
                    app.debug.shape = shapes[i];
                    app.debug.team = i >= 4 ? 1 : 0;
                    app.debug.hangar(turns[v]);
                    app.frame(0);
                    shot("s" + i + "_" + v);
                }
            }
            setup.close();
            System.exit(0);
        }
        tap(bx, 22 + 20);
        shot("02_map");
        app.touchEvent(0, 9, 500 * k, 200 * k);
        app.frame(.016f);
        for (int i = 1; i <= 10; i++) {
            app.touchEvent(1, 9, (500 - i * 45) * k, (200 - i * 6) * k);
            app.frame(.016f);
        }
        app.touchEvent(2, 9, 50 * k, 140 * k);
        app.frame(.016f);
        app.frame(.016f);
        shot("03_map_dragged");
        app.debug.mission(6);
        app.frame(.016f);
        shot("04_briefing");
        tap(vw() * .56f + 60, 70);
        for (int i = 0; i < 4; i++) {
            app.frame(.016f);
        }
        shot("05_hangar");
        app.back();
        app.frame(.016f);
        app.frame(.016f);
        tap(vw() - 80, vh() - 40);
        for (int i = 0; i < 80; i++) {
            app.frame(1 / 60f);
        }
        shot("06_intro");
        app.debug.skipIntro();
        app.frame(1 / 60f);
        fly(100);
        shot("07_hud_radio");
        fly(60 * 14);
        shot("08_hud_fight");
        for (int tries = 0; tries < 900; tries++) {
            fly(1);
            if (app.debug.me() != null && app.debug.me().lockT > .3f && app.debug.me().lockT < .9f && tries % 8 < 4) {
                break;
            }
        }
        shot("09_hud_locking");
        for (int tries = 0; tries < 600; tries++) {
            fly(1);
            if (app.debug.me() != null && app.debug.me().lockT >= 1) {
                break;
            }
        }
        app.debug.award();
        app.frame(1 / 60f);
        shot("10_hud_locked_award");
        plat.sensor = false;
        fly(30);
        shot("11_hud_touch_stick");
        setup.close();
        System.out.println("done");
        System.exit(0);
    }

    // ---- The sets ----

    /** Starts mission m with one of the four ships and skips the opening. */
    static void start(int m, int ship, int view, float fov) {
        app.debug.ship(ship);
        app.debug.mission(m);
        app.prefs.view = view;
        app.prefs.fov = fov;
        app.frame(.016f);
        tap(vw() - 80, vh() - 40);
        app.debug.skipIntro();
        app.frame(1 / 60f);
    }

    /** Every lesson of the tutorials, with tilt and with the stick, and the offer to fly the first one. */
    static void school() throws Exception {
        for (int stick = 0; stick < 2; stick++) {
            app.prefs.control = stick == 0 ? Prefs.CTRL_TILT : Prefs.CTRL_TOUCH;
            String how = stick == 0 ? "t" : "s";
            for (int m = Mission.BOOT_CAMP; m <= Mission.DOGFIGHTING; m++) {
                app.debug.settings();
                app.frame(.016f);
                start(m, 1, 0, 60);
                School s = app.debug.world().school;
                for (int i = 0; i < s.count(); i++) {
                    Lesson l = s.lesson();
                    // To where there is something to see
                    for (int t = 0; t < 900 && !(l == Lesson.DODGE ? s.rollNow : t > 130); t++) {
                        if (l == Lesson.HEAT) {
                            app.debug.me().heat = .7f;
                        }
                        app.frame(1 / 60f);
                    }
                    shot("s_" + how + "_" + l.ordinal() + "_" + l);
                    if (l == Lesson.STEER) {
                        s.done = 5;
                        run(40);
                        shot("s_" + how + "_good");
                    }
                    s.skip();
                }
            }
        }
        app.debug.open("HOWTO");
        run(3);
        shot("s_howto");
        plat = new Fake();
        plat.save = null;
        app = new App(plat);
        app.surfaceCreated();
        app.surfaceChanged(W, H);
        run(3);
        shot("s_offer");
    }

    /** The railgun, the lance and torpedoes in flight, saved loadouts, the save file, and the table after a big match. */
    static void arsenal() throws Exception {
        plat.answer = "SNIPER";
        app.debug.ship(1);
        Loadout l = app.prefs.hangar[1];
        l.gun = Gun.LANCE;
        l.secondary = Secondary.RAIL;
        app.debug.hangar(3.6f);
        run(2);
        shot("a_hangar");
        float x = 34 + (vw() - 92) / 2 + 24, w = (vw() - 92) / 2;
        tap(x + w / 2, vh() - 23);
        run(2);
        shot("a_reset");
        app.back();
        run(2);
        tap(x + w - 55, 24);
        run(2);
        shot("a_list_empty");
        tap(x + w / 2, 68);
        run(2);
        l = app.prefs.hangar[1];
        l.gun = Gun.SCATTER;
        l.secondary = Secondary.TORPEDO;
        plat.answer = "TRENCH RUN";
        run(2);
        tap(x + w / 2, 110);
        run(2);
        shot("a_list");
        run(200);
        boolean wide = w > 260;
        float ix = x + w - (wide ? 101 : 86);
        app.prefs.hangar[1].gun = Gun.BEAM;
        run(2);
        shot("a_changed");
        plat.answer = "SNIPER";
        tap(x + w / 2, 48 + 84 + 19);
        run(2);
        shot("a_taken");
        app.back();
        run(2);
        tap(ix + 48, 67);
        tap(ix + 48, 67);
        tap(ix + 48, 67);
        run(6);
        shot("a_full");
        tap(x + w - 55, 24);
        run(2);
        shot("a_main");
        Loadout own = app.prefs.hangar[1].copy();
        tap(x + 40, 65);
        run(2);
        tap(x + 40, 60);
        run(2);
        shot("p_gun");
        app.back();
        run(2);
        tap(x + 40, 103);
        run(2);
        tap(x + 40, 60);
        run(2);
        shot("p_pylon");
        app.back();
        run(2);
        tap(x + 40, 141);
        run(2);
        tap(x + 40, 48 + 7 * (vh() - 54) / 9 + 14);
        run(2);
        shot("p_bay");
        app.back();
        run(2);
        tap(x + 40, 217);
        run(2);
        shot("p_paint");
        app.back();
        run(2);
        app.prefs.hangar[1] = own;
        tap(x + w - 55, 24);
        tap(x + 40, 66);
        run(200);
        shot("p_undo");
        app.back();
        run(2);
        app.debug.ship(3);
        run(2);
        shot("a_bulwark");
        app.debug.ship(1);
        run(2);
        app.debug.settings();
        run(2);
        shot("a_settings");
        tap(34 + 2 * ((vw() - 92) / 4 + 8) + 20, 322);
        run(2);
        shot("a_file");
        app.back();
        run(2);
        for (int view = 0; view < 3; view += 2) {
            start(4, 1, view, 58);
            run(150);
            World w2 = app.debug.world();
            Ship me = app.debug.me();
            Ship e = null;
            for (Ship s : w2.ships) {
                if (s.team != me.team && s.alive) {
                    e = s;
                }
            }
            float bx = vw() - 170, by = vh() - 48;
            for (int i = 0; i < 66; i++) {
                e.pos.set(me.pos.plus(me.rot.forward().times(260)).plus(new V3(0, 3, 0)));
                e.hull = 60;
                if (i == 1) {
                    app.touchEvent(0, 9, (plat.sensor ? 62 : bx) * W / vw(), (plat.sensor ? vh() - 62 : by) * W / vw());
                }
                app.frame(1 / 60f);
                if (i == 40) {
                    shot("b" + view + "_charging");
                }
            }
            shot("b" + view + "_perfect");
            for (int i = 0; i < 40; i++) {
                e.pos.set(me.pos.plus(me.rot.forward().times(260)).plus(new V3(0, 3, 0)));
                app.frame(1 / 60f);
            }
            shot("b" + view + "_late");
            app.touchEvent(2, 9, (plat.sensor ? 62 : bx) * W / vw(), (plat.sensor ? vh() - 62 : by) * W / vw());
            run(4);
            shot("b" + view + "_fired");
            run(14);
            shot("b" + view + "_after");
            app.touchEvent(0, 9, (vw() - 74) * W / vw(), (vh() - 70) * W / vw());
            run(4);
            shot("b" + view + "_lance0");
            run(3);
            shot("b" + view + "_lance");
            app.touchEvent(2, 9, (vw() - 74) * W / vw(), (vh() - 70) * W / vw());
            leave();
        }
        for (int many = 0; many < 2; many++) {
            app.debug.skirmish(World.MODE_TDM, many == 0 ? 3 : 5, many == 0 ? 3 : 7);
            fly(60 * 100);
            app.debug.world().state = World.TEAM0_WON;
            run(300);
            shot("c_table" + many);
            leave();
        }
    }

    /** The end of a match in each kind of game. */
    static void ends() throws Exception {
        app.debug.progress(6);
        start(4, 1, 2, 58);
        World w = app.debug.world();
        fly(60 * 25);
        app.debug.me().deaths = 0;
        w.state = World.TEAM0_WON;
        run(260);
        shot("e0_mission");
        app.back();
        run(2);
        start(4, 1, 2, 58);
        fly(60 * 6);
        app.debug.world().state = World.TEAM1_WON;
        run(260);
        shot("e1_failed");
        app.back();
        run(2);
        int[] modes = {World.MODE_TDM, World.MODE_CTF, World.MODE_KOTH, World.MODE_SURVIVAL};
        for (int i = 0; i < modes.length; i++) {
            app.debug.skirmish(modes[i], i == 0 ? Env.BELT : Env.ORBIT, i == 0 ? 11 : 5);
            fly(60 * (i == 0 ? 75 : 25));
            app.debug.world().state = i == 1 ? World.DRAW : World.TEAM0_WON;
            run(260);
            shot("e2_mode" + i);
            app.back();
            run(2);
        }
        app.debug.daily(20815);
        run(2);
        tap(vw() - 80, vh() - 40);
        run(3);
        app.debug.skipIntro();
        fly(60 * 10);
        if (app.debug.world() != null) {
            app.debug.world().state = World.TEAM0_WON;
            run(260);
            shot("e6_daily");
            app.back();
            run(2);
        }
        app.debug.open("LOBBY");
        app.debug.host().setup.setBots(5);
        app.debug.host().setup.seats.get(2).skill = 0;
        app.debug.host().setup.seats.get(3).skill = 2;
        Client j =
                new Client(InetAddress.getByName("127.0.0.1"), app.debug.host().port(), "ALICE", new Loadout(2, 0, 0));
        Input none = new Input();
        for (int i = 0; i < 200 && app.debug.host().humans() < 2; i++) {
            app.frame(1 / 60f);
            j.update(1 / 60f, none);
            Thread.sleep(5);
        }
        shot("d0_lobby");
        tap(60, 80);
        shot("d1_self");
        tap(60, 80 + 30);
        shot("d2_bot");
        app.debug.host().setup.setBots(14);
        run(2);
        shot("d3_full");
        app.debug.host().setup.mode = World.MODE_SURVIVAL;
        app.debug.host().setup.setBots(5);
        run(2);
        shot("d4_coop");
        j.close();
        leave();
        Host o = new Host("HOST", new Loadout(1, 0, 0), 47118);
        o.setup.seats.get(1).skill = 2;
        app.debug.join(InetAddress.getByName("127.0.0.1"), 47118);
        for (int i = 0; i < 200; i++) {
            app.frame(1 / 60f);
            o.update(1 / 60f);
            Thread.sleep(3);
        }
        shot("d5_guest");
        o.close();
        leave();
        app.debug.open("LOBBY");
        app.debug.host().setup.setBots(13);
        app.debug.host().setup.mode = World.MODE_CTF;
        Client[] g = new Client[2];
        Input idle = new Input();
        for (int i = 0; i < 2; i++) {
            g[i] = new Client(
                    InetAddress.getByName("127.0.0.1"),
                    app.debug.host().port(),
                    i == 0 ? "ALICE" : "BOB",
                    new Loadout(2 + i, 0, 0));
        }
        for (int i = 0; i < 200 && app.debug.host().humans() < 3; i++) {
            app.frame(1 / 60f);
            for (Client c : g) {
                c.update(1 / 60f, idle);
            }
            Thread.sleep(5);
        }
        tap(vw() - 80, vh() - 36);
        for (int i = 0; i < 60 * 12; i++) {
            if (app.debug.world() != null) {
                autoFly(app.debug.world());
            }
            app.frame(1 / 60f);
            for (Client c : g) {
                c.update(1 / 60f, idle);
                if (c.world != null) {
                    c.world.step();
                }
            }
            Thread.sleep(1);
        }
        app.debug.world().state = World.TEAM0_WON;
        for (int i = 0; i < 400; i++) {
            app.frame(1 / 60f);
            g[0].vote = i > 100;
            for (Client c : g) {
                c.update(1 / 60f, idle);
            }
            Thread.sleep(2);
        }
        shot("e7_host");
        app.debug.host().vote = true;
        for (int i = 0; i < 60; i++) {
            app.frame(1 / 60f);
            for (Client c : g) {
                c.update(1 / 60f, idle);
            }
            Thread.sleep(2);
        }
        shot("e8_soon");
        leave();
    }

    static void leave() {
        app.debug.settings();
        app.frame(.016f);
    }

    /** Every screen, to look for text that collides or runs off. Run it with -Dw= and -Dh= for other screen shapes. */
    static void audit() throws Exception {
        for (String n : new String[] {"TITLE", "SETTINGS", "HOWTO", "SKIRMISH", "LOCAL", "JOIN", "LOBBY", "CAMPAIGN"}) {
            app.debug.open(n);
            run(3);
            shot("a_" + n.toLowerCase());
        }
        app.debug.mission(12);
        run(2);
        shot("b_briefing");
        app.debug.daily(20815);
        run(2);
        shot("b_daily");
        app.debug.ship(3);
        app.debug.hangar(3.6f);
        run(2);
        shot("b_hangar");
        float k = W / vw(), x = vw() / 2;
        app.debug.ship(1);
        start(6, 1, 0, 58);
        run(60 * 4);
        shot("c_mission");
        app.back();
        run(2);
        shot("c_pause");
        app.back();
        run(2);
        World w = app.debug.world();
        w.state = World.TEAM0_WON;
        run(300);
        app.debug.award();
        run(2);
        shot("d_result");
        leave();
        app.debug.skirmish(World.MODE_SURVIVAL, 0, 2);
        run(150);
        w = app.debug.world();
        for (int g = 0; g < 300 && !w.survival.perkOpen(app.debug.me()); g++) {
            for (Ship s : w.ships) {
                if (s.team == 1 && s.alive) {
                    w.damage.hurt(s, 1e6f, 0, false);
                }
            }
            app.debug.me().hull = 90;
            run(1);
        }
        Ship me = app.debug.me();
        me.pos.set(new V3(0, 0, -(w.collisions.zone()[2] - 200)));
        me.yaw = 0;
        me.pitch = 0;
        run(30);
        shot("e_upgrades_edge");
        w.damage.hurt(me, 1e6f, -1, false);
        app.prefs.killCam = false;
        run(30);
        shot("e_upgrades_dead");
        app.prefs.killCam = true;
        leave();
        app.debug.skirmish(World.MODE_KOTH, 1, 5);
        run(30);
        w = app.debug.world();
        me = app.debug.me();
        for (Ship s : w.ships) {
            if (s != me) {
                s.alive = false;
                s.active = false;
            }
        }
        w.hill.pos.set(new V3(0, 0, -(w.collisions.zone()[2] - 260)));
        me.pos.set(w.hill.pos.plus(new V3(0, 0, 40)));
        me.yaw = 0;
        me.pitch = 0;
        w.emit(Event.HILL, 0, 0, 0, 0, 0, 0, 0, 0);
        run(25);
        shot("f_notices");
        w.state = World.DRAW;
        run(200);
        shot("f_draw");
        leave();
        app.prefs.control = Prefs.CTRL_TOUCH;
        app.debug.ship(3);
        start(8, 3, 2, 58);
        run(60 * 2);
        shot("g_stick_free");
        app.touchEvent(0, 7, 120 * 2, 230 * 2);
        app.frame(1 / 60f);
        app.touchEvent(1, 7, 150 * 2, 215 * 2);
        run(20);
        shot("g_stick");
        app.touchEvent(2, 7, 0, 0);
        run(1);
        app.prefs.control = Prefs.CTRL_TILT;
        leave();
    }

    static void run(int n) {
        for (int i = 0; i < n; i++) {
            app.frame(1 / 60f);
        }
    }

    /** Puts the player at a place on the dreadnought, looking at another, and holds it there for a moment. */
    /** Holds the ship at a spot around the dreadnought, looking at another. Both are in its plan units. */
    static void at(Body h, float x, float y, float z, float tx, float ty, float tz, int frames) {
        Ship me = app.debug.me();
        for (int i = 0; i < frames; i++) {
            V3 p = h.pos.plus(h.rot.rot(x, y, z).times(Dreadnought.SCALE)),
                    d =
                            h.pos.plus(h.rot.rot(tx, ty, tz).times(Dreadnought.SCALE))
                                    .minus(p)
                                    .norm();
            me.pos.set(p);
            me.yaw = (float) Math.atan2(-d.x, -d.z);
            me.pitch = (float) Math.asin(d.y);
            me.rot.set(Quat.yawPitchBank(me.yaw, me.pitch, 0));
            me.hull = me.st.hull;
            me.shield = me.st.shield;
            me.alive = true;
            me.vel.set(me.rot.forward().times(60));
            me.speed = 60;
            app.frame(1 / 60f);
        }
    }

    /** Dreadnoughts, survival upgrades, the daily patrol, the new modes, the kill cam and the replay. */
    static void fresh() throws Exception {
        app.debug.daily(20813);
        run(2);
        shot("n01_daily");
        app.debug.daily(20816);
        run(2);
        shot("n02_daily_b");
        app.debug.mission(17);
        run(2);
        shot("n03_briefing");
        app.debug.settings();
        run(2);
        shot("n04_settings");
        app.debug.noHud = true;
        start(17, 1, 2, 58);
        World w = app.debug.world();
        Body h = w.dreadnought.hull();
        for (Ship s : w.ships) {
            if (s != app.debug.me()) {
                s.active = false;
                s.alive = false;
            }
        }
        at(h, 260, 110, -330, 0, 0, 0, 40);
        shot("n05_cap_bow");
        at(h, -210, 130, 330, 0, 0, 60, 40);
        shot("n06_cap_stern");
        at(h, 0, 12, -120, 0, 12, 148, 30);
        shot("n07_cap_trench");
        at(h, 62, 6, -128, 40, 0, -20, 30);
        shot("n07b_cap_flank");
        at(h, 30, -56, -100, 0, -38, -20, 30);
        shot("n07c_cap_belly");
        at(h, 0, 48, -60, 26, 24, 40, 30);
        shot("n07d_cap_top");
        at(h, 0, 22, 70, 0, 17, 148, 30);
        shot("n08_reactor_guarded");
        app.debug.noHud = false;
        at(h, 170, 40, 380, 0, -10, 190, 30);
        shot("n09_cap_hud");
        for (Body b : w.bodies) {
            if (b.kind == Body.ENGINE) {
                b.alive = false;
            }
        }
        at(h, 0, 26, 30, 0, 17, 148, 40);
        shot("n10_reactor_open");
        Body core = null;
        for (Body b : w.bodies) {
            if (b.kind == Body.REACTOR) {
                core = b;
            }
        }
        core.alive = false;
        h.dyingT = 1.2f;
        at(h, 420, 120, 60, 0, 0, 0, 60);
        shot("n11_dying");
        at(h, 420, 120, 60, 0, 0, 0, 40);
        shot("n12_break_killcam");
        run(100);
        shot("n13_break_killcam2");
        leave();
        start(18, 2, 2, 58);
        w = app.debug.world();
        h = w.dreadnought.hull();
        app.debug.noHud = true;
        at(h, 300, 40, -300, 0, 0, 0, 40);
        shot("n14_titan_cap");
        app.debug.noHud = false;
        leave();
        // Survival
        app.debug.ship(1);
        app.debug.skirmish(World.MODE_SURVIVAL, 0, 2);
        app.debug.skipIntro();
        run(150);
        w = app.debug.world();
        for (int g = 0; g < 200 && !w.survival.perkOpen(app.debug.me()); g++) {
            for (Ship s : w.ships) {
                if (s.team == 1 && s.alive) {
                    w.damage.hurt(s, 1e6f, 0, false);
                }
            }
            app.debug.me().hull = 90;
            run(1);
        }
        run(100);
        shot("n15_upgrades");
        tap(vw() / 2, 130);
        run(4);
        shot("n16_upgrade_picked");
        for (int g = 0; g < 400 && app.debug.screen().equals("PLAY"); g++) {
            app.debug.me().deaths = 20;
            run(1);
        }
        run(60);
        shot("n17_survival_result");
        leave();
        // King of the hill and duel
        app.debug.skirmish(World.MODE_KOTH, 1, 5);
        app.debug.skipIntro();
        run(60 * 4);
        shot("n18_koth");
        w = app.debug.world();
        Ship me = app.debug.me();
        for (Ship s : w.ships) {
            if (s != me) {
                s.alive = false;
                s.active = false;
            }
        }
        for (int i = 0; i < 30; i++) {
            me.alive = true;
            me.hull = me.st.hull;
            me.pos.set(w.hill.pos.plus(new V3(0, 20, 330)));
            me.yaw = 0;
            me.pitch = 0;
            app.frame(1 / 60f);
        }
        shot("n19_hill");
        for (int i = 0; i < 90; i++) {
            me.alive = true;
            me.pos.set(w.hill.pos.plus(new V3(0, 0, 60)));
            app.frame(1 / 60f);
        }
        shot("n20_hill_inside");
        leave();
        app.debug.skirmish(World.MODE_DUEL, 0, 1);
        app.debug.skipIntro();
        run(120);
        shot("n21_duel");
        leave();
        // Kill cam and replay
        start(3, 1, 2, 58);
        w = app.debug.world();
        me = app.debug.me();
        fly(60 * 6);
        Ship foe = null;
        for (Ship s : w.ships) {
            if (s.team == 1 && s.alive) {
                foe = s;
            }
        }
        foe.ace = true;
        foe.pos.set(me.pos.plus(me.rot.forward().times(90)));
        w.damage.hurt(foe, 1e6f, me.id, false);
        run(14);
        shot("n22_killcam");
        run(120);
        fly(60 * 3);
        foe = null;
        for (Ship s : w.ships) {
            if (s.team == 1 && s.alive) {
                foe = s;
            }
        }
        if (foe != null) {
            me.hull = 1;
            me.alive = true;
            w.damage.hurt(me, 1e6f, foe.id, false);
            run(6);
            shot("n23_dead");
            run(90);
            shot("n24_replay");
            run(80);
            shot("n25_replay_end");
        }
        leave();
        // Daily, flown to its end
        app.debug.daily(20813);
        run(2);
        tap(vw() - 80, vh() - 40);
        app.debug.skipIntro();
        run(2);
        fly(60 * 5);
        shot("n26_daily_flight");
        me = app.debug.me();
        app.debug.world().state = World.TEAM0_WON;
        run(300);
        shot("n27_daily_result");
        leave();
        app.debug.daily(20813);
        run(2);
        shot("n28_daily_played");
    }

    /** Close chase shots at several throttle settings, to judge the exhaust. */
    static void exhaust() throws Exception {
        int[] ships = {0, 1, 2, 3};
        for (int sh : ships) {
            start(3, sh, 2, 55);
            app.debug.noHud = true;
            float[] thr = {.05f, .5f, 1f, 2f};
            for (int k = 0; k < thr.length; k++) {
                app.debug.throttle = thr[k];
                for (int f = 0; f < 70; f++) {
                    app.frame(1 / 60f);
                }
                shot("e" + sh + "_" + k);
            }
            app.debug.throttle = -1;
            app.debug.noHud = false;
            leave();
        }
    }

    /**
     * The website's pictures of menus: the map, the hangar, a lobby with guests, and the leaderboard after a dogfight.
     */
    static void menus() throws Exception {
        app.debug.progress(4);
        app.debug.open("CAMPAIGN");
        run(3);
        shot("map");
        app.debug.ship(3);
        app.debug.hangar(3.6f);
        run(2);
        shot("hangar");
        app.debug.ship(1);
        app.debug.open("LOBBY");
        Host h = app.debug.host();
        h.setup.setBots(4);
        InetAddress here = InetAddress.getByName("127.0.0.1");
        Input none = new Input();
        Client[] g = {
            new Client(here, h.port(), "ALICE", new Loadout(2, 0, 0)),
            new Client(here, h.port(), "BOB", new Loadout(0, 0, 0))
        };
        for (int i = 0; i < 300 && h.humans() < 3; i++) {
            app.frame(1 / 60f);
            for (Client c : g) {
                c.update(1 / 60f, none);
            }
            Thread.sleep(5);
        }
        for (MatchSetup.Seat s : h.setup.seats) {
            if (s.bot) {
                s.skill = s.id % 3;
                if (s.skill == 2) {
                    tapSeat(h.setup, s);
                }
            }
        }
        run(2);
        shot("lobby");
        leave();
        for (Client c : g) {
            c.close();
        }
        app.debug.skirmish(World.MODE_TDM, Env.RINGS, 7);
        for (int i = 0; i < 900 && app.debug.screen().equals("PLAY"); i++) {
            // Short bursts
            app.touchEvent(0, 9, (vw() - 74) * W / vw(), 290 * W / vw());
            fly(50);
            app.touchEvent(2, 9, 0, 0);
            fly(20);
            if (app.debug.me() != null && app.debug.me().lockT >= 1) {
                tap(63, 300);
            }
        }
        run(60 * 4);
        shot("leaderboard");
    }

    /** Picks a name in the lobby, unless one is picked already. */
    static void tapSeat(MatchSetup m, MatchSetup.Seat s) {
        int row = 0;
        for (MatchSetup.Seat o : m.seats) {
            if (o == s) {
                break;
            }
            if (o.team == s.team) {
                row++;
            }
        }
        if (!picked) {
            tap(s.team == 0 ? 60 : vw() * .38f, 70 + row * 32 + 14);
        }
        picked = true;
    }

    static boolean picked;

    /** The pictures on the website: several moments from a few missions, to pick from. */
    static String[] a = {};

    static void site() throws Exception {
        int[][] runs = a.length > 2
                ? new int[][] {{3, 0, 2}, {8, 2, 2}, {7, 3, 2}, {6, 1, 2}}
                : new int[][] {
                    {6, 1, 2},
                    {3, 0, 2},
                    {8, 2, 2},
                    {7, 3, 2},
                    {13, 1, 2},
                    {15, 2, 2},
                    {4, 1, 0},
                    {5, 0, 1},
                    {12, 1, 0},
                    {14, 3, 1}
                };
        for (int[] r : runs) {
            start(r[0], r[1], r[2], 55);
            for (int k = 0; k < 5; k++) {
                fly(60 * (k == 0 ? 3 : 4));
                if (app.debug.world() == null || !app.debug.screen().equals("PLAY")) {
                    break;
                }
                app.debug.noHud = r[2] == 2;
                shot("m" + r[0] + "_" + k);
                app.debug.noHud = false;
            }
            leave();
        }
    }

    /** Steers the player's ship at the nearest enemy the same way a bot would. */
    static void autoFly(World w) {
        Ship me = app.debug.me();
        if (me == null || !me.alive) {
            return;
        }
        Ship best = null;
        float d = 1e9f;
        for (Ship s : w.ships) {
            if (s.alive && s.team != me.team) {
                float q = s.pos.dist(me.pos);
                if (q < d) {
                    d = q;
                    best = s;
                }
            }
        }
        if (best == null) {
            return;
        }
        float[] st = Bot.steer(me, best.pos);
        plat.tiltV = new float[] {st[0] * .4f, st[1] * .4f};
    }
}
