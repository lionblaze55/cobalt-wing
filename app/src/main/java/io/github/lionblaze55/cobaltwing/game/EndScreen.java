package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.content.PaintJob;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.core.Daily;
import io.github.lionblaze55.cobaltwing.core.Remark;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.game.Touches.Touch;
import io.github.lionblaze55.cobaltwing.net.Host;
import io.github.lionblaze55.cobaltwing.render.Ui;
import java.util.ArrayList;

/** The score sheet after a match. */
final class EndScreen extends Part {
    // How it ended. The medal is 0 for none up to 3 for gold.
    int resultMedal;
    boolean resultWon;
    private boolean newBest, drawn;
    /** Seconds the screen has been up. */
    private float resultT;
    /** The paint job that was just earned, or nothing. */
    private String newPaint = "";
    /** How long the match took. */
    float endTime;

    EndScreen(App a) {
        super(a);
    }

    // ---- When a match ends ----

    /** Works out who won, hands out medals, paint and awards, and opens the score sheet. */
    void endMatch() {
        if (app.net.client == null) {
            Remark.giveAll(world);
        }
        app.screen = App.Screen.RESULT;
        app.settings.pauseSettings = false;
        resultT = 0;
        newPaint = "";
        save(); // Keeps the kill count.
        synth.engineLevel = 0;
        drawn = world.state == World.DRAW;
        resultWon = !drawn && (world.state == World.TEAM0_WON) == (me.team == 0);
        newBest = false;
        if (world.cfg.mode == World.MODE_SURVIVAL) {
            resultWon = false;
            newBest = recordWave();
        }
        if (app.menus.inDaily) {
            resultMedal = 0;
            long day = app.menus.patrol.day;
            app.menus.dailyScore = Daily.score(world, me, resultWon);
            if (prefs.dailyDay != day) {
                prefs.dailyStreak = prefs.dailyDay == day - 1 ? prefs.dailyStreak + 1 : 1;
                prefs.dailyDay = day;
                prefs.dailyBest = -1;
            }
            app.menus.dailyRecord = app.menus.dailyScore > prefs.dailyBest;
            prefs.dailyBest = Math.max(prefs.dailyBest, app.menus.dailyScore);
            save();
            return;
        }
        if (world.mission != null && resultWon) {
            int m = 1;
            if (app.cams.endDeaths == 0) {
                m = 2;
            }
            if (app.cams.endDeaths == 0 && app.cams.endHull > me.st.hull * .5f && world.cfg.difficulty > 0) {
                m = 3;
            }
            if (world.school != null && world.school.skipped) {
                m = 1;
            }
            resultMedal = m;
            int before = PaintJob.medalPoints(prefs.medals);
            prefs.medals[app.missionIdx] = Math.max(prefs.medals[app.missionIdx], m);
            int after = PaintJob.medalPoints(prefs.medals);
            for (PaintJob p : PaintJob.ALL) {
                if (p.points() > before && p.points() <= after) {
                    newPaint = p.name();
                }
            }
            if (app.missionIdx >= Mission.FIRST) {
                app.hud.awards.unlock(6, "FIRST MISSION COMPLETE");
            }
            boolean all = true;
            for (int i = Mission.FIRST; i < prefs.medals.length; i++) {
                if (prefs.medals[i] == 0) {
                    all = false;
                }
            }
            if (all) {
                app.hud.awards.unlock(7, "CAMPAIGN COMPLETE");
            }
            save();
        } else {
            resultMedal = 0;
        }
    }

    /** Keeps the furthest wave, however the run ended. */
    boolean recordWave() {
        if (world == null || world.cfg.mode != World.MODE_SURVIVAL || world.wave <= prefs.bestWave) {
            return false;
        }
        boolean had = prefs.bestWave > 0;
        prefs.bestWave = world.wave;
        save();
        return had;
    }

    // ---- The screen ----

    void frameResult(float dt, boolean back) {
        resultT += dt;
        // Thumbs are still flying: don't let them press anything yet.
        if (resultT < .45f) {
            back = false;
            for (Touch t : touches) {
                t.taken = true;
            }
        }
        if (!app.net.tendMatch(dt, app.net.idleInput)) {
            return;
        }
        scene.particles.step(dt);
        // Keep the battle moving behind the score sheet.
        if (app.net.client == null) {
            app.acc += dt;
            int n = 0;
            while (app.acc >= World.DT && n++ < 6) {
                app.smoother.rememberShips(world);
                world.step();
                app.acc -= World.DT;
            }
            if (n > 6) {
                app.acc = 0;
            }
        }
        scene.consumeEvents(world, me.id);
        app.smoother.blendIn(world, app.net.client == null ? 1 - V3.clamp(app.acc / World.DT, 0, 1) : 0);
        V3 orbit =
                me.pos.plus(new V3((float) Math.sin(app.time * .25f) * 70, 26, (float) Math.cos(app.time * .25f) * 70));
        scene.camera.lookAt(orbit, me.pos);
        scene.drawBackdrop(world.env);
        scene.drawWorld(world);
        scene.drawEffects(world, null);
        app.smoother.blendOut();
        ui.begin();
        int pick = sheet(dt, back);
        ui.end();
        if (pick >= 0) {
            leave(pick);
        }
    }

    /** Draws it all. Returns which of the buttons along the bottom was pressed, or -1. */
    private int sheet(float dt, boolean back) {
        float W = ui.w;
        ui.rect(0, 0, W, ui.h, Ui.SHADE, Math.min(.55f, resultT));
        boolean survival = world.cfg.mode == World.MODE_SURVIVAL, shared = shared();
        Mission m = world.mission;
        ui.text(headline(), W / 2, 14, 18, resultWon || survival ? Ui.GREEN : drawn ? Ui.AMBER : Ui.RED, 1, 1);
        ui.text(scoreLine() + "   " + clock(endTime), W / 2, 42, 9, Ui.INK, 1, 1);
        app.hud.awards.draw(dt);
        float side = m != null && !app.menus.inDaily ? 206 : 0;
        // On long phones it all stays clear of the camera hole, and the numbers stay near the names.
        float wide = Math.min(W - 28, side > 0 ? 720 : 660), left = (W - wide) / 2;
        leaderboard(left, 64, wide - side, barY() - (shared ? 22 : 8) - 64);
        if (side > 0) {
            missionPanel(left + wide - side + 10, 64, side - 10);
        }
        if (app.menus.inDaily) {
            if (button("SHARE", W - edge() - 82, 10, 82, 30, Ui.COBALT, false)) {
                plat.share(app.menus.shareText());
            }
            return buttons(back, "MENU", "FLY AGAIN");
        }
        if (shared) {
            ui.text(voteLine(), W / 2, barY() - 15, 8, Ui.AMBER, 1, 1);
            String away = app.net.host != null ? "BACK TO LOBBY" : "LEAVE";
            return app.net.resultsIn()
                    ? buttons(back, away, app.net.voted() ? "CANCEL VOTE" : "REMATCH")
                    : buttons(back, away);
        }
        return m != null && resultWon && app.missionIdx + 1 < Mission.ALL.length
                ? buttons(back, "MENU", "PLAY AGAIN", "NEXT MISSION")
                : buttons(back, "MENU", "PLAY AGAIN");
    }

    /** The big words at the top. */
    private String headline() {
        if (world.cfg.mode == World.MODE_SURVIVAL) {
            return "WAVE " + world.wave;
        }
        boolean mission = world.mission != null;
        if (resultWon) {
            return mission ? "MISSION COMPLETE" : "VICTORY";
        }
        if (drawn) {
            return "DRAW";
        }
        return mission ? "MISSION FAILED" : "DEFEAT";
    }

    /** The line under the headline, without the time. */
    private String scoreLine() {
        if (app.menus.inDaily) {
            String best = app.menus.dailyRecord ? "YOUR BEST TODAY" : "BEST TODAY: " + prefs.dailyBest;
            return app.menus.dailyScore + " POINTS   " + best;
        }
        if (world.cfg.mode == World.MODE_SURVIVAL) {
            String best = newBest ? "NEW BEST" : "YOUR BEST: WAVE " + prefs.bestWave;
            return best + "   KILLS " + world.score[0];
        }
        return world.mission != null ? world.mission.name : "BLUE " + world.score[0] + "   RED " + world.score[1];
    }

    /** Where the vote stands. */
    private String voteLine() {
        if (!app.net.resultsIn()) {
            return "WAITING FOR THE HOST";
        }
        int all = app.net.voters(), yes = Integer.bitCount(app.net.votes());
        float in = app.net.rematchIn();
        if (in >= 0) {
            return "REMATCH IN " + (int) Math.ceil(in);
        }
        if (all == 1) {
            return "EVERYONE ELSE HAS LEFT";
        }
        return "REMATCH VOTES: " + yes + " OF " + all + ". IT TAKES " + Host.votesNeeded(all) + ".";
    }

    /** Beside the table after a mission: what each medal takes, and what comes next. */
    private void missionPanel(float x, float y, float w) {
        ui.text("MEDALS", x, y, 7.5f, Ui.DIM, 1, 0);
        y = medalList(resultMedal, x, y + 14, w);
        if (!newPaint.isEmpty()) {
            y += ui.wrapped("New paint: " + newPaint + ". Fit it in the Hangar.", x, y, w, 7, Ui.AMBER, 1) + 6;
        }
        y += 4;
        if (!resultWon) {
            ui.text("GOAL", x, y, 7.5f, Ui.DIM, 1, 0);
            ui.wrapped(world.mission.goal + ".", x, y + 12, w, 8, Ui.INK, 1);
        } else if (app.missionIdx + 1 < Mission.ALL.length) {
            Mission n = Mission.ALL[app.missionIdx + 1];
            ui.text("NEXT", x, y, 7.5f, Ui.DIM, 1, 0);
            ui.text(n.name, x, y + 12, 9, Ui.AMBER, 1, 0);
            ui.wrapped(n.goal + ".", x, y + 27, w, 7.5f, Ui.INK, 1);
        } else {
            ui.wrapped("That was the last mission. The Daily Patrol is new every day.", x, y, w, 7.5f, Ui.INK, 1);
        }
    }

    /** The first button leads out, the second to another go, the third to the next mission. */
    private void leave(int pick) {
        boolean again = pick == 1;
        if (app.menus.inDaily) {
            boolean sameDay = app.menus.patrol.day == app.menus.today();
            app.leaveMatch(again ? App.Screen.DAILY : App.Screen.TITLE);
            if (again && sameDay) {
                app.menus.startDaily();
            }
        } else if (world.mission != null) {
            if (again) {
                app.startMission(app.missionIdx);
                return;
            }
            if (pick == 2) {
                app.missionIdx++;
            }
            app.leaveMatch(pick == 2 ? App.Screen.BRIEFING : App.Screen.CAMPAIGN);
        } else if (shared()) {
            if (again) {
                app.net.vote(!app.net.voted());
            } else if (app.net.host == null) {
                app.endToMenu("");
            } else {
                app.net.host.backToLobby();
                app.leaveMatch(App.Screen.LOBBY);
            }
        } else if (again) {
            app.startSkirmish();
        } else {
            app.leaveMatch(App.Screen.SKIRMISH);
        }
    }

    // ---- The leaderboard ----

    /** Everyone in the match, best first, with a remark about each. */
    private void leaderboard(float x, float y, float w, float h) {
        ArrayList<Ship> list = world.standings();
        // From the right: the vote if there is one, what the mode is about, and the rest.
        String goal = switch (world.cfg.mode) {
            case World.MODE_CTF -> "FLAGS";
            case World.MODE_KOTH -> "HILL";
            default -> null;
        };
        float c = w < 470 ? 46 : 58, size = c < 50 ? 6.6f : 7.5f;
        float vote = x + w - 8, goalX = shared() ? vote - 62 : vote, streak = goal != null ? goalX - c : goalX;
        Columns at = new Columns(x, w, streak - 4 * c, streak - 3 * c, streak - 2 * c, streak - c, streak, goalX, vote);
        ui.text("PILOT", x + 26, y, size, Ui.DIM, 1, 0);
        if (at.wide() && h / Math.max(1, list.size()) > 21) {
            ui.text("SHIP", x + 142, y, size, Ui.DIM, 1, 0);
        }
        ui.text("KILLS", at.kills, y, size, Ui.DIM, 1, 2);
        ui.text("LOST", at.lost, y, size, Ui.DIM, 1, 2);
        ui.text("DAMAGE", at.damage, y, size, Ui.DIM, 1, 2);
        ui.text("HITS", at.hits, y, size, Ui.DIM, 1, 2);
        ui.text("STREAK", at.streak, y, size, Ui.DIM, 1, 2);
        if (goal != null) {
            ui.text(goal, at.goal, y, size, Ui.DIM, 1, 2);
        }
        if (shared()) {
            ui.text("REMATCH", at.vote, y, size, Ui.DIM, 1, 2);
        }
        float rh = Math.min(30, (h - 13) / Math.max(1, list.size()));
        for (int i = 0; i < list.size(); i++) {
            pilotRow(i + 1, list.get(i), at, y + 13 + i * rh, rh, goal != null);
        }
    }

    /** The left edge and width of the leaderboard, and where the numbers of each column end. */
    private record Columns(
            float x, float w, float kills, float lost, float damage, float hits, float streak, float goal, float vote) {
        /** Room for more than a name before the numbers start. */
        boolean wide() {
            return kills - x > 240;
        }
    }

    private void pilotRow(int place, Ship s, Columns at, float y, float rh, boolean goals) {
        // Everyone's remark goes under their name, or beside it when the rows get too thin for that.
        boolean under = rh >= 20, told = app.net.resultsIn();
        float x = at.x,
                size = Math.min(9.5f, rh * .64f),
                ty = y + (rh - size) / 2 - .5f,
                ny = under ? y + rh * .14f : ty;
        int team = TEAM_COLOR[s.team], col = s == me ? Ui.AMBER : Ui.INK;
        ui.rect(x, y, at.w, rh - 1.5f, s == me ? Ui.MINE : Ui.PANEL, .72f);
        ui.rect(x, y, 2.5f, rh - 1.5f, team, 1);
        ui.text("" + place, x + 18, ty, size, place == 1 ? Ui.AMBER : Ui.DIM, 1, 2);
        ui.text(s.name, x + 26, ny, size, s == me ? Ui.AMBER : team, 1, 0);
        String remark = Remark.of(world, s);
        if (under) {
            ui.text(remark, x + 26, y + rh * .6f, Math.min(6.8f, rh * .27f), Ui.INK, .75f, 0);
            if (at.wide()) {
                ui.text(ShipClass.ALL[s.loadout.ship].name, x + 142, ny, size * .85f, Ui.DIM, 1, 0);
            }
        } else if (at.wide()) {
            ui.text(remark, x + 116, ty, Math.min(6, size * .8f), Ui.INK, .75f, 0);
        }
        // A guest hears about all but the first two from the host, a moment after the end.
        String hits = s.shots > 0 ? Math.min(100, Math.round(100f * s.hits / s.shots)) + "%" : "-";
        ui.text("" + s.kills, at.kills, ty, size, col, 1, 2);
        ui.text("" + s.deaths, at.lost, ty, size, col, 1, 2);
        ui.text(told ? "" + Math.round(s.dealt) : "-", at.damage, ty, size, col, 1, 2);
        ui.text(told ? hits : "-", at.hits, ty, size, col, 1, 2);
        ui.text(told ? "" + s.bestStreak : "-", at.streak, ty, size, col, 1, 2);
        if (goals) {
            String n = world.cfg.mode == World.MODE_KOTH ? clock(s.goals) : "" + (int) s.goals;
            ui.text(told ? n : "-", at.goal, ty, size, col, 1, 2);
        }
        if (shared() && !(app.net.host != null ? s.bot : app.net.client.lobby.roster.get(s.id).bot)) {
            boolean yes = (app.net.votes() >> s.id & 1) != 0;
            ui.text(yes ? "YES" : "-", at.vote, ty, size, yes ? Ui.GREEN : Ui.DIM, 1, 2);
        }
    }
}
