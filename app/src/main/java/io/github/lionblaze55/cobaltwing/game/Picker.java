package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.PaintJob;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipModule;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.render.Ui;
import java.util.ArrayList;
import java.util.List;

/** The list of everything that fits in one place on a ship. */
final class Picker extends Part {
    /** The place whose list is open, or null, and which of the bays it is. */
    Place place;

    private int bay;
    /** What was fitted when the list opened, to compare with. */
    Loadout before;
    /** The rows, and the ship they were made for. */
    private List<Option> all;

    private Loadout madeFor;

    enum Place {
        GUN,
        PYLON,
        BAY,
        PAINT
    }

    Picker(App a) {
        super(a);
    }

    /** Shows the list for a place. bay is which of the module bays. */
    void open(Place place, int bay, Loadout l) {
        this.place = place;
        this.bay = bay;
        before = l.copy();
        madeFor = null;
    }

    void close() {
        place = null;
    }

    String title() {
        return place == Place.BAY ? "BAY " + (bay + 1) : place.name();
    }

    /** One row: the ship with this fitted, a word on the right, and the paint to show there or null. */
    private record Option(String name, String info, Loadout fit, String tag, boolean earned, PaintJob paint) {}

    /** Everything there is for the chosen place, each with the loadout it would make. */
    private List<Option> options(Loadout l) {
        List<Option> all = new ArrayList<>();
        switch (place) {
            case GUN -> {
                for (int i = 0; i < Gun.ALL.length; i++) {
                    Loadout fit = l.copy();
                    fit.gun = i;
                    all.add(new Option(Gun.ALL[i].name, Gun.ALL[i].info, fit, "", true, null));
                }
            }
            case PYLON -> {
                for (int i = 0; i < Secondary.ALL.length; i++) {
                    Loadout fit = l.copy();
                    fit.secondary = i;
                    all.add(new Option(Secondary.ALL[i].name, Secondary.ALL[i].info, fit, "", true, null));
                }
            }
            case BAY -> {
                // An empty bay comes last.
                for (int i = 1; i < ShipModule.ALL.length; i++) {
                    all.add(module(l, i));
                }
                all.add(module(l, 0));
            }
            case PAINT -> {
                int points = PaintJob.medalPoints(prefs.medals);
                for (int i = 0; i < PaintJob.ALL.length; i++) {
                    PaintJob p = PaintJob.ALL[i];
                    Loadout fit = l.copy();
                    fit.paint = i;
                    String info = i == 0
                            ? "Your squadron's own colors."
                            : points >= p.points()
                                    ? "Earned with " + p.points() + " medal points."
                                    : "At " + p.points() + " medal points. You have " + points + ".";
                    all.add(new Option(p.name(), info, fit, "", points >= p.points(), p));
                }
            }
        }
        return all;
    }

    /** A ship carries one of each module, so one that is in another bay trades places. */
    private Option module(Loadout l, int m) {
        Loadout fit = l.copy();
        String tag = "";
        for (int k = 0; k < fit.mods.length && m != 0; k++) {
            if (k != bay && fit.mods[k] == m) {
                fit.mods[k] = l.mods[bay];
                tag = "IN BAY " + (k + 1);
            }
        }
        fit.mods[bay] = m;
        return new Option(ShipModule.ALL[m].name(), ShipModule.ALL[m].info(), fit, tag, true, null);
    }

    /** Draws the list. Returns the ship to show the stats of: with the part under a finger, or as it is. */
    Loadout list(Loadout l, float x, float y, float w) {
        if (madeFor != l) {
            madeFor = l;
            all = options(l);
        }
        boolean many = all.size() > 7;
        float size = many ? 6 : 7, under = many ? 12 : 15, text = w - (place == Place.PAINT ? 62 : 22), most = 0;
        for (Option o : all) {
            most = Math.max(most, Ui.lines(o.info, text, size).size() * size * 1.55f);
        }
        float rh = Math.min(most + under + 13, (ui.h - y - 6) / all.size() - 3);
        Loadout shown = l;
        for (Option o : all) {
            boolean on = o.fit.same(l), held = o.earned && hovering(x, y, w, rh);
            float tall = under + Ui.lines(o.info, text, size).size() * size * 1.55f;
            float ty = y + Math.max(1, (rh - tall) / 2 + 1);
            int color = on ? Ui.GREEN : o.earned ? Ui.INK : Ui.DIM;
            rowBack(x, y, w, rh, held, color == Ui.INK ? Ui.COBALT : color);
            ui.text(o.name, x + 11, ty, 8.5f, color, 1, 0);
            ui.wrapped(o.info, x + 11, ty + under, text, size, o.earned ? Ui.INK : Ui.DIM, .7f);
            if (o.paint != null) {
                swatch(o.paint, x + w - 40, y + rh / 2 - 8, o.earned ? 1 : .35f);
            } else {
                ui.text(on ? "FITTED" : o.tag, x + w - 9, ty + 1, 6.5f, on ? Ui.GREEN : Ui.AMBER, 1, 2);
            }
            if (held) {
                shown = o.fit;
            }
            if (o.earned && tappedIn(x, y, w, rh)) {
                if (on) {
                    close();
                } else {
                    prefs.hangar[l.ship] = o.fit;
                    save();
                }
                shown = o.fit;
            }
            y += rh + 3;
        }
        return shown;
    }

    /** The hull's color and the trim's. */
    private void swatch(PaintJob p, float x, float y, float a) {
        ui.rect(x, y, 18, 16, p.hull() == null ? 0xDCE2EA : rgb(p.hull()), a);
        ui.rect(x + 18, y, 13, 16, p.trim() == null ? Ui.COBALT : rgb(p.trim()), a);
    }

    /** Paint is stored the way light adds up. Screens want it brighter. */
    private static int rgb(float[] c) {
        int v = 0;
        for (float f : c) {
            v = v << 8 | Math.round(255 * (float) Math.pow(f, 1 / 2.2));
        }
        return v;
    }
}
