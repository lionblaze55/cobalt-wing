import android.opengl.GLES30;
import io.github.lionblaze55.cobaltwing.content.*;
import io.github.lionblaze55.cobaltwing.core.*;
import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.MatchSetup;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.Weapons;
import io.github.lionblaze55.cobaltwing.game.App;
import io.github.lionblaze55.cobaltwing.game.Prefs;
import io.github.lionblaze55.cobaltwing.game.Tilt;
import io.github.lionblaze55.cobaltwing.net.Client;
import io.github.lionblaze55.cobaltwing.net.Host;
import java.io.PrintWriter;
import java.io.StringWriter;

/** Drives the real App with fake fingers, and the tilt maths with fake phones: does every control do what it should? */
public class ControlTest {
    static int fails = 0;

    static void check(boolean ok, String m) {
        System.out.println((ok ? "ok   " : "FAIL ") + m);
        if (!ok) {
            fails++;
        }
    }

    static App app;
    static ShotRec.Fake plat;
    static float W, k = 2;

    static void ev(int kind, int id, float x, float y) {
        app.touchEvent(kind, id, x * k, y * k);
    }

    static void frames(int n) {
        for (int i = 0; i < n; i++) {
            app.frame(1 / 60f);
        }
    }

    static Input in() {
        return app.debug.me().in;
    }

    static boolean on(int bit) {
        return (in().buttons & bit) != 0;
    }

    static void calm() {
        ev(3, 0, 0, 0);
        frames(20);
        Ship me = app.debug.me();
        me.alive = true;
        me.hull = me.st.hull;
        me.fuel = 1;
        me.pos.set(0, 0, 0);
        me.vel.set(0, 0, 0);
    }

    static void begin(int control) {
        begin(control, 0);
    }

    static void begin(int control, int mission) {
        app.prefs.control = control;
        app.debug.settings();
        frames(1);
        app.debug.ship(1);
        app.debug.mission(mission);
        frames(1);
        ev(0, 5, W - 80, 320);
        frames(1);
        ev(2, 5, W - 80, 320);
        frames(2);
        app.debug.skipIntro();
        frames(2);
    }

    public static void main(String[] a) throws Exception {
        GLES30.out = new PrintWriter(new StringWriter());
        GLES30.resourcesOnly = true;
        plat = new ShotRec.Fake();
        app = new App(plat);
        app.prefs.killCam = false;
        app.surfaceCreated();
        app.surfaceChanged(1560, 720);
        W = 780;
        frames(5);
        begin(Prefs.CTRL_TOUCH);
        check(app.debug.screen().equals("PLAY"), "In flight");

        // ---- Interceptor or fighter
        boolean was = app.debug.me().fighter;
        ev(0, 1, 80, 47);
        frames(2);
        ev(2, 1, 80, 47);
        frames(2);
        check(
                app.debug.me().fighter != was
                        && plat.save.contains("\nfighter=1\n")
                        && in().roll == 0
                        && in().pitch == 0,
                "The button changes how the ship flies, and doesn't steer");
        ev(0, 1, 80, 47);
        frames(2);
        ev(2, 1, 80, 47);
        frames(2);
        check(
                app.debug.me().fighter == was && plat.save.contains("\nfighter=0\n"),
                "And changes it back, and it is remembered both times");

        ev(0, 1, 80, 47);
        frames(2);
        ev(2, 1, 80, 47);
        frames(2);
        begin(Prefs.CTRL_TOUCH);
        frames(2);
        check(app.debug.me().fighter != was, "The next flight starts the way you last flew");
        ev(0, 1, 80, 47);
        frames(2);
        ev(2, 1, 80, 47);
        frames(2);
        begin(Prefs.CTRL_TOUCH);

        // ---- Stick
        ev(0, 1, 24, 200);
        frames(1);
        check(in().roll == 0 && in().pitch == 0, "Touching down beside the screen edge doesn't jerk the ship");
        ev(1, 1, 2, 200);
        frames(1);
        check(in().roll < -.95f, "Full left is in reach there (" + in().roll + ")");
        calm();
        ev(0, 1, 150, 200);
        frames(1);
        ev(1, 1, 210, 200);
        frames(1);
        check(in().roll > .99f && in().pitch == 0, "Full right at the rim (" + in().roll + ")");
        ev(1, 1, 330, 200);
        frames(1);
        check(in().roll > .99f, "Still full right far past the rim");
        ev(1, 1, 176, 200);
        frames(1);
        check(
                in().roll > .2f && in().roll < .6f,
                "The stick stays where it came up: half way back in is half a turn (" + in().roll + ")");
        ev(1, 1, 150, 200);
        frames(1);
        check(in().roll == 0 && in().pitch == 0, "And center is where the thumb first landed");
        boolean fixed = true;
        for (int i = 0; i < 720; i++) {
            double turn = Math.toRadians(i);
            ev(1, 1, 150 + 140 * (float) Math.cos(turn), 200 + 140 * (float) Math.sin(turn));
            frames(1);
            fixed &= Math.abs(in().roll) > .999f || Math.abs(in().pitch) > .999f;
        }
        ev(1, 1, 150, 200);
        frames(1);
        check(
                fixed && in().roll == 0 && in().pitch == 0,
                "Two laps far outside the rim are full turns and move nothing");
        calm();
        ev(0, 1, 150, 200);
        frames(1);
        ev(1, 1, 200, 205);
        frames(1);
        check(
                in().roll > .85f && in().pitch == 0,
                "A nearly straight push is straight (" + in().roll + ", " + in().pitch + ")");
        ev(1, 1, 210, 260);
        frames(1);
        check(in().roll > .95f && in().pitch > .95f, "A diagonal reaches full on both axes");
        boolean steady = true;
        for (int i = 0; i < 120; i++) {
            frames(1);
            steady &= in().roll > .95f && in().pitch > .95f;
        }
        check(steady, "Held full, it stays full for two seconds");
        float prev = -1;
        boolean smooth = true;
        calm();
        ev(0, 1, 150, 200);
        frames(1);
        for (int i = 0; i <= 52; i++) {
            ev(1, 1, 150 + i, 200);
            frames(1);
            smooth &= in().roll >= prev - 1e-4 && in().roll - prev < (prev < 0 ? 2 : .06f);
            prev = in().roll;
        }
        check(smooth && prev > .99f, "The stick rises evenly from center to rim");
        for (float s : new float[] {.5f, 1, 1.75f}) {
            app.prefs.sensitivity = s;
            calm();
            ev(0, 1, 170, 200);
            frames(1);
            ev(1, 1, 290, 200);
            frames(1);
            check(in().roll > .99f, "Full turn at sensitivity " + s);
        }
        app.prefs.sensitivity = 1;
        // The size of the stick: the edge of the ring is a full turn, and half way there is the same turn at any size.
        float[] middle = new float[3];
        for (int i = 0; i < 3; i++) {
            app.prefs.stickSize = new float[] {.5f, 1, 2}[i];
            float r = 52 * app.prefs.stickSize;
            calm();
            ev(0, 1, 170, 200);
            frames(1);
            ev(1, 1, 170 + r / 2, 200);
            frames(1);
            middle[i] = in().roll;
            ev(1, 1, 170 + r, 200);
            frames(1);
            check(in().roll > .99f && middle[i] < .6f, "The ring's edge is a full turn at size " + app.prefs.stickSize);
        }
        check(
                Math.abs(middle[0] - middle[1]) < .01f && Math.abs(middle[2] - middle[1]) < .01f,
                "And half way there is the same turn at every size");
        app.prefs.stickSize = 1;
        calm();
        ev(0, 1, 150, 200);
        frames(1);
        ev(1, 1, 200, 200);
        frames(1);
        app.back();
        frames(2);
        app.back();
        frames(1);
        check(in().roll > .8f, "A thumb held through the pause menu still steers after it");
        calm();

        // ---- Fingers that swap, rest or start in odd places
        ev(0, 7, W - 30, 160);
        frames(2);
        ev(2, 7, W - 30, 160);
        ev(0, 7, 150, 200);
        frames(1);
        ev(1, 7, 210, 200);
        frames(2);
        check(in().roll > .99f, "A thumb that comes down as another lifts off the speed gauge steers");
        calm();
        ev(0, 1, 150, 200);
        frames(1);
        ev(1, 1, 210, 200);
        frames(1);
        ev(2, 1, 210, 200);
        ev(0, 1, W - 74, 290);
        frames(1);
        check(
                on(Input.FIRE) && in().roll == 0,
                "A thumb that hits GUN as the other lifts off the stick fires and doesn't steer");
        calm();
        ev(0, 5, 40, 330);
        frames(60);
        ev(0, 1, 170, 200);
        frames(2);
        ev(1, 1, 200, 200);
        frames(1);
        ev(1, 1, 235, 200);
        frames(2);
        check(in().roll > .4f, "A palm resting on the screen doesn't keep the thumb from steering (" + in().roll + ")");
        ev(1, 1, 270, 200);
        frames(90);
        check(in().roll > .95f, "And the palm doesn't take it back while the thumb holds a turn");
        ev(1, 5, 46, 334);
        frames(2);
        check(in().roll > .95f && in().pitch == 0, "Not even if it shifts a little");
        calm();
        ev(0, 5, 6, 330);
        frames(40);
        check(in().roll == 0 && in().pitch == 0, "A palm at the very edge doesn't steer");
        ev(0, 1, 170, 200);
        frames(1);
        ev(1, 1, 178, 200);
        frames(1);
        ev(1, 1, 226, 200);
        frames(1);
        check(in().roll > .99f, "And a thumb that lands after it steers right away");
        calm();
        ev(0, 1, 170, 60);
        frames(1);
        ev(1, 1, 170, 100);
        frames(1);
        ev(1, 1, 250, 100);
        frames(2);
        check(in().roll > .9f, "A drag that starts high on the screen steers");
        calm();
        ev(0, 1, 370, 250);
        frames(1);
        ev(1, 1, 300, 250);
        frames(1);
        check(in().roll < -.9f, "So does one that starts near the middle");
        calm();

        ev(0, 1, 150, 200);
        ev(0, 2, W - 74, 290);
        frames(2);
        ev(4, 4, 0, 0);
        ev(1, 2, W - 74, 290);
        frames(2);
        check(
                in().roll == 0 && on(Input.FIRE),
                "A finger whose lift got lost lets go of the stick, and the other one keeps firing");
        ev(0, 1, 170, 200);
        frames(1);
        ev(1, 1, 240, 200);
        frames(1);
        check(in().roll > .99f, "And the next thumb steers at once");
        calm();

        // ---- Buttons
        float gx = W - 74, gy = 290;
        ev(0, 2, gx, gy);
        frames(1);
        check(on(Input.FIRE), "Gun fires");
        ev(1, 2, gx - 60, gy + 20);
        frames(1);
        check(on(Input.FIRE), "It keeps firing when the thumb drifts off the edge of the button");
        ev(1, 2, gx - 200, gy - 150);
        frames(1);
        check(!on(Input.FIRE), "It stops when the thumb is well away");
        ev(1, 2, W - 158, 360 - 134);
        frames(1);
        check(on(Input.ROLL), "A sliding thumb can press the next button");
        calm();
        ev(0, 3, W - 30, 160);
        frames(1);
        ev(1, 3, W - 40, 300);
        frames(1);
        check(!on(Input.FIRE), "Pulling the throttle all the way down doesn't fire the gun");
        check(in().throttle < .01f, "And it does cut the throttle");
        ev(1, 3, W - 30, 100);
        frames(1);
        check(in().throttle > .99f && !on(Input.BOOST), "Full throttle doesn't start the boost");
        calm();
        ev(0, 1, 340, 300);
        frames(1);
        ev(1, 1, W - 74, 290);
        frames(1);
        check(!on(Input.FIRE), "The steering thumb can't set off a button");
        calm();
        ev(0, 4, W - 158, 360 - 134);
        ev(2, 4, W - 158, 360 - 134);
        frames(1);
        check(on(Input.ROLL), "A tap shorter than a frame still counts");
        calm();
        ev(0, 1, 150, 200);
        ev(0, 2, gx, gy);
        frames(1);
        ev(1, 1, 210, 200);
        frames(1);
        boolean both = on(Input.FIRE) && in().roll > .9f;
        ev(3, 0, 0, 0);
        frames(12);
        check(both && in().buttons == 0 && in().roll == 0, "When Android cancels the touches, nothing stays stuck on");

        // ---- Overheating: lift and tap GUN on the green
        for (int k = 0; k < 4; k++) {
            app.debug.me().ventT = 0;
            app.debug.me().heat = 0;
            ev(0, 2, gx, gy);
            frames(2);
            app.debug.me().heat = 1;
            frames(12);
            Ship me = app.debug.me();
            boolean cooked = me.ventT > 0;
            // A trigger that stays down is not a tap.
            frames(60);
            boolean held = me.ventT > 0;
            if (k == 0) {
                check(cooked && held, "Holding the trigger through a cook-off resets nothing");
            }
            ev(2, 2, gx, gy);
            frames(1);
            // Too early: that was the one try.
            if (k == 1) {
                ev(0, 2, gx, gy);
                frames(1);
                ev(2, 2, gx, gy);
            }
            // Too late
            if (k == 2) {
                while (!Weapons.canReset(me)) {
                    frames(1);
                }
                frames(30);
            }
            while (k != 2 && !Weapons.canReset(me)) {
                frames(1);
            }
            frames(3);
            ev(0, 2, gx, gy);
            frames(4);
            boolean back = me.ventT <= 0;
            ev(2, 2, gx, gy);
            calm();
            if (k == 0 || k == 3) {
                check(back, "A tap in the green resets the guns");
            } else {
                check(!back, k == 1 ? "An early tap uses up the try" : "A late tap does nothing");
            }
        }
        {
            Ship me = app.debug.me();
            me.ventT = 0;
            ev(0, 2, gx, gy);
            frames(2);
            me.heat = 1;
            for (int i = 0; i < 20 && me.ventT <= 0; i++) {
                frames(1);
            }
            ev(2, 2, gx, gy);
            frames(3);
            ev(0, 2, gx, gy);
            frames(3);
            ev(2, 2, gx, gy);
            while (!Weapons.canReset(me)) {
                frames(1);
            }
            frames(3);
            ev(0, 2, gx, gy);
            frames(4);
            check(me.ventT <= 0, "A tap straight after the cook-off doesn't use up the try");
            ev(2, 2, gx, gy);
            me.heat = 0;
            calm();
        }

        // ---- Boost
        float bx = W - 98, by = 210;
        calm();
        ev(0, 2, bx, by);
        frames(40);
        boolean held = app.debug.me().boosting;
        ev(2, 2, bx, by);
        frames(3);
        check(held && !app.debug.me().boosting, "Boost runs while held and stops on release");
        calm();
        ev(0, 2, bx, by);
        frames(4);
        ev(2, 2, bx, by);
        frames(20);
        check(app.debug.me().boosting, "A quick tap keeps boost running");
        ev(0, 2, gx, gy);
        frames(2);
        check(on(Input.FIRE) && app.debug.me().boosting, "So one thumb can boost and fire");
        ev(2, 2, gx, gy);
        ev(0, 2, bx, by);
        frames(3);
        ev(2, 2, bx, by);
        frames(5);
        check(!app.debug.me().boosting, "A second tap stops it");
        calm();
        ev(0, 2, bx, by);
        frames(4);
        ev(2, 2, bx, by);
        frames(60 * 9);
        check(!app.debug.me().boosting, "It stops by itself when the tank is empty");
        calm();

        // ---- Tilt mode
        begin(Prefs.CTRL_TILT);
        app.debug.me().fuel = 1;
        ev(0, 1, 54, 214);
        ev(0, 2, gx, gy);
        frames(3);
        check(on(Input.FIRE) && on(Input.BOOST), "With tilt, left thumb boosts while the right one fires");
        calm();
        plat.tiltV = new float[] {0, (float) Math.toRadians(17.8)};
        frames(1);
        check(in().roll > .99f, "18 degrees of tilt is a full turn, as in StarPagga");
        plat.tiltV = new float[] {0, (float) Math.toRadians(9)};
        frames(1);
        float half = in().roll;
        check(half > .28f && half < .42f, "9 degrees is about a third (" + half + ")");
        plat.tiltV = new float[] {0, 0};
        // ---- The mission map, as it opens at every point in the campaign
        boolean backs = true;
        for (int done = 0; done <= 19; done++) {
            app.debug.progress(done);
            app.debug.settings();
            frames(1);
            app.back();
            frames(2);
            ev(0, 0, W - 116, 42);
            frames(2);
            ev(2, 0, W - 116, 42);
            frames(2);
            boolean onMap = app.debug.screen().equals("CAMPAIGN"), clear = app.debug.mapClear();
            ev(0, 0, 31, 24);
            frames(2);
            ev(2, 0, 31, 24);
            frames(2);
            backs &= onMap && clear && app.debug.screen().equals("TITLE");
        }
        check(backs, "The mission map never puts a mission under its title bar, and its back button works");
        flow();
        tiltMaths();
        railgun();
        power();
        tutorial();
        saveFile();
        loadouts();
        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }

    /** The end of a match: the table, play again, next mission. Buttons sit in a row. */
    static void end(int i, int of) {
        float w = Math.min(170, (W - 24 - 8 * (of - 1)) / of);
        tap(W / 2 - (w * of + 8 * (of - 1)) / 2 + i * (w + 8) + w / 2, 331);
    }

    static void endScreen() {
        app.debug.mission(3);
        frames(2);
        tap(W - 80, 320);
        app.debug.skipIntro();
        frames(2);
        World w = app.debug.world();
        boolean foe = false;
        for (int f = 0; f < 60 * 20 && !foe; f++) {
            frames(1);
            for (Ship o : w.ships) {
                foe |= o.team == 1 && o.active && o.alive;
            }
        }
        for (Ship o : w.ships) {
            if (o.team == 1 && o.active) {
                w.damage.hurt(o, 9999, 0, false);
                break;
            }
        }
        frames(30);
        int kills = app.debug.me().kills, shots = app.debug.me().shots;
        float dealt = app.debug.me().dealt;
        w.state = World.TEAM0_WON;
        frames(300);
        check(
                app.debug.screen().equals("RESULT") && kills == 1 && dealt > 0,
                "The table counts kills and damage (" + kills + ", " + dealt + ")");
        for (Ship o : w.ships) {
            if (o.team == 1 && o.active && o.alive) {
                w.damage.hurt(o, 9999, 0, false);
            }
        }
        check(app.debug.me().kills == kills && app.debug.me().dealt == dealt, "Nothing counts after the end");
        end(1, 3);
        frames(2);
        check(
                app.debug.screen().equals("PLAY")
                        && app.debug.world() != w
                        && app.debug.world().mission == Mission.ALL[3],
                "PLAY AGAIN starts the same mission over");
        app.debug.skipIntro();
        frames(30);
        app.debug.world().state = World.TEAM0_WON;
        frames(300);
        end(2, 3);
        check(app.debug.screen().equals("BRIEFING"), "NEXT MISSION opens the next briefing");
        tap(W - 80, 320);
        app.debug.skipIntro();
        frames(2);
        check(
                app.debug.world().mission == Mission.ALL[4],
                "And it is the next one (" + app.debug.world().mission.name + ")");
        app.debug.world().state = World.TEAM1_WON;
        World lost = app.debug.world();
        frames(300);
        end(1, 2);
        frames(2);
        app.debug.skipIntro();
        frames(2);
        check(app.debug.world() != lost && app.debug.world().mission == Mission.ALL[4], "And so after a loss");
        app.back();
        frames(2);
        pick(3);
    }

    /** The host's lobby through its buttons. */
    static void lobby() throws Exception {
        app.debug.open("LOBBY");
        frames(2);
        Host h = app.debug.host();
        float side = Math.min(220, W * .28f),
                w = W - 68 - side - 12,
                cw = (w - 8) / 2,
                rh = (360 - 54 - 62 - 16) / 8f,
                bar = 360 - 54 + 22;
        check(h.setup.seats.size() == 4 && h.setup.count(0) == 2, "A new lobby has two on each side");
        tap(34 + cw / 2, 70 + 2 * rh + 8);
        tap(34 + cw + 8 + cw / 2, 70 + 2 * rh + 8);
        check(h.setup.count(0) == 3 && h.setup.count(1) == 3, "ADD BOT adds one to its side");
        MatchSetup.Seat last = h.setup.seats.get(5);
        tap(34 + cw + 8 + cw / 2, 70 + 2 * rh + 8);
        float bw = Math.min(190, (w - 16) / 3);
        int skill = last.skill;
        tap(34 + bw + 8 + bw / 2, bar);
        check(last.skill == (skill + 1) % 3, "SKILL changes that bot's");
        boolean others = true;
        for (MatchSetup.Seat s : h.setup.seats) {
            if (s != last && s.bot) {
                others &= s.skill == skill;
            }
        }
        check(others, "And nobody else's");
        tap(34 + bw / 2, bar);
        check(last.team == 0 && h.setup.count(0) == 4, "TO BLUE moves it");
        tap(34 + 2 * (bw + 8) + bw / 2, bar);
        check(!h.setup.seats.contains(last) && h.setup.seats.size() == 5, "KICK removes it");
        Client c = new Client(java.net.InetAddress.getByName("127.0.0.1"), h.port(), "GUEST", new Loadout(1, 0, 0));
        Input in = new Input();
        for (int i = 0; i < 400 && h.humans() < 2; i++) {
            frames(1);
            c.update(1 / 60f, in);
            Thread.sleep(3);
        }
        MatchSetup.Seat p = h.setup.seats.get(5);
        int row = 0;
        for (MatchSetup.Seat s : h.setup.seats) {
            if (s.team == p.team && s != p) {
                row++;
            }
        }
        bw = Math.min(190, (w - 8) / 2);
        tap(34 + p.team * (cw + 8) + cw / 2, 70 + row * rh + 8);
        tap(34 + bw + 8 + bw / 2, bar);
        check(h.humans() == 2, "Kicking a person asks first");
        tap(W / 2 + 92, 222);
        check(h.humans() == 1 && h.setup.seats.size() == 5, "And then does it");
        for (int i = 0; i < 200 && !c.kicked; i++) {
            frames(1);
            c.update(1 / 60f, in);
            Thread.sleep(3);
        }
        check(c.kicked, "They are told");
        c.close();
        for (MatchSetup.Seat s : h.setup.seats) {
            s.team = 0;
        }
        tap(W - 80, 324);
        check(app.debug.screen().equals("LOBBY"), "START MATCH waits for two sides");
        tap(34 + cw / 2, 70 + 8);
        tap(34 + 40, bar);
        check(h.setup.seats.get(0).team == 1, "The host can change sides too");
        tap(W - 80, 324);
        check(app.debug.screen().equals("PLAY") && app.debug.me().team == 1, "And then flies for red");
        app.debug.open("TITLE");
        frames(2);
    }

    /** Bot Battle is the lobby's screen without the network. */
    static void botBattle() throws Exception {
        app.debug.skirmish(World.MODE_TDM, Env.ORBIT, 7);
        app.debug.open("SKIRMISH");
        frames(2);
        float side = Math.min(220, W * .28f),
                w = W - 68 - side - 12,
                cw = (w - 8) / 2,
                bw = Math.min(190, (w - 16) / 3),
                bar = 328,
                rh = 28.5f;
        tap(34 + cw + 8 + cw / 2, 70 + 8);
        for (int i = 0; i < 6; i++) {
            tap(34 + 2 * (bw + 8) + bw / 2, bar);
        }
        tap(W - 80, 324);
        frames(2);
        World one = app.debug.world();
        check(
                app.debug.screen().equals("PLAY") && one.ships.size() == 2,
                "Six taps on KICK leave one bot to fight (" + app.debug.screen() + ", " + one.ships.size() + ")");
        check(one.ships.get(0).team != one.ships.get(1).team, "On the other side");
        app.back();
        frames(2);
        pick(3);
        check(app.debug.screen().equals("SKIRMISH"), "EXIT leads back to the setup");
        tap(W - 80, 324);
        frames(2);
        check(app.debug.world().ships.size() == 2, "Which is as it was left");
        app.debug.open("TITLE");
        frames(2);
    }

    /** The vote through the real screens, as the host and as a guest, also from the pause menu. */
    static void rematches() throws Exception {
        Input in = new Input();
        float dt = 1 / 60f;
        java.net.InetAddress here = java.net.InetAddress.getByName("127.0.0.1");
        app.debug.open("LOBBY");
        Client c = new Client(here, app.debug.host().port(), "GUEST", new Loadout(1, 0, 0));
        for (int i = 0; i < 400 && app.debug.host().humans() < 2; i++) {
            frames(1);
            c.update(dt, in);
            Thread.sleep(3);
        }
        tap(W - 80, 324);
        for (int round = 0; round < 2; round++) { // From the table, and with the host on the pause menu
            for (int i = 0; i < 200; i++) {
                frames(1);
                c.update(dt, in);
                if (c.world != null) {
                    c.world.step();
                }
                Thread.sleep(3);
            }
            World w = app.debug.world();
            if (round == 1) {
                app.back();
                frames(2);
            }
            w.state = World.TEAM0_WON;
            for (int i = 0; i < 260; i++) {
                frames(1);
                c.update(dt, in);
                Thread.sleep(3);
            }
            check(
                    app.debug.screen().equals("RESULT") && c.people == 2,
                    round == 1 ? "The match ends for a host on the pause menu too" : "Both reach the table");
            end(1, 2);
            check(app.debug.host().vote, "The host votes with the button");
            c.vote = true;
            for (int i = 0; i < 400 && app.debug.world() == w; i++) {
                frames(1);
                c.update(dt, in);
                Thread.sleep(3);
            }
            check(
                    app.debug.world() != w
                            && app.debug.screen().equals("PLAY")
                            && app.debug.host().world == app.debug.world(),
                    "The rematch puts the host back in the cockpit");
        }
        c.close();
        app.debug.open("TITLE");
        frames(2);
        Host h = new Host("HOST", new Loadout(1, 0, 0), 47115);
        h.setup.setBots(2);
        app.debug.join(here, 47115);
        for (int i = 0; i < 400 && h.humans() < 2; i++) {
            frames(1);
            h.update(dt);
            Thread.sleep(3);
        }
        h.start();
        for (int i = 0; i < 200; i++) {
            frames(1);
            h.update(dt);
            if (h.world != null) {
                h.world.step();
            }
            Thread.sleep(3);
        }
        check(app.debug.screen().equals("PLAY"), "The guest is in the match");
        World w = app.debug.world();
        h.world.state = World.TEAM1_WON;
        for (int i = 0; i < 260; i++) {
            frames(1);
            h.update(dt);
            h.world.step();
            Thread.sleep(3);
        }
        end(1, 2);
        for (int i = 0; i < 100; i++) {
            frames(1);
            h.update(dt);
            Thread.sleep(3);
        }
        check(h.votes() == 1 << app.debug.client().myShip && h.rematchIn < 0, "A guest's button votes");
        h.vote = true;
        for (int i = 0; i < 400 && app.debug.world() == w; i++) {
            frames(1);
            h.update(dt);
            Thread.sleep(3);
        }
        check(app.debug.world() != w && app.debug.screen().equals("PLAY"), "The guest is taken into the rematch");
        h.close();
        frames(20);
        app.debug.open("TITLE");
        frames(2);
    }

    /** Taps an entry of the pause menu: resume, restart, settings, exit. */
    static void pick(int i) {
        tap(W / 2, 96 + i * 57 + 24);
    }

    static void tap(float x, float y) {
        ev(0, 0, x, y);
        frames(2);
        ev(2, 0, x, y);
        frames(2);
    }

    /** Getting in and out of matches: nothing pressed by accident, nothing lost, and always a way back. */
    static void flow() throws Exception {
        app.prefs.control = Prefs.CTRL_TILT;
        app.prefs.killCam = false;
        app.debug.skirmish(World.MODE_SURVIVAL, 0, 2);
        frames(30);
        app.debug.world().wave = 7;
        app.back();
        frames(2);
        check(
                app.debug.screen().equals("PAUSE") && app.synth.engineLevel == 0 && app.synth.engineBoost == 0,
                "The engine is silent while paused");
        app.back();
        frames(2);
        check(app.synth.engineLevel > 0, "And comes back with the game");
        app.back();
        frames(2);
        pick(0);
        check(app.debug.screen().equals("PLAY"), "RESUME goes back to the battle");
        // The whole settings screen, in the middle of a battle
        app.back();
        frames(2);
        pick(2);
        check(app.debug.inSettings(), "The pause menu opens the settings");
        Ship held = app.debug.me();
        V3 was = new V3(held.pos.x, held.pos.y, held.pos.z);
        float sens = app.prefs.sensitivity;
        int view = app.prefs.view;
        tap(60, 110);
        check(
                app.prefs.sensitivity == sens + .25f && plat.save.contains("sens"),
                "Sensitivity can be changed there (" + sens + " to " + app.prefs.sensitivity + ")");
        frames(30);
        check(held.pos.dist(was) == 0, "The battle waits meanwhile");
        tap(30, 22);
        check(
                app.debug.screen().equals("PAUSE") && !app.debug.inSettings() && app.prefs.view == view,
                "The back arrow returns to the pause menu, and no flight button behind it is pressed");
        pick(2);
        app.back();
        frames(2);
        check(app.debug.screen().equals("PAUSE") && !app.debug.inSettings(), "So does the back button");
        app.back();
        frames(2);
        check(app.debug.screen().equals("PLAY"), "And from there back into the battle");
        frames(20);
        plat.tiltV = new float[] {0, .1f};
        frames(3);
        float quick = Math.abs(app.debug.me().in.roll);
        app.prefs.sensitivity = sens;
        frames(3);
        float slow = Math.abs(app.debug.me().in.roll);
        plat.tiltV = new float[] {0, 0};
        check(quick > slow && slow > 0, "The new sensitivity steers at once (" + slow + " to " + quick + ")");
        app.back();
        frames(2);
        pick(2);
        app.back();
        frames(1);
        app.back();
        frames(2);
        app.back();
        frames(2);
        check(
                app.debug.screen().equals("PAUSE") && !app.debug.inSettings(),
                "Pausing again opens the pause menu, not the settings");
        app.back();
        frames(2);
        app.back();
        frames(2);
        pick(3);
        check(
                app.debug.screen().equals("SKIRMISH") && plat.save.contains("bestwave=7"),
                "Quitting a survival run keeps the furthest wave and returns to its setup (" + app.debug.screen()
                        + ")");
        app.debug.skirmish(World.MODE_TDM, 0, 3);
        frames(30);
        float bx = W / 2 + 89, by = 331; // Where PLAY AGAIN will be
        ev(0, 3, bx, by);
        frames(3);
        app.debug.world().state = World.TEAM0_WON;
        frames(3);
        ev(2, 3, bx, by);
        frames(2);
        ev(0, 3, bx, by);
        frames(2);
        ev(2, 3, bx, by);
        frames(2);
        check(
                app.debug.screen().equals("RESULT"),
                "Thumbs still flying when a match ends don't press the buttons that appear");
        frames(40);
        app.back();
        frames(2);
        check(app.debug.screen().equals("SKIRMISH"), "Android's back button works on the score sheet");
        app.debug.skirmish(World.MODE_TDM, 0, 3);
        frames(30);
        World old = app.debug.world();
        old.state = World.DRAW;
        frames(60);
        tap(bx, by);
        check(app.debug.screen().equals("PLAY") && app.debug.world() != old, "PLAY AGAIN starts a new match");
        old = app.debug.world();
        app.back();
        frames(2);
        pick(1);
        check(app.debug.screen().equals("PLAY") && app.debug.world() != old, "RESTART does too, from the pause menu");
        app.debug.world().wave = 0;
        app.back();
        frames(2);
        pick(3);
        endScreen();
        lobby();
        botBattle();
        rematches();
        String good = plat.save;
        ShotRec.Fake q = new ShotRec.Fake();
        q.save = good.replace("sens=1.0", "sens=x9").replace("kills=", "kills=junk\nzz=");
        App again = new App(q);
        check(
                again.prefs.bestWave == 7 && again.prefs.sensitivity == 1,
                "One unreadable line in a save doesn't cost the rest of it");
    }

    /** Holds a make-believe phone: lean back from upright, then turned like a wheel. Degrees. */
    static void hold(Tilt t, double lean, double wheel, int turns, long ms) {
        double l = Math.toRadians(lean), w = Math.toRadians(wheel);
        // Screen axes: right, up, out of the screen. World up seen from them.
        double sx = -Math.sin(w), sy = Math.cos(w) * Math.cos(l), sz = Math.cos(w) * Math.sin(l);
        double[] x = {sx, sy, -sx, -sy}, y = {sy, -sx, -sy, sx}; // The same from the phone, by quarter turns.
        t.feed((float) x[turns], (float) y[turns], (float) sz, turns, ms * 1000000L);
    }

    static float deg(float r) {
        return (float) Math.toDegrees(r);
    }

    static void tiltMaths() {
        for (double lean : new double[] {0, 40, 85, 120, 170, 179, -175}) {
            for (int f = 0; f < 4; f++) { // Upright, in the lap, flat, and lying back with the phone overhead.
                Tilt t = new Tilt();
                boolean ok = true;
                for (int i = 0; i < 10; i++) {
                    hold(t, lean, 0, f, i * 10);
                }
                for (int i = 10; i < 60; i++) {
                    hold(t, lean - 12, 0, f, i * 10);
                }
                float up = deg(t.read()[0]), r0 = deg(t.read()[1]);
                for (int i = 60; i < 110; i++) {
                    hold(t, lean, 14, f, i * 10);
                }
                float p1 = deg(t.read()[0]), right = deg(t.read()[1]);
                ok = Math.abs(up - 12) < .5f && Math.abs(r0) < .5f && Math.abs(p1) < .5f && Math.abs(right - 14) < .5f;
                if (!ok || f == 0) {
                    check(
                            ok,
                            "Tilt held at " + (int) lean + " degrees, turned " + f + ": 12 up reads " + Math.round(up)
                                    + ", 14 right reads " + Math.round(right));
                }
            }
        }
        Tilt t = new Tilt();
        for (int i = 0; i < 10; i++) {
            hold(t, 40, 6, 1, i * 10);
        }
        check(Math.abs(deg(t.read()[1])) < .1f, "Held slightly crooked, CENTER still means straight ahead");
        float[] at = new float[2];
        int n = 0;
        for (int step : new int[] {5, 20}) {
            t = new Tilt();
            hold(t, 40, 0, 1, 0);
            for (int ms = step; ms <= 40; ms += step) {
                hold(t, 40, 18, 1, ms);
            }
            at[n++] = deg(t.read()[1]);
        }
        check(
                Math.abs(at[0] - at[1]) < .5f && at[0] > 14,
                String.format(
                        "Tilt feels the same at 50 and 200 readings a second (%.1f and %.1f of 18 degrees after 40 ms)",
                        at[1], at[0]));
        long ms = 1000000L;
        t = new Tilt();
        t.jolt(18, 0, 0, 1000 * ms);
        t.jolt(16, 2, 0, 1020 * ms);
        check(!t.takeShake(1030 * ms), "One hard jolt is not a shake");
        t.jolt(18, 0, 0, 3000 * ms);
        t.jolt(-17, 0, 0, 3120 * ms);
        check(t.takeShake(3130 * ms) && !t.takeShake(3131 * ms), "Back and forth is, once");
        t.jolt(18, 0, 0, 5000 * ms);
        t.jolt(-17, 0, 0, 5120 * ms);
        check(!t.takeShake(9000 * ms), "A shake in a menu doesn't roll the ship later");
        // Taking a hit vibrates the phone, and the sensor feels that. The motor swings at 100 to 200 times a second,
        // and is read at whatever moment the sensor happens to look, so it can pass for almost anything.
        int rolled = 0, fooled = 0;
        for (int hz = 90; hz <= 230; hz += 7) {
            for (int step : new int[] {5, 10, 20}) {
                for (int told = 0; told < 2; told++) {
                    // What MainActivity does for a 220 ms buzz
                    t = new Tilt();
                    long t0 = 10000 * ms;
                    if (told == 1) {
                        t.deafUntil(t0 + 420 * ms);
                    }
                    for (int i = 0; i * step < 220; i++) {
                        long now = t0 + i * step * ms;
                        t.jolt(24 * (float) Math.sin(now / 1e9 * hz * 6.2832), 3, 0, now);
                    }
                    if (t.takeShake(t0 + 230 * ms)) {
                        if (told == 1) {
                            rolled++;
                        } else {
                            fooled++;
                        }
                    }
                }
            }
        }
        check(
                rolled == 0,
                "The phone's own vibration never rolls the ship (untold, it would pass for a shake at " + fooled
                        + " of 63 speeds)");
        t = new Tilt();
        t.deafUntil(1000 * ms);
        t.jolt(20, 0, 0, 1300 * ms);
        t.jolt(-20, 0, 0, 1420 * ms);
        check(t.takeShake(1430 * ms), "And a real shake right after it still does");
    }

    /** The railgun fires when the thumb lifts, on the frame. */
    static void railgun() {
        app.prefs.hangar[1].secondary = Secondary.RAIL;
        begin(Prefs.CTRL_TOUCH);
        Ship me = app.debug.me();
        int had = me.ammo;
        float x = W - 170, y = 360 - 48;
        ev(0, 3, x, y);
        frames(66);
        float charge = me.charge;
        boolean kept = me.ammo == had;
        ev(2, 3, x, y);
        frames(2);
        check(
                charge > 1 && charge < 1.15f && kept && me.ammo == had - 1 && me.charge == 0,
                "Holding the button charges the railgun and lifting the thumb fires it (" + charge + " s)");
        frames(90);
        ev(0, 3, x, y);
        frames(20);
        ev(2, 3, x, y);
        frames(30);
        check(me.ammo == had - 1 && me.charge == 0, "Lifting it too early fires nothing");
        ev(0, 3, x, y);
        frames(80);
        boolean full = me.charge > 1;
        app.back();
        frames(5);
        ev(2, 3, x, y);
        app.back();
        frames(5);
        check(full && me.ammo == had - 1, "Pausing with a full charge doesn't fire it");
        app.prefs.hangar[1].secondary = Secondary.MISSILE;
    }

    private static School school() {
        return app.debug.world().school;
    }

    /** The tutorials as a thumb meets them: what is on screen, what answers, and that doing it is what counts. */
    static void tutorial() {
        begin(Prefs.CTRL_TOUCH, Mission.BOOT_CAMP);
        ev(0, 1, W - 74, 290); // The gun, which isn't there yet
        ev(0, 2, W - 40, 228); // Nor is the throttle
        frames(3);
        boolean bare = !on(Input.FIRE) && in().throttle > .6f;
        ev(3, 0, 0, 0);
        frames(2);
        check(bare && school().lesson() == Lesson.STEER, "The first lesson has nothing but steering");
        press(W - 163, 50); // USE TILT
        boolean tilt = app.prefs.control == Prefs.CTRL_TILT;
        press(W - 163, 50);
        check(tilt && app.prefs.control == Prefs.CTRL_TOUCH, "It lets you try tilt and the stick");
        press(W - 163, 22);
        check(school().lesson() == Lesson.SPEED, "A lesson can be skipped");
        ev(0, 2, W - 30, 200);
        frames(2);
        ev(1, 2, W - 30, 240);
        frames(50);
        boolean half = school().done == 1;
        ev(1, 2, W - 30, 90);
        frames(50);
        ev(2, 2, W - 30, 90);
        check(half && school().done == 2 && school().praise > 0, "Sliding the throttle down and up is the second");
        frames(110);
        boolean next = school().lesson() == Lesson.BOOST;
        ev(0, 3, W - 98, 210);
        frames(3);
        boolean boosts = on(Input.BOOST);
        frames(150);
        ev(2, 3, W - 98, 210);
        frames(100);
        check(
                next && boosts && school().lesson() == Lesson.GUNS,
                "Holding BOOST is the third, and then the guns come in");
        while (school().lesson() != Lesson.HEAT) {
            press(W - 163, 22);
        }
        ev(0, 4, W - 74, 290);
        frames(60 * 5);
        boolean cooked = school().part == 1 && app.debug.me().ventT > 0;
        ev(2, 4, W - 74, 290);
        for (int i = 0; i < 300 && !Weapons.canReset(app.debug.me()); i++) {
            frames(1);
        }
        press(W - 74, 290);
        check(cooked && school().praise > 0, "Overheating the guns and resetting them on the green is one more");
        for (int i = 0; i < 9 && app.debug.screen().equals("PLAY"); i++) {
            press(W - 163, 22);
        }
        frames(300);
        check(app.debug.screen().equals("RESULT"), "After the last one it is over (" + app.debug.screen() + ")");
        // Someone who opens the game for the first time
        App old = app;
        ShotRec.Fake was = plat;
        plat = new ShotRec.Fake();
        app = new App(plat);
        app.surfaceCreated();
        app.surfaceChanged(1560, 720);
        frames(3);
        press(W / 2 + 110, 360 / 2 + 42);
        boolean lesson = app.debug.screen().equals("PLAY") && school() != null;
        App again = new App(plat);
        again.surfaceCreated();
        again.surfaceChanged(1560, 720);
        app = again;
        frames(3);
        press(W - 120, 40);
        check(
                lesson && app.debug.screen().equals("CAMPAIGN"),
                "A new player is offered the first lesson, once (" + lesson + ", " + app.debug.screen() + ")");
        app = old;
        plat = was;
        begin(Prefs.CTRL_TOUCH);
        ev(0, 1, W - 74, 290);
        frames(3);
        boolean fires = on(Input.FIRE);
        ev(2, 1, W - 74, 290);
        frames(2);
        check(school() == null && fires, "Any other flight has all of its buttons");
    }

    /** The phone works hard only while someone flies. */
    static void power() {
        app.debug.settings();
        frames(2);
        boolean menu = plat.fps == 60 && !plat.lit && !plat.feeling;
        begin(Prefs.CTRL_TILT);
        frames(2);
        boolean flight = plat.fps == 0 && plat.lit && plat.feeling;
        app.back();
        frames(2);
        boolean paused = plat.fps == 30 && !plat.lit && !plat.feeling;
        ev(0, 4, 5, 5);
        frames(1);
        boolean touched = plat.fps == 60;
        ev(3, 4, 0, 0);
        frames(2);
        app.back();
        frames(2);
        boolean again = plat.fps == 0 && plat.lit && plat.feeling;
        begin(Prefs.CTRL_TOUCH);
        frames(2);
        boolean stick = plat.fps == 0 && plat.lit && !plat.feeling;
        check(
                menu && flight && paused && touched && again && stick,
                "Menus and the pause screen spare the battery, and flying gets everything it needs (" + menu + ", "
                        + flight + ", " + paused + ", " + touched + ", " + again + ", " + stick + ")");
        Tilt t = new Tilt();
        hold(t, 40, 0, 1, 0);
        hold(t, 40, 25, 1, 500);
        boolean turning = Math.abs(t.read()[1]) > .2f;
        t.rest();
        boolean straight = t.read()[0] == 0 && t.read()[1] == 0;
        hold(t, 40, 25, 1, 9000);
        check(
                turning && straight && Math.abs(t.read()[1]) > .4f,
                "Sensors that rest steer straight, and pick up at once where the phone is");
    }

    private static void press(float x, float y) {
        ev(0, 4, x, y);
        frames(2);
        ev(2, 4, x, y);
        frames(2);
    }

    /** The save goes out as a file and comes back in, and any other file is turned away. */
    static void saveFile() {
        app.debug.settings();
        app.prefs.fov = 71;
        frames(2);
        float cell = (W - 2 * 34 - 24) / 4, row = 304 + 18, x = 34 + 2 * (cell + 8) + 20, by = 80 + 200 - 56 + 19;
        float bw = (480f - 56) / 3, left = (W - 480) / 2;
        press(x, row);
        press(left + 36 + 2 * bw + 20, by); // EXPORT
        app.prefs.fov = 50;
        press(left + 28 + bw + 20, by); // IMPORT
        boolean asked = app.prefs.fov == 50;
        press(W / 2 + 92, 222); // REPLACE
        check(
                plat.file != null && plat.file.contains("fov=71") && asked && app.prefs.fov == 71,
                "A save goes out to a file and comes back in, after a yes");
        plat.file = "just some notes";
        app.prefs.fov = 55;
        press(left + 28 + bw + 20, by);
        press(left + 36 + 2 * bw + 20, by); // Not REPLACE this time, but EXPORT again
        check(app.prefs.fov == 55 && plat.file.contains("fov=55"), "Another file is turned away");
        press(left + 40, by);
        app.prefs.fov = 58;
    }

    /** Picking parts from a list. The hangar shows a standard Talon. */
    static void parts(float x, float w) {
        float mid = x + w / 2, gun = 48 + 17, bay = gun + 2 * 38, paint = gun + 4 * 38, module = 48 + 15, next = 33.7f;
        press(mid, gun); // It was under the question, if there was one.
        String was = app.prefs.hangar[1].encode();
        ev(0, 4, mid, 48 + 150);
        frames(3);
        boolean only = app.prefs.hangar[1].encode().equals(was);
        ev(2, 4, mid, 48 + 150);
        frames(2);
        check(only && app.prefs.hangar[1].gun > Gun.PULSE, "A finger on a gun only shows it, and lifting fits it");
        press(x + w - 55, 24);
        press(mid, bay);
        press(mid, module + 3 * next); // The afterburner, which is in bay 2.
        int[] m = app.prefs.hangar[1].mods;
        check(
                m[0] == ShipModule.BURNER && m[1] == ShipModule.SHIELD,
                "A module from another bay trades places (" + m[0] + ", " + m[1] + ")");
        press(mid, module + 8 * next);
        check(app.prefs.hangar[1].mods[0] == 0, "A bay can be left empty");
        press(mid, module + 8 * next);
        press(mid, paint); // Tapping what is fitted closed the list.
        int color = app.prefs.hangar[1].paint;
        press(mid, 340);
        check(app.prefs.hangar[1].paint == color, "Paint that isn't earned stays locked");
        press(50, 24);
    }

    /** The names of the Talon's saved loadouts, in order. */
    static String saved() {
        StringBuilder s = new StringBuilder();
        for (String line : plat.save.split("\n")) {
            if (line.startsWith("fit") && line.contains("=1,")) {
                s.append(s.length() > 0 ? "|" : "").append(line.substring(line.indexOf(';') + 1));
            }
        }
        return s.toString();
    }

    /** What a saved loadout holds. */
    static String fitOf(String name) {
        for (String line : plat.save.split("\n")) {
            if (line.startsWith("fit") && line.endsWith(";" + name)) {
                return line.substring(line.indexOf('=') + 1, line.indexOf(';'));
            }
        }
        return "";
    }

    /** Everything the hangar's saved loadouts can do, and finding them again the next time. */
    static void loadouts() {
        app.debug.ship(1);
        app.debug.hangar(0);
        frames(2);
        float edge = 34, w = (W - 2 * edge - 24) / 2, x = edge + w + 24;
        float row = 48 + 19, step = 42, rename = x + w - 86, copy = rename + 33, delete = copy + 33, save = x + w - 131;
        float saveAs = x + w / 2, under = 48 + 19;
        float yes = 510, other = 390, no = 260, answers = 222, reset = 337;
        Loadout l = app.prefs.hangar[1];
        l.gun = Gun.LANCE;
        l.secondary = Secondary.RAIL;
        String sniper = l.encode();
        plat.answer = "Sniper";
        press(x + w - 55, 24);
        press(saveAs, under);
        l.gun = Gun.SCATTER;
        String brawler = l.encode();
        plat.answer = "Brawler";
        frames(2);
        press(saveAs, under + step);
        press(x + 60, row);
        check(
                saved().equals("SNIPER|BRAWLER") && app.prefs.hangar[1].encode().equals(sniper),
                "Loadouts are saved under a name, and tapping one fits it");

        app.prefs.hangar[1].gun = Gun.BEAM;
        String beam = app.prefs.hangar[1].encode();
        frames(2);
        press(save, row);
        check(
                fitOf("SNIPER").equals(beam) && saved().equals("SNIPER|BRAWLER"),
                "SAVE keeps the changes in its own row");
        press(save, row);
        check(app.prefs.hangar[1].encode().equals(beam), "With nothing changed there is no SAVE");
        app.prefs.hangar[1] = Loadout.decode(sniper);
        frames(2);
        press(save, row + step);
        press(no, answers);
        boolean kept = fitOf("BRAWLER").equals(brawler);
        press(save, row + step);
        press(yes, answers);
        check(kept && fitOf("BRAWLER").equals(sniper), "Saving over another one asks first");
        app.prefs.hangar[1].gun = Gun.PULSE;
        frames(2);
        press(x + 60, row + step);
        check(app.prefs.hangar[1].encode().equals(sniper), "Tapping the one that was changed undoes the changes");

        app.prefs.hangar[1] = Loadout.decode(brawler);
        plat.answer = "sniper";
        frames(2);
        press(saveAs, under + 2 * step);
        press(no, answers);
        kept = saved().equals("SNIPER|BRAWLER") && fitOf("SNIPER").equals(beam);
        press(saveAs, under + 2 * step);
        plat.answer = "Close in";
        press(other, answers);
        check(kept && saved().equals("SNIPER|BRAWLER|CLOSE IN"), "A name that is taken asks, and RENAME takes another");
        app.prefs.hangar[1].gun = Gun.PULSE;
        String pulse = app.prefs.hangar[1].encode();
        plat.answer = "SNIPER";
        frames(2);
        press(saveAs, under + 3 * step);
        press(yes, answers);
        check(
                saved().equals("SNIPER|BRAWLER|CLOSE IN") && fitOf("SNIPER").equals(pulse),
                "And OVERWRITE replaces the old one");

        press(rename, row + step);
        press(no, answers);
        kept = saved().equals("SNIPER|BRAWLER|CLOSE IN");
        press(rename, row + step);
        press(yes, answers);
        kept &= saved().equals("SNIPER|CLOSE IN") && fitOf("SNIPER").equals(sniper);
        plat.answer = "Long range one!!";
        press(rename, row);
        check(kept && saved().equals("LONG RANGE ONE|CLOSE IN"), "Renaming asks too when the name is taken");

        press(x + 60, row);
        press(copy, row);
        press(copy, row);
        check(
                saved().equals("LONG RANGE ONE|LONG RANGE ONE 2|LONG RANGE ONE 3|CLOSE IN")
                        && fitOf("LONG RANGE ONE 2").equals(sniper),
                "A copy gets the next free number (" + saved() + ")");
        press(copy, row);
        press(copy, row);
        check(saved().split("\\|").length == 5, "Five is the most, for copies too");
        app.prefs.hangar[1].gun = Gun.SCATTER;
        frames(2);
        press(saveAs, under + 5 * step);
        check(saved().split("\\|").length == 5, "And for new ones");

        press(delete, row + 4 * step);
        press(x + 60, row); // Behind the question, so nothing.
        boolean safe = app.prefs.hangar[1].gun == Gun.SCATTER;
        press(no, answers);
        boolean asked = saved().contains("CLOSE IN");
        press(delete, row + 4 * step);
        press(yes, answers);
        check(safe && asked && !saved().contains("CLOSE IN"), "Deleting one asks first");

        press(50, 24); // Back to the parts, not out of the hangar.
        l = app.prefs.hangar[1];
        l.paint = 1;
        l.secondary = Secondary.TORPEDO;
        String mine = l.encode();
        press(x + w / 2, reset);
        app.back();
        frames(2);
        kept = app.prefs.hangar[1].encode().equals(mine);
        press(x + w / 2, reset);
        press(yes, answers);
        Loadout first = Loadout.standard(1);
        first.paint = 1;
        check(
                kept
                        && app.prefs.hangar[1].encode().equals(first.encode())
                        && plat.save.contains("load1=" + first.encode())
                        && saved().contains("LONG RANGE ONE"),
                "Resetting asks first, and leaves the paint and the saved loadouts alone");
        press(x + w / 2, reset);
        parts(x, w);

        press(x + w - 55, 24);
        app.prefs.hangar[1].gun = Gun.SCATTER;
        app.prefs.hangar[1].secondary = Secondary.TORPEDO;
        mine = app.prefs.hangar[1].encode();
        frames(2);
        press(x + 60, row);
        press(x + 60, row + step);
        kept = !app.prefs.hangar[1].encode().equals(mine);
        press(x + w - 30, 48 + 4 * step + 54);
        check(kept && app.prefs.hangar[1].encode().equals(mine), "UNDO brings back changes that weren't saved");
        press(x + 60, row + step);
        String names = saved(), from = "\nfrom1=" + saved().split("\\|")[1] + "\n";
        ShotRec.Fake next = new ShotRec.Fake();
        next.save = plat.save;
        plat = next;
        App again = new App(next);
        again.surfaceCreated();
        again.surfaceChanged(1560, 720);
        again.frame(1 / 60f);
        app = again;
        app.debug.hangar(0);
        press(34 + 10, 55); // Any ship: that saves.
        check(
                saved().equals(names) && next.save.contains(from),
                "And they are all there the next time, with the one you flew");
    }
}
