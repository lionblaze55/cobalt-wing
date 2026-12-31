package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Flight;
import io.github.lionblaze55.cobaltwing.core.Gun;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.PaintJob;
import io.github.lionblaze55.cobaltwing.core.Secondary;
import io.github.lionblaze55.cobaltwing.core.ShipClass;
import io.github.lionblaze55.cobaltwing.core.ShipModule;
import io.github.lionblaze55.cobaltwing.core.Stats;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** Fitting and painting a ship. */
final class Hangar extends Part {
    Hangar(App a) {
        super(a);
    }

    private int hangarDetail = -1;
    private App.Screen hangarReturn = App.Screen.TITLE;

    void openHangar() {
        hangarReturn = app.screen;
        app.screen = App.Screen.HANGAR;
    }

    void hangar(boolean back) {
        if (listOpen && back) {
            listOpen = back = false;
        }
        if (header("HANGAR", back, hangarReturn)) {
            listOpen = false;
            return;
        }
        float W = ui.w, H = ui.h;
        Loadout l = prefs.hangar[prefs.currentShip];
        ShipClass c = ShipClass.ALL[prefs.currentShip];
        Stats st = new Stats(l);
        // Ship tabs
        float half = (W - 2 * edge() - 24) / 2, tw = Math.min(84, (half - 9) / 4), tx0 = edge(), ty0 = 48;
        for (int i = 0; i < ShipClass.PLAYABLE; i++) {
            float x = tx0 + (i % 4) * (tw + 3), y = ty0 + (i / 4) * 24;
            boolean sel = i == prefs.currentShip, press = hovering(x, y, tw, 21);
            ui.rect(x, y, tw, 21, sel ? 0x16386E : 0x0A1830, sel || press ? .9f : .5f);
            ui.rect(x, y + 20, tw, sel ? 2 : 1, Ui.COBALT, sel ? 1 : .35f);
            ui.text(
                    ShipClass.ALL[i].name,
                    x + tw / 2,
                    y + 7,
                    Math.min(7, (tw - 4) / ShipClass.ALL[i].name.length() / .92f),
                    sel ? 0xFFFFFF : Ui.INK,
                    1,
                    1);
            if (tappedIn(x, y, tw, 21)) {
                prefs.currentShip = i;
                hangarDetail = -1;
                sure = -1;
                save();
            }
        }
        // Bottom-left: class and stats, left of the preview ship
        float sx = edge(), sy = H - 120;
        ui.panel(sx, sy - 8, 164, 120, .8f);
        ui.text(l.fighter ? "FIGHTER" : "INTERCEPTOR", sx + 8, sy - 1, 7, l.fighter ? Ui.AMBER : Ui.GREEN, 1, 0);
        ui.text(l.fighter ? "ROLL AND PULL" : "BANK TO TURN", sx + 156, sy - 1, 6.5f, Ui.DIM, 1, 2);
        statBar("HULL", st.hull / 240, sx + 8, sy + 12);
        statBar("SHIELD", st.shield / 250, sx + 8, sy + 26);
        statBar("SPEED", st.speed / (170 * Flight.PACE), sx + 8, sy + 40);
        statBar("TURN", st.turn / 2.1f, sx + 8, sy + 54);
        ui.text("GUNS " + c.guns + "  PYLONS " + c.pylons + "  BAYS " + c.modules, sx + 8, sy + 70, 6.5f, Ui.DIM, 1, 0);
        ui.text("AMMO " + st.ammo + "  ROLLS " + st.evades, sx + 8, sy + 84, 6.5f, Ui.DIM, 1, 0);
        // Right: what is saved, or fitting
        float x = edge() + half + 24, w = half, y = 48, rh = c.modules > 2 ? 32 : 33;
        Prefs.Saved now = savedAs(l);
        String label = listOpen ? "DONE" : now != null ? now.name() : "SAVED LOADOUTS";
        if (button(label, x + w - 150, 10, 150, 28, listOpen ? Ui.AMBER : Ui.COBALT, listOpen)) {
            listOpen = !listOpen;
            sure = -1;
        }
        if (listOpen) {
            savedList(l, x, y, w);
            return;
        }
        if (flightRow(l, x, y, w, rh)) {
            hangarDetail = 9;
        }
        y += rh + 4;
        if (row("GUN", Gun.ALL[l.gun].name, x, y, w, rh)) {
            l.gun = (l.gun + 1) % Gun.ALL.length;
            hangarDetail = 0;
            save();
        }
        y += rh + 4;
        if (row("PYLON", Secondary.ALL[l.secondary].name, x, y, w, rh)) {
            l.secondary = (l.secondary + 1) % Secondary.ALL.length;
            hangarDetail = 1;
            save();
        }
        y += rh + 4;
        for (int i = 0; i < c.modules; i++) {
            if (row("BAY " + (i + 1), ShipModule.ALL[l.mods[i]].name(), x, y, w, rh)) {
                cycleModule(l, i);
                hangarDetail = 2 + i;
                save();
            }
            y += rh + 4;
        }
        int points = PaintJob.medalPoints(prefs.medals);
        if (row("PAINT", PaintJob.ALL[l.paint].name(), x, y, w, rh)) {
            do {
                l.paint = (l.paint + 1) % PaintJob.ALL.length;
            } while (PaintJob.ALL[l.paint].points() > points);
            hangarDetail = 10;
            save();
        }
        y += rh + 4;
        String info = hangarDetail == 10
                ? paintInfo(points)
                : hangarDetail == 9
                        ? (l.fighter
                                ? "Fighter: rolls and pulls with no level flight. Harder, and turns tighter. You can"
                                        + " change in flight."
                                : "Interceptor: banks to turn and keeps the horizon level. You can change in flight.")
                        : hangarDetail == 0
                                ? Gun.ALL[l.gun].info
                                : hangarDetail == 1
                                        ? Secondary.ALL[l.secondary].info
                                        : hangarDetail >= 2 && hangarDetail - 2 < c.modules
                                                ? ShipModule.ALL[l.mods[hangarDetail - 2]].info()
                                                : c.blurb;
        ui.wrapped(info, x + 2, y + 5, w, 8, Ui.AMBER, 1);
    }

    // ---- Saved loadouts ----
    private boolean listOpen;
    /** The one whose DELETE was tapped once. */
    private int sure = -1;

    /** The saved loadout that is fitted right now, or null. */
    private Prefs.Saved savedAs(Loadout l) {
        for (Prefs.Saved s : prefs.saved) {
            if (s.fit().encode().equals(l.encode())) {
                return s;
            }
        }
        return null;
    }

    private void savedList(Loadout l, float x, float y, float w) {
        float rh = 38;
        int n = 0;
        for (int i = 0; i < prefs.saved.size(); i++) {
            Prefs.Saved s = prefs.saved.get(i);
            Loadout f = s.fit();
            if (f.ship != l.ship) {
                continue;
            }
            n++;
            boolean on = f.encode().equals(l.encode());
            float side = 118, bw = side / 2 - 4;
            ui.rect(x, y, w, rh, hovering(x, y, w - side, rh) ? 0x1C3F7A : 0x0A1830, .8f);
            ui.rect(x, y, 2, rh, on ? Ui.GREEN : Ui.COBALT, .9f);
            ui.rect(x, y + rh - 1, w, 1, Ui.COBALT, .4f);
            ui.text(s.name(), x + 11, y + 8, 9, on ? Ui.GREEN : Ui.INK, 1, 0);
            String what = describe(f);
            ui.text(what, x + 11, y + 23, Math.min(6.5f, (w - side - 14) / what.length() / .92f), Ui.DIM, 1, 0);
            if (button("RENAME", x + w - side, y + 6, bw, rh - 13, Ui.COBALT, false)) {
                askName(s.name(), name -> {
                    if (prefs.saved.contains(s)) {
                        prefs.saved.set(prefs.saved.indexOf(s), new Prefs.Saved(name, f));
                        save();
                    }
                });
            }
            if (button(sure == i ? "SURE?" : "DELETE", x + w - bw - 4, y + 6, bw, rh - 13, Ui.RED, sure == i)) {
                if (sure == i) {
                    prefs.saved.remove(i--);
                    sure = -1;
                    save();
                } else {
                    sure = i;
                }
            } else if (tappedIn(x, y, w - side, rh, true)) {
                prefs.hangar[f.ship] = Loadout.decode(f.encode());
                sure = -1;
                save();
            }
            y += rh + 4;
        }
        if (savedAs(l) != null) {
            ui.text("GREEN IS WHAT YOU FLY NOW.", x + 2, y + 8, 7, Ui.DIM, 1, 0);
        } else if (n >= Prefs.MOST_SAVED) {
            ui.text("FULL. DELETE ONE TO SAVE ANOTHER.", x + 2, y + 8, 7, Ui.AMBER, 1, 0);
        } else if (button("SAVE WHAT IS FITTED NOW", x, y + 2, w, 34, Ui.AMBER, true)) {
            String fit = l.encode();
            askName("LOADOUT " + (n + 1), name -> {
                prefs.saved.add(new Prefs.Saved(name, Loadout.decode(fit)));
                save();
            });
        }
    }

    private void askName(String now, java.util.function.Consumer<String> done) {
        plat.promptText("Loadout name", now, s -> done.accept(cleanName(s, now, 16)));
    }

    private static String describe(Loadout l) {
        return Gun.ALL[l.gun].name + ", " + Secondary.ALL[l.secondary].name;
    }

    private static String paintInfo(int points) {
        for (PaintJob p : PaintJob.ALL) {
            if (p.points() > points) {
                return "Next: " + p.name() + " at " + p.points() + " medal points. You have " + points
                        + ". Bronze is 1, silver 2, gold 3.";
            }
        }
        return "Every paint earned.";
    }

    private void cycleModule(Loadout l, int slot) {
        int v = l.mods[slot];
        for (int tries = 0; tries < ShipModule.ALL.length; tries++) {
            v = (v + 1) % ShipModule.ALL.length;
            boolean dup = false;
            for (int k = 0; k < 4; k++) {
                if (k != slot && l.mods[k] == v && v != 0) {
                    dup = true;
                }
            }
            if (!dup) {
                break;
            }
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
