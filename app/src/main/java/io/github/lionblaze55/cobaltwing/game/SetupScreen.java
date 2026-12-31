package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Difficulty;
import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.core.MatchSetup;
import io.github.lionblaze55.cobaltwing.core.MatchSetup.Seat;
import io.github.lionblaze55.cobaltwing.core.Slot;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.render.Ui;
import java.util.List;

/**
 * Setting up a match: both sides on the left, the mode and arena on the right, and what can be done with the name that
 * is picked along the bottom. Bot Battle is this screen on its own. The multiplayer lobby adds the network to it.
 */
final class SetupScreen extends Part {
    private static final String[] MODE_INFO = {
        "",
        "Hold out together. Pick an upgrade after every wave. A dreadnought joins every fifth.",
        "First team to 15 kills wins.",
        "Bring their flag to your base three times.",
        "Hold the hill alone to score. It moves every 45 seconds. First to 100.",
        "One life a round. First side to three rounds wins."
    };
    private static final float TOP = 54;

    private MatchSetup bots;
    private int picked = -1;

    SetupScreen(App a) {
        super(a);
    }

    // ---- Bot Battle ----

    /** The Bot Battle as it was last set up, with the player's present name and ship. */
    MatchSetup botBattle() {
        if (bots == null) {
            bots = new MatchSetup(prefs.callsign, prefs.hangar[prefs.currentShip], prefs.difficulty, 7, app.dice());
        }
        bots.own().name = prefs.callsign;
        bots.own().loadout = prefs.hangar[prefs.currentShip];
        return bots;
    }

    /** The match on one side, who flies on the other, and the button to start. */
    void botBattle(boolean back) {
        if (header("BOT BATTLE", back, App.Screen.TITLE)) {
            return;
        }
        MatchSetup s = botBattle();
        float y = options(s);
        if (s.coop() && prefs.bestWave > 0) {
            ui.text("YOUR BEST: WAVE " + prefs.bestWave, rightX(), y, 7.5f, Ui.AMBER, 1, 0);
        }
        if (edit(s)) {
            app.startSkirmish();
        }
    }

    // ---- Columns ----

    private float leftW() {
        return rightX() - 12 - edge();
    }

    float rightX() {
        return ui.w - edge() - rightW();
    }

    float rightW() {
        return V3.clamp(ui.w * .28f, 178, 220);
    }

    // ---- The match ----

    /** The rows on the right. Returns where the next thing can go. */
    float options(MatchSetup s) {
        float x = rightX(), w = rightW(), y = TOP;
        int skill = s.skill();
        if (row("MODE", World.MODE_NAMES[s.mode], x, y, w, ROW)) {
            s.mode = World.nextMode(s.mode);
        }
        y += STEP;
        if (row("ARENA", Env.ALL[s.env].name, x, y, w, ROW)) {
            s.env = (s.env + 1) % Env.ALL.length;
        }
        y += STEP;
        if (row("DIFFICULTY", skill < 0 ? "MIXED" : Difficulty.ALL[skill].name, x, y, w, ROW)) {
            s.nextSkill();
        }
        y += STEP;
        shipRow(x, y, w);
        y += STEP + 2;
        return y + ui.wrapped(MODE_INFO[s.mode], x, y, w, 7.5f, Ui.INK, 1) + 6;
    }

    // ---- Who flies ----

    /** Both sides, the buttons for the name that is picked, and START. True when it is pressed. */
    boolean edit(MatchSetup s) {
        sides(s.slots(), s.coop(), 0, s);
        float y = barY(), x = rightX(), w = rightW();
        boolean ready = s.ready();
        seatButtons(s, edge(), y, leftW());
        if (!ready) {
            ui.text("BOTH SIDES NEED A PILOT", x + w / 2, y - 16, 7.5f, Ui.AMBER, 1, 1);
        }
        if (!button("START", x, y, w, BAR, ready ? Ui.AMBER : 0x4A5568, true) || !ready) {
            return false;
        }
        picked = -1;
        return true;
    }

    /** Who flies on which side. With a setup to edit, a tap picks a name and there are buttons to add bots. */
    void sides(List<Slot> all, boolean coop, int mine, MatchSetup s) {
        float x = edge(),
                cw = (leftW() - 8) / 2,
                y = TOP + 16,
                rh = Math.min(32, (ui.h - TOP - 62 - 16) / MatchSetup.TEAM_MAX);
        int[] n = new int[2];
        for (int i = 0; i < all.size(); i++) {
            Slot o = all.get(i);
            int side = coop ? n[0] < MatchSetup.TEAM_MAX ? 0 : 1 : o.team;
            if (seatRow(
                            o,
                            i == mine,
                            i == 0,
                            s != null && s.seats.get(i).id == picked,
                            x + side * (cw + 8),
                            y + n[side]++ * rh,
                            cw,
                            rh - 3)
                    && s != null) {
                int id = s.seats.get(i).id;
                picked = picked == id ? -1 : id;
            }
        }
        if (coop) {
            ui.text("SQUADRON " + all.size(), x, TOP, 7.5f, TEAM_COLOR[0], 1, 0);
        }
        for (int t = 0; t < 2; t++) {
            float sx = x + t * (cw + 8);
            if (!coop) {
                ui.text(TEAM_NAME[t] + " " + n[t], sx, TOP, 7.5f, TEAM_COLOR[t], 1, 0);
            }
            boolean room = n[t] < MatchSetup.TEAM_MAX && (!coop || t == (n[0] < MatchSetup.TEAM_MAX ? 0 : 1));
            if (s != null && room && button("ADD BOT", sx, y + n[t] * rh, cw, rh - 3, Ui.COBALT, false)) {
                s.addBot(coop ? -1 : t);
            }
        }
    }

    /** One pilot. Tapping it opens the buttons for that seat. Says whether it was tapped. */
    private boolean seatRow(Slot o, boolean you, boolean first, boolean on, float x, float y, float w, float h) {
        float ty = y + (h - 8.5f) / 2;
        ui.rect(x, y, w, h, on ? Ui.PRESSED : you ? Ui.MINE : Ui.PANEL, on ? .95f : .72f);
        ui.rect(x, y, 2.5f, h, TEAM_COLOR[o.team], 1);
        if (on) {
            ui.box(x, y, w, h, 1, Ui.COBALT, 1);
        }
        ui.text(o.name, x + 10, ty, 8.5f, you ? Ui.AMBER : Ui.INK, 1, 0);
        String tag =
                o.bot ? Difficulty.ALL[Math.max(0, o.skill)].name + " BOT" : you ? "YOU" : first ? "HOST" : "PLAYER";
        ui.text(
                tag,
                x + w - 8,
                ty + 1,
                6.5f,
                !o.bot ? Ui.GREEN : o.skill == 2 ? 0xFF9A90 : o.skill == 1 ? Ui.INK : Ui.DIM,
                1,
                2);
        if (w > 235) {
            ui.text(ShipClass.ALL[o.loadout.ship].name, x + 108, ty + 1, 6.5f, Ui.DIM, 1, 0);
        }
        return tappedIn(x, y, w, h);
    }

    /** Side, skill and kick, for the name that is picked. */
    private void seatButtons(MatchSetup s, float x, float y, float w) {
        Seat p = null;
        for (Seat o : s.seats) {
            if (o.id == picked) {
                p = o;
            }
        }
        boolean own = p == s.own(), coop = s.coop();
        if (p == null || own && coop) {
            ui.wrapped("Tap a name to switch sides, set a bot's skill or kick someone.", x, y + 12, w, 8, Ui.DIM, 1);
            return;
        }
        int n = (coop ? 0 : 1) + (p.bot ? 1 : 0) + (own ? 0 : 1);
        float bw = Math.min(190, (w - 8 * (n - 1)) / n);
        if (!coop) {
            if (button("TO " + TEAM_NAME[1 - p.team], x, y, bw, BAR, Ui.COBALT, false)) {
                s.switchTeam(p);
            }
            x += bw + 8;
        }
        if (p.bot) {
            if (button("SKILL: " + Difficulty.ALL[p.skill].name, x, y, bw, BAR, Ui.COBALT, false)) {
                p.skill = (p.skill + 1) % 3;
            }
            x += bw + 8;
        }
        if (own || !button("KICK", x, y, bw, BAR, Ui.RED, false)) {
            return;
        }
        if (p.bot) {
            kick(s, p);
            // The next bot is up, from the bigger side: more taps thin them out evenly.
            int side = s.count(0) >= s.count(1) ? 0 : 1;
            for (Seat o : s.seats) {
                if (o.bot && (picked < 0 || o.team == side)) {
                    picked = o.id;
                }
            }
        } else {
            Seat them = p;
            app.question.ask(
                    "KICK " + p.name + "?",
                    "They leave the lobby. They can join again if they want to.",
                    "KICK",
                    () -> kick(s, them));
        }
    }

    /** Takes a bot out, or sends a person away. The question has been asked by now. */
    private void kick(MatchSetup s, Seat p) {
        if (app.net.host != null) {
            app.net.host.kick(p);
        } else {
            s.seats.remove(p);
        }
        picked = -1;
    }
}
