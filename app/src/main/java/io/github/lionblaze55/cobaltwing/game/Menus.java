package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Daily;
import io.github.lionblaze55.cobaltwing.core.Env;
import io.github.lionblaze55.cobaltwing.core.Gun;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.Mission;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.Secondary;
import io.github.lionblaze55.cobaltwing.core.ShipClass;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** The title, the briefing, the daily patrol and the page of instructions, and the scene behind every menu. */
final class Menus extends Part {
    Menus(App a) {
        super(a);
    }

    final Quat previewRot = new Quat();
    final int titleEnv = Env.ORBIT;

    void menuBackdrop(float dt) {
        scene.loadEnv(titleEnv, null);
        float t = app.time * .05f;
        scene.camera.lookAt(
                new V3((float) Math.sin(t) * 30, 8 + (float) Math.sin(t * .7f) * 3, (float) Math.cos(t) * 30),
                new V3(0, -1, 0));
        // The map has planets of its own.
        scene.drawBackdrop(Env.ALL[titleEnv], app.screen != App.Screen.CAMPAIGN);
    }

    void title() {
        float W = ui.w, H = ui.h, x = Math.max(22, edge());
        ui.gradH(W * .36f, 0, W * .64f, H, 0x020814, 0, .86f);
        ui.gradV(0, H - 60, W, 60, 0x000000, 0, .7f);
        // The name is the design: wide-set vector capitals with a scan line through them.
        ui.text("COBALT", x, 22, 46, 0xFFFFFF, 1, 0);
        ui.text("WING", x, 76, 46, Ui.COBALT, 1, 0);
        ui.gradH(x, 130, 270, 1, Ui.AMBER, 1, 0);
        ui.text("3D SPACE DOGFIGHTING", x, 137, 8, Ui.AMBER, 1, 0);
        float bw = 196, bx = W - bw - Math.max(18, edge()), y = 22, bh = 42, gap = 7;
        if (button("CAMPAIGN", bx, y, bw, bh, Ui.COBALT, true)) {
            app.screen = App.Screen.CAMPAIGN;
        }
        y += bh + gap;
        if (button("LOCAL MULTIPLAYER", bx, y, bw, bh, Ui.AMBER, true)) {
            plat.requestP2pPermission();
            app.screen = App.Screen.LOCAL;
        }
        y += bh + gap;
        if (button("BOT BATTLE", bx, y, (bw - 7) / 2, bh, Ui.COBALT, false)) {
            app.screen = App.Screen.SKIRMISH;
        }
        if (button("DAILY PATROL", bx + (bw + 7) / 2, y, (bw - 7) / 2, bh, Ui.AMBER, false)) {
            app.screen = App.Screen.DAILY;
        }
        y += bh + gap;
        if (button("HANGAR", bx, y, bw, bh, Ui.COBALT, false)) {
            app.hangarScreen.openHangar();
        }
        y += bh + gap;
        if (button("SETTINGS", bx, y, (bw - 7) / 2, bh, Ui.COBALT, false)) {
            app.screen = App.Screen.SETTINGS;
        }
        if (button("HOW TO FLY", bx + (bw + 7) / 2, y, (bw - 7) / 2, bh, Ui.COBALT, false)) {
            app.screen = App.Screen.HOWTO;
        }
        ui.text(
                prefs.callsign + "  /  " + ShipClass.ALL[prefs.currentShip].name + "  /  AWARDS " + prefs.awardsHeld()
                        + " OF " + Prefs.AWARD_COUNT,
                x,
                H - 22,
                8,
                Ui.DIM,
                1,
                0);
    }

    // The briefing and the daily patrol are laid out alike: the mission on the left, your ship and the way in on the
    // right.
    private float leftW() {
        return (ui.w - 2 * edge()) * .58f;
    }

    private float rightX() {
        return edge() + leftW() + 10;
    }

    private float rightW() {
        return ui.w - edge() - rightX();
    }

    private static final float PAD = 12;
    /**
     * The mission: where it is, what it is about, and at the bottom what has to be done. Returns where the briefing
     * ends.
     */
    private float missionText(Mission m, String over, String under) {
        float x = edge() + PAD, w = leftW() - 2 * PAD, bottom = ui.h - 10, y = 80;
        ui.panel(edge(), 54, leftW(), bottom - 54, .86f);
        ui.text(over + "  /  " + Env.ALL[m.env].name, x, 64, 8, Ui.AMBER, 1, 0);
        ui.rect(x, bottom - 76, w, 1, Ui.DIM, .6f);
        ui.text("OBJECTIVE", x, bottom - 68, 7, Ui.DIM, 1, 0);
        ui.wrapped(m.goal, x, bottom - 55, w, 9, Ui.GREEN, 1);
        ui.text(under, x, bottom - 18, 6.5f, Ui.DIM, 1, 0);
        return y + ui.wrapped(m.brief, x, y, w, 9.5f, Ui.INK, 1);
    }

    private float weapons(Loadout l, float y) {
        ui.text(Gun.ALL[l.gun].name, rightX() + 11, y, 7, Ui.DIM, 1, 0);
        ui.text(Secondary.ALL[l.secondary].name, rightX() + 11, y + 12, 7, Ui.DIM, 1, 0);
        return y + 28;
    }

    void briefing(boolean back) {
        Mission m = Mission.ALL[app.missionIdx];
        if (header(m.name, back, App.Screen.CAMPAIGN)) {
            return;
        }
        missionText(
                m, MissionMap.missionLabel(app.missionIdx), Env.ALL[m.env].blurb.toUpperCase(java.util.Locale.ROOT));
        if (app.missionIdx > 0) {
            medalList(prefs.medals[app.missionIdx], edge() + PAD, ui.h - 134, leftW() - 2 * PAD);
        }
        Loadout l = prefs.hangar[prefs.currentShip];
        float x = rightX(), w = rightW(), y = 54;
        shipRow(x, y, w);
        y += STEP;
        flightRow(l, x, y, w, ROW);
        y += STEP;
        difficultyRow(x, y, w);
        y += STEP + 5;
        ui.wrapped(
                l.fighter ? "Roll and pull. No level horizon." : "Bank to turn. The horizon stays level.",
                x + 11,
                weapons(l, y),
                w - 11,
                7.5f,
                l.fighter ? Ui.AMBER : Ui.GREEN,
                1);
        if (button("LAUNCH", x, barY(), w, BAR, Ui.AMBER, true)) {
            app.startMission(app.missionIdx);
        }
    }

    void howTo(boolean back) {
        if (header("HOW TO FLY", back, App.Screen.TITLE)) {
            return;
        }
        // Squatter phones need smaller print to fit it all.
        float W = ui.w, x = edge(), w = (W - 2 * x - 24) / 2, y = 54, size = W < 700 && ui.h < 400 ? 6.8f : 8;
        y += heading("STEERING", x, y);
        y += ui.wrapped(
                        "Turn the phone like a steering wheel. Tip the top edge toward you to climb. CENTER resets"
                                + " neutral. For a touch stick, see Settings.",
                        x,
                        y,
                        w,
                        size,
                        Ui.INK,
                        1)
                + 6;
        y += heading("INTERCEPTORS", x, y);
        y += ui.wrapped(
                        "Bank left or right to turn. The horizon stays level. Pull right over the top to loop, and let"
                                + " go to roll level again.",
                        x,
                        y,
                        w,
                        size,
                        Ui.INK,
                        1)
                + 6;
        y += heading("FIGHTERS", x, y);
        y += ui.wrapped(
                        "Roll until the enemy is above you, then pull back. Harder, but turns tighter. Tap the button"
                                + " at the top left to change in flight.",
                        x,
                        y,
                        w,
                        size,
                        Ui.INK,
                        1)
                + 6;
        y += heading("WINGMEN", x, y);
        y += ui.wrapped(
                        "Tap WING, top left, to have them attack your target, cover you or form up. Tap again for the"
                                + " next order.",
                        x,
                        y,
                        w,
                        size,
                        Ui.INK,
                        1)
                + 6;
        y += heading("SHIPS", x, y);
        ui.wrapped(
                "The line at the top shows how many ships you have left. Shooting an enemy down restores some shield,"
                        + " a missile and your boost.",
                x,
                y,
                w,
                size,
                Ui.INK,
                1);
        float x2 = x + w + 24;
        y = 54;
        y += heading("GUNS", x2, y);
        y += ui.wrapped(
                        "Aim at the box ahead of the target. When it turns green, your shots bend toward it. Fire in"
                            + " bursts: guns overheat. If they do, lift and tap GUN as the needle crosses the green to"
                            + " reset them. You get one try.",
                        x2,
                        y,
                        w,
                        size,
                        Ui.INK,
                        1)
                + 6;
        y += heading("MISSILES", x2, y);
        y += ui.wrapped(
                        "Keep a target in the ring until the brackets stop flashing and the missile button lights up,"
                                + " then fire. Torpedoes need no lock. Used missiles come back one at a time.",
                        x2,
                        y,
                        w,
                        size,
                        Ui.INK,
                        1)
                + 6;
        y += heading("ROLL AND BOOST", x2, y);
        y += ui.wrapped(
                        "ROLL dodges to the side you are steering and shakes off missiles and locks. Blips and ENEMY"
                                + " LOCKING mean you are in someone's sights: turn away. Turning hard with BOOST can"
                                + " outrun a missile.",
                        x2,
                        y,
                        w,
                        size,
                        Ui.INK,
                        1)
                + 6;
        y += heading("THROTTLE", x2, y);
        ui.wrapped(
                "Slide on the gauge at the right edge. Slower turns tighter. Tap BOOST to keep it running, or hold it.",
                x2,
                y,
                w,
                size,
                Ui.INK,
                1);
    }

    private float heading(String s, float x, float y) {
        ui.text(s, x, y, 9, Ui.AMBER, 1, 0);
        return 15;
    }

    Daily patrol;
    boolean inDaily;
    int dailyScore;
    boolean dailyRecord;

    long today() {
        return app.debugDay >= 0 ? app.debugDay : java.time.LocalDate.now().toEpochDay();
    }

    private static String dayName(long day) {
        java.time.LocalDate d = java.time.LocalDate.ofEpochDay(day);
        return d.getMonth().name() + " " + d.getDayOfMonth();
    }

    void daily(boolean back) {
        if (header("DAILY PATROL", back, App.Screen.TITLE)) {
            return;
        }
        if (patrol == null || patrol.day != today()) {
            patrol = new Daily(today());
        }
        headerNote(patrol.mission.name, Ui.AMBER);
        float x = edge() + PAD,
                w = leftW() - 2 * PAD,
                y =
                        missionText(
                                        patrol.mission,
                                        dayName(patrol.day),
                                        "THE SAME ON EVERY PHONE TODAY. PILOT DIFFICULTY.")
                                + 10;
        ui.rect(x, y, 2, 44, Ui.AMBER, 1);
        ui.rect(x + 2, y, w - 2, 44, 0x0A1830, .7f);
        ui.text(Daily.TWIST_NAMES[patrol.twist], x + PAD, y + 7, 9, Ui.AMBER, 1, 0);
        ui.wrapped(Daily.TWIST_INFO[patrol.twist], x + PAD, y + 20, w - 2 * PAD, 7.5f, Ui.INK, 1);
        x = rightX();
        w = rightW();
        if (patrol.loaner == null) {
            shipRow(x, 54, w);
        } else {
            row("BORROWED", ShipClass.ALL[patrol.loaner.ship].name, x, 54, w, ROW);
        }
        y = weapons(patrol.loaner != null ? patrol.loaner : prefs.hangar[prefs.currentShip], 54 + STEP + 5) + 6;
        boolean played = prefs.dailyDay == patrol.day;
        int run = played || prefs.dailyDay == patrol.day - 1 ? prefs.dailyStreak : 0;
        ui.text("BEST TODAY", x + 11, y, 7, Ui.DIM, 1, 0);
        ui.text(played ? "" + prefs.dailyBest : "NOT FLOWN YET", x + 11, y + 13, played ? 18 : 9, Ui.INK, 1, 0);
        ui.text(
                run == 1 ? "1 DAY IN A ROW" : run + " DAYS IN A ROW",
                x + 11,
                y + (played ? 42 : 30),
                7,
                run > 0 ? Ui.AMBER : Ui.DIM,
                1,
                0);
        if (played && button("SHARE", x, barY() - STEP - 3, w, ROW, Ui.COBALT, false)) {
            plat.share(shareText());
        }
        if (button("LAUNCH", x, barY(), w, BAR, Ui.AMBER, true)) {
            startDaily();
        }
    }

    String shareText() {
        return "Cobalt Wing daily patrol, " + dayName(prefs.dailyDay) + ": " + prefs.dailyBest + " points on "
                + new Daily(prefs.dailyDay).mission.name + ". https://lionblaze55.github.io/cobalt-wing/";
    }

    void startDaily() {
        World w = new World(patrol.config(prefs.callsign, prefs.hangar[prefs.currentShip]), true);
        w.ships.get(0).lives = 1;
        app.beginMatch(w, w.ships.get(0));
        inDaily = true;
    }
}
