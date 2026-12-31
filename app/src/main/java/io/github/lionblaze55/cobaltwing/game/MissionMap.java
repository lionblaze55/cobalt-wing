package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.content.PaintJob;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.game.Touches.Touch;
import io.github.lionblaze55.cobaltwing.render.Planets;
import io.github.lionblaze55.cobaltwing.render.Ui;
import io.github.lionblaze55.cobaltwing.sound.Sound;

/** The mission map: a star chart you drag around, with every mission open from the start. */
final class MissionMap extends Part {
    private static final float[][] WORLDS = {
        {300, 190, 62, Planets.EARTH},
        {760, 420, 26, Planets.MOON},
        {1140, 140, 40, Planets.MARS},
        {1720, 172, 42, Planets.SATURN},
        {2060, 405, 50, Planets.VIOLET},
        {2400, 160, 46, Planets.HOLLOW},
        {2730, 385, 44, Planets.TITAN}
    };
    /** How long the map is. */
    private static final float MAP_W = 2860;
    /** How far it is dragged, how far this finger has moved it, and where the finger was last. */
    private float mapX, mapMoved, mapLastX, mapLastY;

    private int mapTouch = -1;
    /** False makes it open at the next mission again. */
    boolean mapPlaced;

    MissionMap(App a) {
        super(a);
    }

    private static float nodeX(int i) {
        return 170 + i * 140;
    }

    /**
     * The map scrolls sideways only. Every mission sits between the title bar and the bottom line, so none can slide
     * under the back button.
     */
    private static float mapY(float y) {
        return 203 + (y - 280) * .68f;
    }

    static float nodeY(int i) {
        return mapY(280 + 150 * (float) Math.sin(i * 1.25f + .5f));
    }

    static String missionLabel(int i) {
        return i == 0 ? "PRACTICE" : i < Mission.FIRST ? "TUTORIAL" : "MISSION " + (i - Mission.FIRST + 1);
    }

    /** The map of the campaign: drag it along, tap a mission to read its briefing. */
    void campaign(boolean back) {
        if (!mapPlaced) { // Open on the first mission without a medal.
            int next = 1;
            while (next < prefs.medals.length - 1 && prefs.medals[next] > 0) {
                next++;
            }
            mapX = nodeX(next) - ui.w / 2;
            mapPlaced = true;
            mapTouch = -1;
        }
        Touch tap = drag();
        mapX = V3.clamp(mapX, 0, Math.max(0, MAP_W - ui.w));
        worlds();
        for (int i = 2; i + 1 < Mission.ALL.length; i++) {
            ui.line(nodeX(i) - mapX, nodeY(i), nodeX(i + 1) - mapX, nodeY(i + 1), 1, Ui.COBALT, .35f);
        }
        for (int i = 0; i < Mission.ALL.length; i++) {
            node(i, tap);
        }
        if (header("SELECT MISSION", back, App.Screen.TITLE)) {
            mapPlaced = false;
        }
        headerNote("MEDAL POINTS " + PaintJob.medalPoints(prefs.medals) + "/" + PaintJob.MOST_POINTS, Ui.AMBER);
        ui.text("DRAG TO EXPLORE", ui.w - edge(), ui.h - 18, 7, Ui.COBALT, 1, 2);
    }

    /** Moves the map with the finger. Returns that finger when it lifts without having moved much: a tap. */
    private Touch drag() {
        boolean held = false;
        for (Touch t : touches) {
            held |= t.id == mapTouch;
        }
        if (!held) {
            mapTouch = -1;
        }
        Touch tap = null;
        for (Touch t : touches) {
            if (t.fresh && t.y > 46 && mapTouch < 0) {
                mapTouch = t.id;
                mapMoved = 0;
                mapLastX = t.x;
                mapLastY = t.y;
            }
            if (t.id != mapTouch) {
                continue;
            }
            float dx = t.x - mapLastX, dy = t.y - mapLastY;
            mapX -= dx;
            mapMoved += Math.abs(dx) + Math.abs(dy);
            mapLastX = t.x;
            mapLastY = t.y;
            if (t.released) {
                mapTouch = -1;
                if (mapMoved < 10 && !t.taken) {
                    tap = t;
                }
            }
        }
        return tap;
    }

    /** The planets along the route. They have a shader of their own, so what was drawn before has to go out first. */
    private void worlds() {
        ui.end();
        scene.planets.newFrame();
        for (float[] p : WORLDS) {
            float x = p[0] - mapX, r = p[2];
            if (x > -r * 3 && x < ui.w + r * 3) {
                scene.planets.drawIcon(ui, (int) p[3], x, mapY(p[1]), r, 1);
            }
        }
        ui.begin();
    }

    /** One mission: its label, its name on a plate, and the medal. */
    private void node(int i, Touch tap) {
        String name = Mission.ALL[i].name;
        float w = Math.max(118, Ui.textW(name, 9) + 34), h = 26, x = nodeX(i) - mapX - w / 2, y = nodeY(i) - h / 2;
        if (x > ui.w || x + w < 0) {
            return;
        }
        boolean press = mapTouch >= 0 && mapMoved < 10 && inside(mapLastX, mapLastY, x, y, w, h);
        ui.text(missionLabel(i), x + w / 2, y - 10, 6.5f, i < Mission.FIRST ? Ui.GREEN : Ui.DIM, 1, 1);
        ui.plate(x, y, w, h, 7, press ? Ui.PRESSED : Ui.PANEL, .9f);
        ui.plateLine(x, y, w, h, 7, 1, Ui.COBALT, press ? 1 : .75f);
        ui.text(name, x + w / 2, y + h / 2 - 4.5f, 9, Ui.INK, 1, 1);
        if (prefs.medals[i] > 0) {
            ui.disc(x + w - 4, y + 2, 5, medalColor(prefs.medals[i]), 1);
        }
        if (tap != null && inside(tap.x, tap.y, x, y, w, h)) {
            synth.play(Sound.CLICK, TAP_VOL);
            app.missionIdx = i;
            app.screen = App.Screen.BRIEFING;
        }
    }

    private static boolean inside(float px, float py, float x, float y, float w, float h) {
        return px >= x && px <= x + w && py >= y && py <= y + h;
    }
}
