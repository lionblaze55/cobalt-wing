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
    MissionMap(App a) {
        super(a);
    }

    private static final float[][] WORLDS = {
        {300, 190, 62, Planets.EARTH},
        {760, 420, 26, Planets.MOON},
        {1140, 140, 40, Planets.MARS},
        {1720, 172, 42, Planets.SATURN},
        {2060, 405, 50, Planets.VIOLET},
        {2400, 160, 46, Planets.HOLLOW},
        {2730, 385, 44, Planets.TITAN}
    };
    private static final float MAP_W = 2860;
    private float mapX, mapMoved, mapLastX, mapLastY;
    private int mapTouch = -1;
    boolean mapPlaced;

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

    void campaign(boolean back) {
        float W = ui.w, H = ui.h;
        if (!mapPlaced) { // Open on the first mission without a medal.
            int next = 1;
            while (next < prefs.medals.length - 1 && prefs.medals[next] > 0) {
                next++;
            }
            mapX = nodeX(next) - W / 2;
            mapPlaced = true;
            mapTouch = -1;
        }
        float tapX = -1, tapY = -1;
        boolean held = false;
        for (Touch t : touches) {
            held |= t.id == mapTouch;
        }
        if (!held) {
            mapTouch = -1;
        }
        for (Touch t : touches) {
            if (t.fresh && t.y > 46 && mapTouch < 0) {
                mapTouch = t.id;
                mapMoved = 0;
                mapLastX = t.x;
                mapLastY = t.y;
            }
            if (t.id == mapTouch) {
                float dx = t.x - mapLastX, dy = t.y - mapLastY;
                mapX -= dx;
                mapMoved += Math.abs(dx) + Math.abs(dy);
                mapLastX = t.x;
                mapLastY = t.y;
                if (t.released) {
                    mapTouch = -1;
                    if (mapMoved < 10 && !t.taken) {
                        tapX = t.x;
                        tapY = t.y;
                    }
                }
            }
        }
        mapX = V3.clamp(mapX, 0, Math.max(0, MAP_W - W));
        // Worlds along the route, drawn behind the nodes: x, y, radius and which.
        ui.end();
        scene.planets.newFrame();
        for (float[] p : WORLDS) {
            if (p[0] - mapX > -p[2] * 3 && p[0] - mapX < W + p[2] * 3) {
                scene.planets.drawIcon(ui, (int) p[3], p[0] - mapX, mapY(p[1]), p[2], 1);
            }
        }
        ui.begin();
        for (int i = 2; i + 1 < Mission.ALL.length; i++) {
            ui.line(nodeX(i) - mapX, nodeY(i), nodeX(i + 1) - mapX, nodeY(i + 1), 1, Ui.COBALT, .35f);
        }
        for (int i = 0; i < Mission.ALL.length; i++) {
            String name = Mission.ALL[i].name;
            float w = Math.max(118, Ui.textW(name, 9) + 34), h = 26, x = nodeX(i) - mapX - w / 2, y = nodeY(i) - h / 2;
            if (x > W || x + w < 0) {
                continue;
            }
            boolean press = mapTouch >= 0
                    && mapMoved < 10
                    && mapLastX >= x
                    && mapLastX <= x + w
                    && mapLastY >= y
                    && mapLastY <= y + h;
            ui.text(missionLabel(i), x + w / 2, y - 10, 6.5f, i < Mission.FIRST ? Ui.GREEN : Ui.DIM, 1, 1);
            ui.plate(x, y, w, h, 7, press ? Ui.PRESSED : Ui.PANEL, .9f);
            ui.plateLine(x, y, w, h, 7, 1, Ui.COBALT, press ? 1 : .75f);
            ui.text(name, x + w / 2, y + h / 2 - 4.5f, 9, Ui.INK, 1, 1);
            if (prefs.medals[i] > 0) {
                ui.disc(x + w - 4, y + 2, 5, medalColor(prefs.medals[i]), 1);
            }
            if (tapX >= x && tapX <= x + w && tapY >= y && tapY <= y + h) {
                synth.play(Sound.CLICK, TAP_VOL);
                app.missionIdx = i;
                app.screen = App.Screen.BRIEFING;
            }
        }
        if (header("SELECT MISSION", back, App.Screen.TITLE)) {
            mapPlaced = false;
        }
        headerNote("MEDAL POINTS " + PaintJob.medalPoints(prefs.medals) + "/" + PaintJob.MOST_POINTS, Ui.AMBER);
        ui.text("DRAG TO EXPLORE", W - edge(), H - 18, 7, Ui.COBALT, 1, 2);
    }
}
