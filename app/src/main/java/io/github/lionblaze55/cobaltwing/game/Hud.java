package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Duel;
import io.github.lionblaze55.cobaltwing.core.Hill;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.render.Ui;
import java.util.ArrayList;
import java.util.Locale;

/** The flight display. */
final class Hud extends Part {
    final Comms comms = new Comms(app);
    final Crosshair crosshair = new Crosshair(app);
    final KillBanner killBanner = new KillBanner(app);
    final Awards awards = new Awards(app);
    final Markers markers = new Markers(app);
    final Radar radar = new Radar(app);
    final Gauges gauges = new Gauges(app);
    final UpgradeCards cards = new UpgradeCards(app);
    final ZoneWarning zone = new ZoneWarning(app);

    // The short message in the middle, and the seconds left of it.
    private String statusLine = "";
    float statusT;
    // Who shot down whom, as pairs of names, and the seconds left of each line.
    final ArrayList<String[]> feed = new ArrayList<>();
    final ArrayList<Float> feedT = new ArrayList<>();
    /** Where the next notice goes. Each one moves it down. */
    float noticeY;

    Hud(App a) {
        super(a);
    }

    @Override
    void begin() {
        feed.clear();
        feedT.clear();
        statusT = 0;
    }

    // ---- The whole of it ----

    /** Draws the whole display. The order matters: later things cover earlier ones. */
    void draw(float dt) {
        if (!me.alive) {
            deadOverlay();
        }
        hurtGlow(dt);
        ui.outline = world.env.ground ? .75f : 0; // Titan's sky is bright orange.
        noticeY = world.survival.perkOpen(me) ? UpgradeCards.TOP + UpgradeCards.HEIGHT + 10 : 70;
        markers.targets();
        markers.arrows();
        if (me.alive) {
            crosshair.draw(dt);
        }
        if (app.coach.on()) {
            noticeY = app.coach.draw(dt) + 10;
        }
        radar.draw();
        objectiveBar();
        topInfo(dt);
        zone.draw();
        markers.hill();
        float edge = ui.outline;
        ui.outline = 0; // These have plates of their own.
        killBanner.draw(dt);
        gauges.draw();
        if (!app.coach.on()) {
            comms.draw(dt);
        }
        cards.draw();
        awards.draw(dt);
        ui.outline = edge;
        lockWarning();
        ui.outline = 0;
    }

    // ---- Lines of text ----

    void status(String s) {
        status(s, 3);
    }

    void status(String s, float seconds) {
        statusLine = s;
        statusT = seconds;
    }

    /** A line of news under the score. Several at once stack up instead of printing over each other. */
    void notice(String s, float size, int color, float alpha) {
        ui.text(s, ui.w / 2, noticeY, size, color, alpha, 1);
        noticeY += size + 5;
    }

    /** A line at the side about who shot down whom. */
    void addToFeed(String killer, String victim) {
        feed.add(new String[] {killer, victim});
        feedT.add(4f);
        if (feed.size() > 3) {
            feed.remove(0);
            feedT.remove(0);
        }
    }

    /** Bottom center: the thing this mission is about, and how much of it is left. */
    private void objectiveBar() {
        Body cap = world.dreadnought.hull();
        if (world.mission == null && (cap == null || !cap.alive)) {
            return;
        }
        int obj = world.mission == null ? Mission.CAPITAL : world.mission.objective;
        float hp = 0, max = 0;
        String label = null;
        int color = Ui.COBALT;
        if (obj == Mission.CAPITAL && cap != null && cap.alive) {
            int engines = 0;
            for (Body b : world.bodies) {
                if (b.parent == cap.id && b.kind == Body.ENGINE && b.alive) {
                    engines++;
                }
            }
            label = cap.dyingT >= 0 ? "GET CLEAR" : engines > 0 ? "ENGINES " + engines + " LEFT" : "REACTOR";
            color = Ui.AMBER;
            for (Body b : world.bodies) {
                if (b.parent == cap.id && b.kind == (engines > 0 ? Body.ENGINE : Body.REACTOR)) {
                    max += b.maxHp;
                    if (b.alive) {
                        hp += Math.min(b.hp, b.maxHp);
                    }
                }
            }
        }
        for (Body b : world.bodies) {
            boolean counts = false;
            if (obj == Mission.DEFEND && b.kind == Body.TRANSPORT) {
                counts = true;
                label = "CONVOY";
            } else if (obj == Mission.DESTROY && (b.kind == Body.GENERATOR || b.kind == Body.FRIGATE)) {
                counts = true;
                label = "TARGETS";
                color = Ui.AMBER;
            } else if (obj == Mission.CORE_RUN && b.kind == Body.CORE) {
                counts = !b.guarded;
                label = b.guarded ? "TURRETS " + world.coreTurrets() + " LEFT" : "CITADEL CORE";
                color = Ui.AMBER;
            } else if (obj == Mission.CORE_RUN && b.kind == Body.TURRET && world.escapeT < 0) {
                counts = world.coreTurrets() > 0;
            }
            if (counts) {
                max += b.maxHp;
                if (b.alive) {
                    hp += b.hp;
                }
            }
        }
        if (max <= 0 || label == null) {
            return;
        }
        float W = ui.w, H = ui.h, bw = 132;
        // Over the dash, it needs a backing.
        if (prefs.view == 1) {
            ui.plate(W / 2 - bw / 2 - 10, H - 42, bw + 20, 26, 6, Ui.BOX, .75f);
        }
        ui.text(label, W / 2, H - 37, 8, color, 1, 1);
        ui.rect(W / 2 - bw / 2, H - 23, bw, 3, Ui.TRACK, .85f);
        ui.rect(W / 2 - bw / 2, H - 23, bw * Math.min(1, hp / max), 3, color, 1);
    }

    /** The line at the top: score, time, and what is left to do. */
    private void topInfo(float dt) {
        float W = ui.w;
        World w = world;
        String line;
        if (w.cfg.mode == World.MODE_TDM) {
            line = "BLUE " + w.score[0] + "   RED " + w.score[1] + "   " + clock(w.timeLeft);
        } else if (w.cfg.mode == World.MODE_CTF) {
            line = "BLUE " + w.score[0] + "/3   RED " + w.score[1] + "/3   " + clock(w.timeLeft);
        } else if (w.cfg.mode == World.MODE_KOTH) {
            line = "BLUE " + w.score[0] + "   RED " + w.score[1] + "   FIRST TO " + Hill.LIMIT + "   "
                    + clock(w.timeLeft);
        } else if (w.cfg.mode == World.MODE_DUEL) {
            line = "BLUE " + w.score[0] + "   RED " + w.score[1] + "   FIRST TO " + Duel.ROUNDS_TO_WIN + "   "
                    + clock(w.timeLeft);
        } else if (w.cfg.mode == World.MODE_SURVIVAL) {
            line = "WAVE " + w.wave + "   ENEMIES " + w.enemiesAlive() + "   KILLS " + w.score[0] + "   SHIPS "
                    + w.shipsLeft();
        } else {
            line = w.objectiveText.toUpperCase(Locale.ROOT);
            if (w.escapeT >= 0) {
                line = "ESCAPE " + (int) Math.ceil(w.escapeT) + "S   " + (int) Math.max(0, 1000 - me.pos.len()) + "M";
            } else if (me.lives > 0) {
                line += "   SHIPS " + me.lives;
            }
        }
        if (!app.coach.on()) {
            ui.text(line, W / 2, 56, 7, w.escapeT >= 0 ? Ui.RED : Ui.INK, .9f, 1);
        }
        if (statusT > 0) {
            statusT -= dt;
            notice(statusLine, 9, Ui.AMBER, Math.min(1, statusT));
        }
        for (int i = feed.size() - 1; i >= 0; i--) {
            feedT.set(i, feedT.get(i) - dt);
            if (feedT.get(i) <= 0) {
                feed.remove(i);
                feedT.remove(i);
            }
        }
        if (!world.survival.perkOpen(me)) {
            for (int i = 0; i < feed.size(); i++) { // The upgrades need the room.
                String[] f = feed.get(i);
                ui.text(f[0] + " > " + f[1], 10, 92 + i * 10, 6.5f, f[0].equals(me.name) ? Ui.GREEN : Ui.DIM, 1, 0);
            }
        }
    }

    // ---- Trouble ----

    /** The edges of the screen flash red when you are hit. */
    private void hurtGlow(float dt) {
        float W = ui.w, H = ui.h;
        app.sounds.hurtFlash = Math.max(0, app.sounds.hurtFlash - dt * 2.5f);
        if (app.sounds.hurtFlash > 0) {
            ui.gradH(0, 0, 70, H, Ui.RED, app.sounds.hurtFlash * .45f, 0);
            ui.gradH(W - 70, 0, 70, H, Ui.RED, 0, app.sounds.hurtFlash * .45f);
            ui.gradV(0, 0, W, 50, Ui.RED, app.sounds.hurtFlash * .35f, 0);
            ui.gradV(0, H - 50, W, 50, Ui.RED, 0, app.sounds.hurtFlash * .35f);
        }
    }

    /** Warns of missiles, and of anyone who is about to have a lock. */
    private void lockWarning() {
        float W = ui.w, H = ui.h;
        if (app.sounds.missileWarn > 0 && ((int) (app.time * 6)) % 2 == 0) {
            ui.text("MISSILE", W / 2, H * .68f, 15, Ui.RED, 1, 1);
        }
        // How close they are to a lock, before there is a missile to run from. Under the ship, not on it.
        if (app.sounds.missileWarn <= 0 && app.sounds.locker != null) {
            boolean full = app.sounds.lockerT >= 1;
            int c = full ? Ui.RED : Ui.AMBER;
            float y = prefs.view == 1 ? H * .69f : H * .775f, half = 34;
            ui.plate(W / 2 - 58, y - 5, 116, 25, 6, Ui.BOX, .6f);
            if (!full || (app.time * 3) % 1 < .75f) {
                ui.text(full ? "LOCKED ON YOU" : "ENEMY LOCKING", W / 2, y, 9, c, 1, 1);
            }
            ui.rect(W / 2 - half, y + 13, half * 2, 2, Ui.TRACK, .85f);
            ui.rect(W / 2 - half * app.sounds.lockerT, y + 13, half * 2 * app.sounds.lockerT, 2, c, 1);
        }
    }

    /** While you wait for your next ship. */
    private void deadOverlay() {
        float W = ui.w, H = ui.h;
        ui.rect(0, 0, W, H, 0x180000, .35f);
        // Below the upgrades, which can still be picked.
        float y = world.survival.perkOpen(me) ? UpgradeCards.TOP + UpgradeCards.HEIGHT + 34 : H * .38f;
        ui.text("SHIP DESTROYED", W / 2, y, 16, Ui.RED, 1, 1);
        if (me.lives != 0 && me.respawnT > 0) {
            ui.text("BACK IN " + (int) Math.ceil(me.respawnT), W / 2, y + 26, 10, Ui.INK, 1, 1);
        } else if (world.cfg.mode == World.MODE_DUEL) {
            ui.text("NEXT ROUND SOON", W / 2, y + 26, 9, Ui.INK, 1, 1);
        }
    }
}
