package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.PaintJob;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.content.ShipModule;
import io.github.lionblaze55.cobaltwing.core.Flight;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.Stats;
import io.github.lionblaze55.cobaltwing.game.Picker.Place;
import io.github.lionblaze55.cobaltwing.render.Ui;

/**
 * Choosing and fitting a ship. The ships and their stats are on the left. On the right is what is fitted, or one of two
 * lists that open over it: the parts for one place (Picker), or the saved loadouts (Loadouts).
 */
final class Hangar extends Part {
    private App.Screen cameFrom = App.Screen.TITLE;

    /** The paint the ship next to all this wears: the fitted one, or the one under a finger. */
    int paint;

    Hangar(App a) {
        super(a);
    }

    void openHangar() {
        cameFrom = app.screen;
        app.screen = App.Screen.HANGAR;
        paint = prefs.hangar[prefs.currentShip].paint;
        closeLists();
    }

    private void closeLists() {
        app.loadouts.close();
        app.picker.close();
    }

    /** The whole screen: tabs for the ships, and on the right the parts, a list to pick from, or the loadouts. */
    void hangar(boolean back) {
        Loadouts loadouts = app.loadouts;
        Picker picker = app.picker;
        boolean list = loadouts.open || picker.place != null;
        String title = loadouts.open ? "LOADOUTS" : list ? picker.title() : "HANGAR";
        float w = (ui.w - 2 * edge() - 24) / 2, x = edge() + w + 24, y = 48;
        if (header(title, back, list ? App.Screen.HANGAR : cameFrom)) {
            closeLists();
            if (!list) {
                return;
            }
        } else if (list && button("DONE", x + w - 110, 10, 110, 28, Ui.COBALT, true)) {
            closeLists();
        }
        shipTabs(edge(), y, w);
        Loadout l = prefs.hangar[prefs.currentShip], shown = l;
        if (loadouts.open) {
            loadouts.list(l, x, y, w);
        } else if (picker.place != null) {
            shown = picker.list(l, x, y, w);
        } else {
            parts(l, x, y, w);
        }
        stats(shown, edge(), ui.h - 128);
        paint = shown.paint;
    }

    /** The four ships to choose from. */
    private void shipTabs(float x, float y, float width) {
        float w = Math.min(84, (width - 9) / 4);
        for (int i = 0; i < ShipClass.PLAYABLE; i++) {
            String name = ShipClass.ALL[i].name;
            boolean on = i == prefs.currentShip, press = hovering(x, y, w, 21);
            ui.rect(x, y, w, 21, on ? 0x16386E : Ui.PANEL, on || press ? .9f : .5f);
            ui.rect(x, y + 20, w, on ? 2 : 1, Ui.COBALT, on ? 1 : .35f);
            ui.text(name, x + w / 2, y + 7, Ui.fit(name, 7, w - 4), on ? 0xFFFFFF : Ui.INK, 1, 1);
            if (tappedIn(x, y, w, 21)) {
                prefs.currentShip = i;
                app.picker.close();
                save();
            }
            x += w + 3;
        }
    }

    /** What is fitted, one row for each place. */
    private void parts(Loadout l, float x, float y, float w) {
        ShipClass c = ShipClass.ALL[l.ship];
        if (button("LOADOUTS", x + w - 110, 10, 110, 28, Ui.COBALT, false)) {
            app.loadouts.open = true;
        }
        y = part("GUN", Gun.ALL[l.gun].name, Place.GUN, 0, l, x, y, w);
        y = part("PYLON", Secondary.ALL[l.secondary].name, Place.PYLON, 0, l, x, y, w);
        for (int i = 0; i < c.modules; i++) {
            y = part("BAY " + (i + 1), ShipModule.ALL[l.mods[i]].name(), Place.BAY, i, l, x, y, w);
        }
        y = part("PAINT", PaintJob.ALL[l.paint].name(), Place.PAINT, 0, l, x, y, w);
        ui.wrapped(c.blurb, x + 2, y + 5, w, 8, Ui.AMBER, 1);
        if (buttonIf(!l.isStandard(), "RESET TO DEFAULT", x, ui.h - 38, w, 30)) {
            app.question.ask(
                    "RESET THE " + c.name + "?",
                    "The gun, pylon and bays go back to what the ship came with. Your paint and saved loadouts stay.",
                    "RESET",
                    () -> reset(l));
        }
    }

    private float part(String label, String value, Place place, int bay, Loadout l, float x, float y, float w) {
        if (row(label, value, x, y, w, 34)) {
            app.picker.open(place, bay, l);
        }
        return y + 38;
    }

    /** Asks, and puts the standard parts back on. */
    private void reset(Loadout l) {
        Loadout first = Loadout.standard(l.ship);
        first.paint = l.paint;
        prefs.hangar[l.ship] = first;
        prefs.from[l.ship] = "";
    }

    // ---- Stats ----

    /** The ship in numbers. While a list of parts is open, what it gains is green and what it loses is red. */
    private void stats(Loadout l, float x, float y) {
        Place place = app.picker.place;
        Loadout old = place != null ? app.picker.before : l;
        ui.panel(x, y, 164, 120, .8f);
        x += 8;
        ui.text(ShipClass.ALL[l.ship].name, x, y + 7, 8, Ui.INK, 1, 0);
        app.loadouts.status(l, x, y + 20);
        String[] names = place == Place.GUN
                ? new String[] {"DAMAGE", "PER HIT", "RANGE", "AIM HELP"}
                : place == Place.PYLON
                        ? new String[] {"DAMAGE", "BLAST", "AMMO", "RELOAD"}
                        : new String[] {"HULL", "SHIELD", "SPEED", "TURN"};
        float[] now = bars(l, place), was = bars(old, place);
        for (int i = 0; i < 4; i++) {
            bar(names[i], now[i], was[i], x, y + 34 + 13 * i);
        }
        Stats a = new Stats(l), b = new Stats(old);
        number("AMMO " + a.ammo, a.ammo - b.ammo, x, y + 90);
        number("ROLLS " + a.evades, a.evades - b.evades, x + 76, y + 90);
        number("BOOST " + a.boostTime + " S", a.boostTime - b.boostTime, x, y + 104);
        float lock = Secondary.ALL[l.secondary].lock * a.lockScale;
        String seconds = lock > 0 ? Math.round(lock * 10) / 10f + " S" : "NONE";
        number("LOCK " + seconds, l.secondary == old.secondary ? b.lockScale - a.lockScale : 0, x + 76, y + 104);
    }

    /** Four bars from 0 to 1. Longer is always better. */
    private static float[] bars(Loadout l, Place place) {
        Stats st = new Stats(l);
        if (place == Place.GUN) {
            Gun g = Gun.ALL[l.gun];
            float hit = g.damage * g.bolts;
            return new float[] {hit * g.rate / 90, hit / 85, g.speed * g.life / 1600, g.assist / .5f};
        }
        if (place == Place.PYLON) {
            Secondary s = Secondary.ALL[l.secondary];
            return new float[] {s.damage / 240, s.blast / 60, st.ammo / 8f, 10 / s.reload};
        }
        return new float[] {st.hull / 240, st.shield / 250, st.speed / (170 * Flight.PACE), st.turn / 2.1f};
    }

    private static int change(float better, int same) {
        return better > .001f ? Ui.GREEN : better < -.001f ? Ui.RED : same;
    }

    private void number(String s, float better, float x, float y) {
        ui.text(s, x, y, 6.5f, change(better, Ui.DIM), 1, 0);
    }

    private void bar(String name, float now, float was, float x, float y) {
        float bx = x + 50, w = 98, to = Math.min(1, now), from = Math.min(1, was), least = Math.min(to, from);
        ui.text(name, x, y, 6, change(now - was, Ui.DIM), 1, 0);
        ui.rect(bx, y + 2, w, 3, Ui.TRACK, 1);
        ui.rect(bx, y + 2, w * least, 3, Ui.COBALT, 1);
        ui.rect(bx + w * least, y + 1, w * Math.abs(to - from), 5, change(now - was, Ui.COBALT), 1);
    }
}
