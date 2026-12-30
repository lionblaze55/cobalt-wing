package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Data;
import io.github.lionblaze55.cobaltwing.core.Data.Loadout;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** Fitting and painting a ship. */
final class Hangar extends Part {
    Hangar(App a) { super(a); }

    private int hangarDetail = -1;
    private App.Screen hangarReturn = App.Screen.TITLE;

    void openHangar() { hangarReturn = app.screen; app.screen = App.Screen.HANGAR; }

    void hangar(boolean back) {
        if (header("HANGAR", back, hangarReturn)) return;
        float W = ui.w, H = ui.h;
        Loadout l = prefs.hangar[prefs.currentShip];
        Data.ShipClass c = Data.SHIPS[prefs.currentShip];
        Data.Stats st = new Data.Stats(l);
        // Ship tabs
        float half = (W - 2 * edge() - 24) / 2, tw = Math.min(84, (half - 9) / 4), tx0 = edge(), ty0 = 48;
        for (int i = 0; i < Data.PLAYABLE_SHIPS; i++) {
            float x = tx0 + (i % 4) * (tw + 3), y = ty0 + (i / 4) * 24;
            boolean sel = i == prefs.currentShip, press = hovering(x, y, tw, 21);
            ui.rect(x, y, tw, 21, sel ? 0x16386E : 0x0A1830, sel || press ? .9f : .5f); ui.rect(x, y + 20, tw, sel ? 2 : 1, Ui.COBALT, sel ? 1 : .35f);
            ui.text(Data.SHIPS[i].name, x + tw / 2, y + 7, Math.min(7, (tw - 4) / Data.SHIPS[i].name.length() / .92f), sel ? 0xFFFFFF : Ui.INK, 1, 1);
            if (tappedIn(x, y, tw, 21)) { prefs.currentShip = i; hangarDetail = -1; save(); }
        }
        // Bottom-left: class and stats, left of the preview ship
        float sx = edge(), sy = H - 120;
        ui.panel(sx, sy - 8, 164, 120, .8f);
        ui.text(l.fighter ? "FIGHTER" : "INTERCEPTOR", sx + 8, sy - 1, 7, l.fighter ? Ui.AMBER : Ui.GREEN, 1, 0);
        ui.text(l.fighter ? "ROLL AND PULL" : "BANK TO TURN", sx + 156, sy - 1, 6.5f, Ui.DIM, 1, 2);
        statBar("HULL", st.hull / 240, sx + 8, sy + 12);
        statBar("SHIELD", st.shield / 250, sx + 8, sy + 26);
        statBar("SPEED", st.speed / (170 * Data.PACE), sx + 8, sy + 40);
        statBar("TURN", st.turn / 2.1f, sx + 8, sy + 54);
        ui.text("GUNS " + c.guns + "  PYLONS " + c.pylons + "  BAYS " + c.modules, sx + 8, sy + 70, 6.5f, Ui.DIM, 1, 0);
        ui.text("AMMO " + st.ammo + "  ROLLS " + st.evades, sx + 8, sy + 84, 6.5f, Ui.DIM, 1, 0);
        // Right: fitting
        float x = edge() + half + 24, w = half, y = 48, rh = c.modules > 2 ? 32 : 33;
        if (flightRow(l, x, y, w, rh)) hangarDetail = 9; y += rh + 4;
        if (row("GUN", Data.GUN_NAMES[l.gun], x, y, w, rh)) { l.gun = (l.gun + 1) % 3; hangarDetail = 0; save(); } y += rh + 4;
        if (row("PYLON", Data.SEC_NAMES[l.secondary], x, y, w, rh)) { l.secondary = (l.secondary + 1) % 3; hangarDetail = 1; save(); } y += rh + 4;
        for (int i = 0; i < c.modules; i++) {
            if (row("BAY " + (i + 1), Data.MOD_NAMES[l.mods[i]], x, y, w, rh)) { cycleModule(l, i); hangarDetail = 2 + i; save(); }
            y += rh + 4;
        }
        int points = Data.medalPoints(prefs.medals);
        if (row("PAINT", Data.PAINTS[l.paint].name, x, y, w, rh)) {
            do l.paint = (l.paint + 1) % Data.PAINTS.length; while (Data.PAINTS[l.paint].points > points);
            hangarDetail = 10; save();
        }
        y += rh + 4;
        String info = hangarDetail == 10 ? paintInfo(points) : hangarDetail == 9 ? (l.fighter ? "Fighter: rolls and pulls with no level flight. Harder, and turns tighter." : "Interceptor: banks to turn and keeps the horizon level.") : hangarDetail == 0 ? Data.GUN_INFO[l.gun] : hangarDetail == 1 ? Data.SEC_INFO[l.secondary] : hangarDetail >= 2 && hangarDetail - 2 < c.modules ? Data.MOD_INFO[l.mods[hangarDetail - 2]] : c.blurb;
        ui.wrapped(info, x + 2, y + 5, w, 8, Ui.AMBER, 1);
    }
    private static String paintInfo(int points) {
        for (Data.PaintJob p : Data.PAINTS) if (p.points > points) return "Next: " + p.name + " at " + p.points + " medal points. You have " + points + ". Bronze is 1, silver 2, gold 3.";
        return "Every paint earned.";
    }
    private void cycleModule(Loadout l, int slot) {
        int v = l.mods[slot];
        for (int tries = 0; tries < Data.MOD_COUNT; tries++) {
            v = (v + 1) % Data.MOD_COUNT;
            boolean dup = false;
            for (int k = 0; k < 4; k++) if (k != slot && l.mods[k] == v && v != 0) dup = true;
            if (!dup) break;
        }
        l.mods[slot] = v;
    }
    private void statBar(String name, float v, float x, float y) {
        ui.text(name, x, y, 6, Ui.DIM, 1, 0);
        float bx = x + 50, bw = 98;
        ui.rect(bx, y + 2, bw, 3, 0x24344C, 1);
        ui.rect(bx, y + 2, bw * Math.min(1, v), 3, Ui.COBALT, 1);
    }
}
