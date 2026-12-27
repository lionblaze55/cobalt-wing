import android.opengl.GLES30;
import java.io.*;
import java.net.InetAddress;
import java.util.*;
import io.github.lionblaze55.cobaltwing.core.*;
import io.github.lionblaze55.cobaltwing.game.*;
import io.github.lionblaze55.cobaltwing.render.*;

/** Plays the real App class on a desktop JVM: taps through screens and records GL frames for tools/replay.html. */
public class ShotRec {
    static class Fake implements Platform {
        public String save; public float[] tiltV = {0, 0}; public boolean sensor = true;
        public String loadSave() { return save; } public void writeSave(String t) { save = t; }
        public void promptText(String a, String c, java.util.function.Consumer<String> d) {} public void vibrate(int ms) {}
        public float[] tilt() { return sensor ? tiltV : null; } public void recenterTilt() {} public boolean consumeShake() { return false; } public void setMaxRefresh(boolean h) {}
        public final Update up = new Update(); public Update update() { return up; } public void checkForUpdate() {} public void installUpdate() {}
        public String version() { return "0.10.0"; } public void openUrl(String u) {}
        public void p2pStartHost() {} public void p2pStartScan() {} public void p2pConnect(String a) {} public void p2pStop() {} public void requestP2pPermission() {}
        public List<Peer> p2pPeers() { return Arrays.asList(new Peer("GALAXY S24", "aa:bb", true), new Peer("PIXEL 8", "cc:dd", false)); }
        public InetAddress p2pOwnerAddress() { return null; } public String p2pStatus() { return "WI-FI DIRECT READY"; }
    }
    static App app; static Fake plat; static int W = 1560, H = 720; static File dir;
    static void tap(float vx, float vy) {
        float k = H / 360f;
        app.touchEvent(0, 5, vx * k, vy * k); app.frame(1 / 60f); app.touchEvent(2, 5, vx * k, vy * k); app.frame(1 / 60f); app.frame(1 / 60f);
    }
    static void shot(String name) throws Exception {
        PrintWriter w = new PrintWriter(new BufferedWriter(new FileWriter(new File(dir, name + ".frame"))));
        GLES30.resourcesOnly = false; GLES30.out = w; app.frame(1 / 60f); GLES30.out = setup; GLES30.resourcesOnly = true; w.close();
        System.out.println("shot " + name + " screen=" + app.debugScreen());
    }
    static PrintWriter setup;
    static float vw() { return 360f * W / H; }

    static void fly(int frames) { for (int i = 0; i < frames; i++) { World w = app.debugWorld(); if (w == null) break; autoFly(w); app.frame(1 / 60f); } }

    public static void main(String[] a) throws Exception {
        dir = new File(a[0]); dir.mkdirs();
        setup = new PrintWriter(new BufferedWriter(new FileWriter(new File(dir, "setup.frame"))));
        GLES30.out = setup; GLES30.resourcesOnly = true;
        plat = new Fake();
        app = new App(plat);
        app.surfaceCreated(); app.surfaceChanged(W, H);
        for (int i = 0; i < 30; i++) app.frame(1 / 60f);
        float bx = vw() - 214 + 98, k = H / 360f;
        shot("01_title");
        ShotRec.a = a;
        if (a.length > 1 && a[1].equals("hud")) { // The flight display in each view, and the stick.
            for (int v = 0; v < 3; v++) { start(3, 1, v, 58); fly(60 * 6); shot("h" + v + "_view"); leave(); }
            start(8, 2, 1, 58); fly(60 * 9); shot("h3_cockpit_rings"); leave();
            start(7, 3, 1, 58); app.debugThrottle = 2; for (int f = 0; f < 80; f++) app.frame(1 / 60f); shot("h4_cockpit_boost"); app.debugThrottle = -1; leave();
            start(8, 1, 2, 58); fly(60 * 3);
            app.touchEvent(0, 9, (vw() - 158) * k, (360 - 134) * k); for (int f = 0; f < 14; f++) app.frame(1 / 60f); app.debugKill(); app.frame(1 / 60f); shot("h6_roll_and_kill"); app.touchEvent(2, 9, 0, 0); leave();
            app.control = App.CTRL_TOUCH; start(6, 1, 0, 58); fly(60 * 5);
            app.touchEvent(0, 7, 20 * 2, 330 * 2); app.frame(1 / 60f); app.touchEvent(1, 7, 120 * 2, 300 * 2); for (int f = 0; f < 20; f++) app.frame(1 / 60f); shot("h5_stick"); app.touchEvent(2, 7, 0, 0); app.frame(1 / 60f); leave();
            setup.close(); System.exit(0);
        }
        if (a.length > 1 && a[1].equals("extras")) { // Paint, medals, music test, and the flight display over Titan.
            app.debugMedals(2);
            for (int p = 1; p < 7; p++) { app.debugPaint(p); app.debugShip(p % 4); app.debugHangar(3.6f); for (int i = 0; i < 3; i++) app.frame(.016f); shot("e" + p + "_paint"); }
            tap(vw() * .53f + 60, 48 + 5 * 36 + 16); shot("e6b_paint_info");
            app.debugMission(5); app.frame(.016f); shot("e7_briefing");
            app.debugSettings(); app.frame(.016f); for (int i = 0; i < 4; i++) tap(vw() - 60, 50 + 5 * 41 + 20); shot("e8_music_test");
            app.debugPaint(6); app.debugPaint(0); start(12, 1, 2, 58); fly(60 * 3); app.debugKill(); shot("e9_titan_chase"); leave();
            start(12, 1, 0, 58); fly(60 * 3); for (int i = 0; i < 9; i++) { fly(18); shot("e9b" + i); } leave();
            start(1, 1, 1, 58); fly(60 * 2); World w = app.debugWorld(); World.Ship me = app.debugMe(); plat.tiltV = new float[]{0, 0};
            me.pos.set(new V3(0, 0, -(w.zone()[2] - 260))); me.yaw = .5f; me.pitch = 0; for (int f = 0; f < 70; f++) app.frame(1 / 60f); shot("eA_edge_taught");
            leave(); setup.close(); System.exit(0);
        }
        if (a.length > 1 && a[1].equals("zone")) { // The edge of the combat zone: ceiling, a wall beside you, a corner, and past it.
            start(0, 1, 2, 58);
            World w = app.debugWorld(); World.Ship me = app.debugMe(); float[] lim = w.zone();
            plat.tiltV = new float[]{0, 0};
            me.pos.set(new V3(0, lim[1] - 430, 0)); me.yaw = 0; me.pitch = 1.1f; for (int f = 0; f < 40; f++) app.frame(1 / 60f); shot("z0_ceiling_far");
            for (int f = 0; f < 75; f++) app.frame(1 / 60f); shot("z1_ceiling_near");
            for (int f = 0; f < 70; f++) app.frame(1 / 60f); shot("z2_ceiling_through");
            me.boundaryT = 0; me.pos.set(new V3(lim[0] - 140, 0, 0)); me.yaw = 0; me.pitch = 0; for (int f = 0; f < 40; f++) app.frame(1 / 60f); shot("z3_wall_beside");
            me.boundaryT = 0; me.pos.set(new V3(lim[0] - 200, 0, -(lim[2] - 520))); me.yaw = 0; me.pitch = 0; for (int f = 0; f < 40; f++) app.frame(1 / 60f); shot("z4_corner");
            app.view = 1; me.boundaryT = 0; me.pos.set(new V3(0, 100, -(lim[2] - 330))); me.yaw = 0; me.pitch = 0; for (int f = 0; f < 50; f++) app.frame(1 / 60f); shot("z5_cockpit_wall");
            leave(); setup.close(); System.exit(0);
        }
        if (a.length > 1 && a[1].equals("exhaust")) { exhaust(); setup.close(); System.exit(0); }
        if (a.length > 1 && a[1].equals("site")) { site(); setup.close(); System.exit(0); }
        if (a.length > 1 && a[1].equals("update")) {
            app.debugSettings(); shot("u1_settings");
            start(3, 1, 2, 55); app.back(); app.frame(.016f); shot("u0_pause"); app.back(); app.frame(.016f); leave();
            app.debugSettings(); app.frame(.016f);
            plat.up.version = "0.11.0"; plat.up.notes = Update.cleanNotes("- **New arena.** Fly through the wreck of a colony ship, with\n  tight corridors and a reactor core.\n- **Steadier multiplayer.** Ships no longer jump when the signal drops.\n- Missiles are easier to see against the nebula.");
            plat.up.state = Update.State.AVAILABLE; app.back(); app.frame(.016f); plat.up.state = Update.State.AVAILABLE; shot("u2_popup");
            plat.up.state = Update.State.DOWNLOADING; plat.up.progress = .42f; shot("u3_download");
            setup.close(); System.exit(0);
        }
        if (a.length > 1) { // Ship beauty shots only.
            int[] shapes = {0, 3, 5, 2, 8, 9, 10};
            float[] turns = {6.9f, 11.2f, 8.6f, 13.4f};
            for (int i = 0; i < shapes.length; i++) for (int v = 0; v < turns.length; v++) {
                app.debugShape = shapes[i]; app.debugTeam = i >= 4 ? 1 : 0;
                app.debugHangar(turns[v]); app.frame(0);
                shot("s" + i + "_" + v);
            }
            setup.close(); System.exit(0);
        }
        tap(bx, 22 + 20); shot("02_map");
        app.touchEvent(0, 9, 500 * k, 200 * k); app.frame(.016f);
        for (int i = 1; i <= 10; i++) { app.touchEvent(1, 9, (500 - i * 45) * k, (200 - i * 6) * k); app.frame(.016f); }
        app.touchEvent(2, 9, 50 * k, 140 * k); app.frame(.016f); app.frame(.016f);
        shot("03_map_dragged");
        app.debugMission(6); app.frame(.016f); shot("04_briefing");
        tap(vw() * .56f + 60, 70); for (int i = 0; i < 4; i++) app.frame(.016f); shot("05_hangar");
        app.back(); app.frame(.016f); app.frame(.016f);
        tap(vw() - 80, 360 - 40);
        for (int i = 0; i < 80; i++) app.frame(1 / 60f);
        shot("06_intro");
        app.debugSkipIntro(); app.frame(1 / 60f);
        fly(100); shot("07_hud_radio");
        fly(60 * 14); shot("08_hud_fight");
        for (int tries = 0; tries < 900; tries++) { fly(1); if (app.debugMe() != null && app.debugMe().lockT > .3f && app.debugMe().lockT < .9f && tries % 8 < 4) break; }
        shot("09_hud_locking");
        for (int tries = 0; tries < 600; tries++) { fly(1); if (app.debugMe() != null && app.debugMe().lockT >= 1) break; }
        app.debugAward(); app.frame(1 / 60f);
        shot("10_hud_locked_award");
        plat.sensor = false; fly(30); shot("11_hud_touch_stick");
        setup.close();
        System.out.println("done");
        System.exit(0);
    }

    /** Starts mission m with one of the four ships and skips the opening. */
    static void start(int m, int ship, int view, float fov) {
        app.debugShip(ship); app.debugMission(m); app.view = view; app.fov = fov; app.frame(.016f);
        tap(vw() - 80, 360 - 40);
        app.debugSkipIntro(); app.frame(1 / 60f);
    }
    static void leave() { app.debugSettings(); app.frame(.016f); }

    /** Close chase shots at several throttle settings, to judge the exhaust. */
    static void exhaust() throws Exception {
        int[] ships = {0, 1, 2, 3};
        for (int sh : ships) {
            start(3, sh, 2, 55);
            app.debugNoHud = true;
            float[] thr = {.05f, .5f, 1f, 2f};
            for (int k = 0; k < thr.length; k++) {
                app.debugThrottle = thr[k];
                for (int f = 0; f < 70; f++) app.frame(1 / 60f);
                shot("e" + sh + "_" + k);
            }
            app.debugThrottle = -1; app.debugNoHud = false;
            leave();
        }
    }

    /** The pictures on the website: several moments from a few missions, to pick from. */
    static String[] a = {};
    static void site() throws Exception {
        int[][] runs = a.length > 2 ? new int[][]{{3, 0, 2}, {8, 2, 2}, {7, 3, 2}, {6, 1, 2}} : new int[][]{{6, 1, 2}, {3, 0, 2}, {8, 2, 2}, {7, 3, 2}, {13, 1, 2}, {15, 2, 2}, {4, 1, 0}, {5, 0, 1}, {12, 1, 0}, {14, 3, 1}};
        for (int[] r : runs) {
            start(r[0], r[1], r[2], 55);
            for (int k = 0; k < 5; k++) {
                fly(60 * (k == 0 ? 3 : 4));
                if (app.debugWorld() == null || !app.debugScreen().equals("PLAY")) break;
                app.debugNoHud = r[2] == 2; shot("m" + r[0] + "_" + k); app.debugNoHud = false;
            }
            leave();
        }
    }

    /** Steers the player's ship at the nearest enemy the same way a bot would. */
    static void autoFly(World w) {
        World.Ship me = app.debugMe();
        if (me == null || !me.alive) return;
        World.Ship best = null; float d = 1e9f;
        for (World.Ship s : w.ships) if (s.alive && s.team != me.team) { float q = s.pos.dist(me.pos); if (q < d) { d = q; best = s; } }
        if (best == null) return;
        float[] st = Bot.steer(me, best.pos);
        plat.tiltV = new float[]{st[0] * .4f, st[1] * .4f};
    }
}
