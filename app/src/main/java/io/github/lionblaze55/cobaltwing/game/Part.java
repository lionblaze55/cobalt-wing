package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Difficulty;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.game.Touches.Touch;
import io.github.lionblaze55.cobaltwing.render.Scene;
import io.github.lionblaze55.cobaltwing.render.Ui;
import io.github.lionblaze55.cobaltwing.sound.Sound;
import io.github.lionblaze55.cobaltwing.sound.Synth;
import java.util.ArrayList;

/**
 * What every part of the game shares: the match, the drawing tools, the settings, and the buttons and rows that menus
 * are made of.
 */
abstract class Part {
    /** The whole game, what it needs from Android, the sound, the save, and the fingers on the screen. */
    final App app;

    final Platform plat;
    public final Synth synth;
    public final Prefs prefs;
    final ArrayList<Touch> touches;
    /** Drawing tools, made anew whenever Android gives the game a new surface. */
    Ui ui;

    Scene scene;
    /** The match being played and the player's ship in it, or null. Only App.match changes them. */
    World world;

    Ship me;

    /**
     * How loud the two menu sounds play. They are heard more than any other sound, so they stay well under the rest.
     */
    static final float TAP_VOL = .3f, CONFIRM_VOL = .38f;

    /** The height of a row in a list and the gap under it, and of the buttons along the bottom and where they start. */
    static final float ROW = 36, STEP = ROW + 5, BAR = 44;

    /** The finger that drags a slider, or -1. */
    int sliderTouch = -1;

    /** A row was tapped, and the setting it stands for has to be saved once it is changed. */
    boolean dirty;

    private static final String[] MEDALS = {"BRONZE", "SILVER", "GOLD"},
            MEDAL_FOR = {"Complete the mission.", "Lose no ships.", "Also keep half your hull, on Pilot or Ace."};

    /** By team. */
    static final int[] TEAM_COLOR = {0xA0C8FF, 0xFF9A90};

    static final String[] TEAM_NAME = {"BLUE", "RED"};

    Part(App a) {
        app = a;
        plat = a.plat;
        synth = a.synth;
        prefs = a.prefs;
        touches = a.touches;
        app.parts.add(this);
    }

    /** For App itself, which everything else hangs off. */
    Part(Platform p) {
        app = (App) this;
        plat = p;
        synth = new Synth();
        prefs = new Prefs();
        touches = new ArrayList<>();
    }

    // ---- What every part can do ----

    /** A match has started: forget the last one. */
    void begin() {}

    void save() {
        plat.writeSave(prefs.write());
    }

    void saveIfDirty() {
        if (dirty) {
            dirty = false;
            save();
        }
    }

    /** Vibrates, if the setting is on. */
    void buzz(int ms) {
        if (prefs.vibration) {
            plat.vibrate(ms);
        }
    }

    /** Playing with other phones, where nobody can stop the clock. */
    boolean shared() {
        return app.net.host != null || app.net.client != null;
    }

    boolean tilting() {
        return prefs.control == Prefs.CTRL_TILT && plat.tilt() != null;
    }

    // ---- Touch ----

    boolean tappedIn(float x, float y, float w, float h) {
        return tappedIn(x, y, w, h, false);
    }

    /** primary: this starts something, so it gets the two-note sound in place of the tap. */
    boolean tappedIn(float x, float y, float w, float h, boolean primary) {
        for (Touch t : touches) {
            if (t.released
                    && !t.taken
                    && t.x >= x
                    && t.x <= x + w
                    && t.y >= y
                    && t.y <= y + h
                    && t.sx >= x - 8
                    && t.sx <= x + w + 8
                    && t.sy >= y - 8
                    && t.sy <= y + h + 8) {
                t.taken = true;
                if (primary) {
                    synth.play(Sound.CONFIRM, CONFIRM_VOL);
                } else {
                    synth.play(Sound.CLICK, TAP_VOL);
                }
                return true;
            }
        }
        return false;
    }

    /** Whether a finger is on it right now, to light it up. */
    boolean hovering(float x, float y, float w, float h) {
        for (Touch t : touches) {
            if (t.down && t.x >= x && t.x <= x + w && t.y >= y && t.y <= y + h) {
                return true;
            }
        }
        return false;
    }

    // ---- Where things go ----

    /** How far menus stay from the sides. Long phones have a camera hole there. */
    float edge() {
        return ui.w > 700 ? 34 : 14;
    }

    float barY() {
        return ui.h - BAR - 10;
    }

    // ---- The top of a screen ----

    /** The top of every menu: its name and a way back, which Android's back button also takes. True if it was taken. */
    boolean header(String title, boolean back, App.Screen backTo) {
        ui.gradV(0, 0, ui.w, 46, 0x000000, .75f, 0);
        ui.text(title, edge() + 48, 15, 15, Ui.INK, 1, 0);
        ui.gradH(edge() + 48, 37, 220, 1, Ui.COBALT, .9f, 0);
        drawButton("<", edge() - 2, 9, 38, 30, Ui.COBALT, false, hovering(0, 0, edge() + 44, 46));
        // The whole corner answers, so a thumb at the edge of a cased phone finds it.
        if (!tappedIn(0, 0, edge() + 44, 46) && !back) {
            return false;
        }
        save();
        app.screen = backTo;
        return true;
    }

    /** A few words at the other end of it. */
    void headerNote(String s, int color) {
        ui.text(s, ui.w - edge(), 19, 7.5f, color, 1, 2);
    }

    // ---- Buttons and rows ----

    /** Flat button with two cut corners. Primary buttons are filled with their color. */
    boolean button(String label, float x, float y, float w, float h, int color, boolean primary) {
        drawButton(label, x, y, w, h, color, primary, hovering(x, y, w, h));
        return tappedIn(x, y, w, h, primary);
    }

    /** A button that is grayed out when there is nothing for it to do. */
    boolean buttonIf(boolean can, String label, float x, float y, float w, float h) {
        if (can) {
            return button(label, x, y, w, h, Ui.COBALT, false);
        }
        ui.plateLine(x, y, w, h, 8, 1, Ui.DIM, .35f);
        ui.textT(label, x + w / 2, y + h / 2 - h * .16f, h * .32f, Ui.DIM, .6f, 1, 1);
        return false;
    }

    /**
     * The buttons along the bottom. The last one is the way on, the first the way out, which Android's back button also
     * takes.
     */
    int buttons(boolean back, String... names) {
        float gap = 8,
                w = Math.min(170, (ui.w - 24 - gap * (names.length - 1)) / names.length),
                x = ui.w / 2 - (w * names.length + gap * (names.length - 1)) / 2;
        int hit = back ? 0 : -1;
        for (int i = 0; i < names.length; i++) {
            boolean on = i == names.length - 1 && names.length > 1 && !names[i].startsWith("CANCEL");
            if (button(names[i], x + i * (w + gap), barY(), w, BAR, on ? Ui.AMBER : Ui.COBALT, on)) {
                hit = i;
            }
        }
        return hit;
    }

    /** Draws a button without asking whether it was tapped. */
    void drawButton(String label, float x, float y, float w, float h, int color, boolean primary, boolean press) {
        float c = Math.min(8, h * .28f);
        if (primary) {
            ui.plate(x, y, w, h, c, press ? Ui.mix(color, 0xFFFFFF, .3f) : color, .94f);
        } else {
            ui.plate(x, y, w, h, c, press ? Ui.PRESSED : Ui.PANEL, press ? .95f : .8f);
            ui.plateLine(x, y, w, h, c, 1, color, press ? 1 : .7f);
        }
        float size = Math.min(Math.min(h * .32f, 20), Math.max(7, Ui.fit(label, 99, w - 16)));
        // Dark lettering on the filled buttons: it reads better than white on blue or amber.
        ui.textT(label, x + w / 2, y + h / 2 - size / 2, size, primary ? 0x041226 : Ui.INK, 1, 1, primary ? 1.25f : 1);
    }

    /** Label on the left, current value on the right. */
    boolean row(String label, String value, float x, float y, float w, float h) {
        rowBack(x, y, w, h, hovering(x, y, w, h), Ui.COBALT);
        ui.text(label, x + 11, y + h / 2 - 4, 8, Ui.DIM, 1, 0);
        // A long value shrinks before it runs into its label.
        float vs = Ui.fit(value, 10, w - 41 - Ui.textW(label, 8));
        ui.text(value, x + w - 20, y + h / 2 - vs / 2, vs, Ui.INK, 1, 2);
        ui.line(x + w - 13, y + h / 2 - 4, x + w - 9, y + h / 2, 1.2f, Ui.COBALT, 1);
        ui.line(x + w - 9, y + h / 2, x + w - 13, y + h / 2 + 4, 1.2f, Ui.COBALT, 1);
        return tappedIn(x, y, w, h);
    }

    /** What every row in a list lies on: a dark strip with a line under it and a colored edge on the left. */
    void rowBack(float x, float y, float w, float h, boolean press, int edge) {
        ui.rect(x, y, w, h, press ? Ui.PRESSED : Ui.PANEL, press ? .9f : .62f);
        ui.rect(x, y + h - 1, w, 1, Ui.COBALT, press ? 1 : .4f);
        ui.rect(x, y, 2, h, edge, .9f);
    }

    /** Draggable slider. Returns the new value, and saves when the finger lifts. */
    float slider(String label, String value, float v, float min, float max, float x, float y, float w, float h) {
        rowBack(x, y, w, h, false, Ui.COBALT);
        ui.text(label, x + 11, y + 7, 8, Ui.DIM, 1, 0);
        ui.text(value, x + w - 9, y + 6, 10, Ui.INK, 1, 2);
        float tx = x + 12, tw = w - 24, ty = y + h - 13;
        for (Touch t : touches) {
            if (t.fresh && !t.taken && t.x >= x && t.x <= x + w && t.y >= y && t.y <= y + h) {
                sliderTouch = t.key;
            }
            if (t.key == sliderTouch) {
                t.taken = true;
                v = Math.round(min + V3.clamp((t.x - tx) / tw, 0, 1) * (max - min));
                if (t.released) {
                    sliderTouch = -1;
                    save();
                }
            }
        }
        float k = (v - min) / (max - min);
        ui.rect(tx, ty - .75f, tw, 1.5f, 0x2C3F5C, 1);
        ui.rect(tx, ty - .75f, tw * k, 1.5f, Ui.COBALT, 1);
        ui.rect(tx + tw * k - 1.5f, ty - 7, 3, 14, sliderTouch >= 0 ? Ui.AMBER : Ui.INK, 1);
        return v;
    }

    /** A row that is on or off. Returns what it is now. */
    boolean toggle(String label, boolean on, float x, float y, float w) {
        return toggle(label, on, "ON", "OFF", x, y, w);
    }

    boolean toggle(String label, boolean on, String yes, String no, float x, float y, float w) {
        if (!row(label, on ? yes : no, x, y, w, ROW)) {
            return on;
        }
        dirty = true;
        return !on;
    }

    /** The box of a popup and its title, over a dimmed screen. */
    void popupBox(String title, float x, float y, float w, float h) {
        ui.rect(0, 0, ui.w, ui.h, Ui.SHADE, .72f);
        ui.plate(x, y, w, h, 12, Ui.BOX, .98f);
        ui.plateLine(x, y, w, h, 12, 1, Ui.COBALT, .9f);
        ui.text(title, x + 20, y + 20, Ui.fit(title, 15, w - 40), Ui.INK, 1, 0);
    }

    // ---- Rows that more than one screen has ----

    // Rows that more than one screen has.
    void shipRow(float x, float y, float w) {
        if (row("SHIP", ShipClass.ALL[prefs.currentShip].name, x, y, w, ROW)) {
            app.hangarScreen.openHangar();
        }
    }

    /** The row that switches between CADET, PILOT and ACE. */
    void difficultyRow(float x, float y, float w) {
        if (row("DIFFICULTY", Difficulty.ALL[prefs.difficulty].name, x, y, w, ROW)) {
            prefs.difficulty = (prefs.difficulty + 1) % 3;
            save();
        }
    }

    /**
     * What each medal takes, lit up to the one that was earned: a line each where there is room, two where there is
     * not. Returns where it ends.
     */
    float medalList(int earned, float x, float y, float w) {
        boolean wide = w > 280;
        for (int k = 1; k <= 3; k++) {
            boolean got = earned >= k;
            int c = got ? Ui.INK : Ui.DIM;
            if (got) {
                ui.disc(x + 5, y + 4, 4.5f, medalColor(k), 1);
            } else {
                ui.circle(x + 5, y + 4, 4, 1, medalColor(k), .6f);
            }
            ui.text(MEDALS[k - 1], x + 16, y, 7.5f, got ? medalColor(k) : Ui.DIM, 1, 0);
            if (wide) {
                ui.text(MEDAL_FOR[k - 1], x + 66, y, Ui.fit(MEDAL_FOR[2], 7.5f, w - 66), c, 1, 0);
                y += 14;
            } else {
                y += 12 + ui.wrapped(MEDAL_FOR[k - 1], x + 16, y + 12, w - 16, 7.5f, c, 1) + 5;
            }
        }
        return y;
    }

    static int medalColor(int m) {
        return m == 3 ? 0xFFD54A : m == 2 ? 0xC8D4E0 : 0xC9803F;
    }

    static String clock(float t) {
        int s = Math.max(0, (int) t);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }
}
