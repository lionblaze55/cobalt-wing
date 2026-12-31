package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Gun;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.Names;
import io.github.lionblaze55.cobaltwing.core.Secondary;
import io.github.lionblaze55.cobaltwing.game.Prefs.Saved;
import io.github.lionblaze55.cobaltwing.render.Ui;
import java.util.ArrayList;
import java.util.function.Consumer;

/** The loadouts kept under a name: their list in the hangar, and all that can be done with them. */
final class Loadouts extends Part {
    private static final int MOST_LETTERS = 16;

    boolean open;
    /** What just happened, and the row it happened to, which lights up for a moment. */
    private String news = "";

    private Saved lit;
    private float since = -9;

    /** Changes that weren't saved when another loadout took their place, and where they came from. */
    private Loadout lost;

    private String lostFrom;

    Loadouts(App a) {
        super(a);
    }

    void close() {
        open = false;
        lost = null;
    }

    // ---- What is fitted ----
    /** The saved loadout that is exactly what is fitted, or null. Of two alike, the one that was picked. */
    private Saved fitted(Loadout l) {
        Saved from = prefs.flown(l.ship);
        if (from != null && from.fit().same(l)) {
            return from;
        }
        for (Saved s : prefs.saved) {
            if (s.fit().same(l)) {
                return s;
            }
        }
        return null;
    }

    /** A line for the ship's stats: which loadout this is, and whether it was changed since. */
    void status(Loadout l, float x, float y) {
        Saved now = fitted(l), from = prefs.flown(l.ship);
        if (now != null) {
            ui.text("LOADOUT " + now.name(), x, y, 6.5f, Ui.GREEN, 1, 0);
        } else if (from != null) {
            ui.text(from.name() + ", CHANGED", x, y, 6.5f, Ui.AMBER, 1, 0);
        } else {
            ui.text(l.isStandard() ? "DEFAULT" : "NOT SAVED", x, y, 6.5f, Ui.DIM, 1, 0);
        }
    }

    // ---- The list ----
    void list(Loadout l, float x, float y, float w) {
        Saved now = fitted(l), from = prefs.flown(l.ship);
        boolean changed = now == null && (from != null || !l.isStandard()), full = full(l.ship);
        float rh = 38, icon = w > 260 ? 30 : 25, side = 3 * (icon + 3) + 2, saveW = changed ? w > 260 ? 56 : 44 : 0;
        String hint = null;
        int n = 0;
        for (Saved s : new ArrayList<>(prefs.saved)) {
            Loadout f = s.fit();
            if (f.ship != l.ship) {
                continue;
            }
            n++;
            boolean edited = changed && s == from;
            float room = w - side - saveW - 3, ix = x + w - side, iy = y + (rh - icon) / 2;
            int color = s == now ? Ui.GREEN : edited ? Ui.AMBER : Ui.INK;
            rowBack(x, y, w, rh, hovering(x, y, room, rh), color == Ui.INK ? Ui.COBALT : color);
            float glow = s == lit ? 1 - (app.time - since) / .8f : 0;
            if (glow > 0 && glow <= 1) {
                ui.rect(x, y, w, rh, Ui.GREEN, .4f * glow);
            }
            String what = edited ? "CHANGED, NOT SAVED" : describe(f);
            ui.text(s.name(), x + 11, y + 8, Ui.fit(s.name(), 9, room - 14), color, 1, 0);
            ui.text(what, x + 11, y + 23, Ui.fit(what, 6.5f, room - 14), edited ? Ui.AMBER : Ui.DIM, 1, 0);
            if (changed && button("SAVE", ix - saveW, iy, saveW - 3, icon, edited ? Ui.AMBER : Ui.COBALT, edited)) {
                if (edited) {
                    overwrite(s, l.copy());
                } else {
                    Loadout fit = l.copy();
                    app.question.ask(
                            "OVERWRITE " + s.name() + "?",
                            "It becomes what is fitted now: " + describe(fit) + ".",
                            "OVERWRITE",
                            () -> overwrite(s, fit));
                }
            } else if (iconButton(Icon.RENAME, true, ix, iy, icon)) {
                askName(s.name(), name -> rename(s, name));
            } else if (iconButton(Icon.DUPLICATE, !full, ix + icon + 3, iy, icon)) {
                duplicate(s, s == now);
            } else if (iconButton(Icon.DELETE, true, ix + 2 * (icon + 3), iy, icon)) {
                app.question.ask(
                        "DELETE " + s.name() + "?",
                        "The loadout is gone for good. What is fitted on the ship now stays.",
                        "DELETE",
                        () -> delete(s));
            } else if (tappedIn(x, y, room, rh, true)) {
                if (changed) {
                    lost = l.copy();
                    lostFrom = prefs.from[f.ship];
                }
                prefs.hangar[f.ship] = f.copy();
                prefs.from[f.ship] = s.name();
                tell(edited ? "CHANGES UNDONE." : s.name() + " FITTED.", s);
            }
            // Under a finger, an icon says what it does.
            for (Icon i : Icon.values()) {
                if (hovering(ix + i.ordinal() * (icon + 3), iy, icon, icon)) {
                    hint = i + " " + s.name();
                }
            }
            y += rh + 4;
        }
        if (buttonIf(now == null && !full, "SAVE AS LOADOUT", x, y + 2, w, 34)) {
            Loadout fit = l.copy();
            askName(unused(l.ship, from != null ? from.name() : "LOADOUT 1"), name -> add(fit, name));
        }
        boolean undo = lost != null && lost.ship == l.ship;
        if (undo && button("UNDO", x + w - 72, y + 40, 72, 28, Ui.AMBER, false)) {
            prefs.hangar[lost.ship] = lost;
            prefs.from[lost.ship] = lostFrom;
            lost = null;
            tell("YOUR CHANGES ARE BACK.", prefs.flown(l.ship));
        }
        boolean told = app.time >= since && app.time - since < 2.5f;
        String note = "Tap a loadout to fit it.";
        if (hint != null) {
            note = hint;
        } else if (told) {
            note = news;
        } else if (undo) {
            note = "The changes you had weren't saved.";
        } else if (n == 0) {
            note = "Keeps what is fitted now under a name.";
        } else if (changed && from != null) {
            note = "Save the changes, or tap " + from.name() + " to undo them.";
        } else if (changed && full) {
            note = "Full. Save over one, or delete one.";
        }
        boolean green = told && hint == null;
        ui.wrapped(
                note, x + 2, y + 44, undo ? w - 80 : w, 7, green ? Ui.GREEN : Ui.INK, green || hint != null ? 1 : .7f);
    }

    private static String describe(Loadout l) {
        return Gun.ALL[l.gun].name + ", " + Secondary.ALL[l.secondary].name;
    }

    private boolean iconButton(Icon i, boolean can, float x, float y, float size) {
        int color = !can ? Ui.DIM : i == Icon.DELETE ? Ui.RED : Ui.COBALT;
        drawButton("", x, y, size, size, color, false, can && hovering(x, y, size, size));
        i.draw(ui, x + size / 2, y + size / 2, size / 30, can ? Ui.INK : Ui.DIM, can ? 1 : .45f);
        return can && tappedIn(x, y, size, size);
    }

    // ---- Changing them ----
    private void askName(String now, Consumer<String> done) {
        plat.promptText("Loadout name", now, s -> done.accept(Names.clean(s, now, MOST_LETTERS)));
    }

    /** Saves under a new name, and that is the one you fly from then on. */
    private void add(Loadout fit, String name) {
        Saved same = prefs.find(fit.ship, name);
        if (same != null) {
            taken(same, () -> overwrite(same, fit), other -> add(fit, other));
        } else if (!full(fit.ship)) {
            Saved s = new Saved(name, fit);
            prefs.saved.add(s);
            prefs.from[fit.ship] = name;
            tell("SAVED AS " + name + ".", s);
        }
    }

    private void overwrite(Saved old, Loadout fit) {
        int at = prefs.saved.indexOf(old);
        if (at >= 0) {
            Saved s = new Saved(old.name(), fit);
            prefs.saved.set(at, s);
            prefs.from[fit.ship] = s.name();
            tell(s.name() + " SAVED.", s);
        }
    }

    private void rename(Saved old, String name) {
        int ship = old.fit().ship;
        Saved same = prefs.find(ship, name);
        if (same != null && same != old) {
            taken(
                    same,
                    () -> {
                        delete(same);
                        rename(old, name);
                    },
                    other -> rename(old, other));
        } else if (prefs.saved.contains(old) && !name.equals(old.name())) {
            Saved s = new Saved(name, old.fit());
            prefs.saved.set(prefs.saved.indexOf(old), s);
            if (prefs.from[ship].equals(old.name())) {
                prefs.from[ship] = name;
            }
            tell("RENAMED TO " + name + ".", s);
        }
    }

    /** The name belongs to another loadout already: replace that one, or think of another name. */
    private void taken(Saved same, Runnable replace, Consumer<String> again) {
        app.question.ask(
                same.name() + " EXISTS",
                "You already have a loadout with that name: " + describe(same.fit())
                        + ". Overwrite it, or give this one another name?",
                "RENAME",
                () -> askName(unused(same.fit().ship, same.name()), again),
                "OVERWRITE",
                replace);
    }

    /** picked: the copy takes over from the one you fly, so changes go to the copy. */
    private void duplicate(Saved s, boolean picked) {
        Saved copy = new Saved(unused(s.fit().ship, s.name()), s.fit().copy());
        int at = prefs.saved.indexOf(s) + 1;
        while (at < prefs.saved.size()
                && prefs.saved.get(at).fit().ship == copy.fit().ship
                && stem(prefs.saved.get(at).name()).equals(stem(s.name()))) {
            at++; // After its earlier copies.
        }
        prefs.saved.add(at, copy);
        if (picked) {
            prefs.from[s.fit().ship] = copy.name();
        }
        tell("COPIED TO " + copy.name() + ".", copy);
    }

    private void delete(Saved s) {
        prefs.saved.remove(s);
        if (prefs.from[s.fit().ship].equals(s.name())) {
            prefs.from[s.fit().ship] = "";
        }
        tell(s.name() + " DELETED.", null);
    }

    private void tell(String what, Saved row) {
        news = what;
        lit = row;
        since = app.time;
        save();
    }

    private boolean full(int ship) {
        return prefs.saved.stream().filter(s -> s.fit().ship == ship).count() >= Prefs.MOST_SAVED;
    }

    /** A name without the number of a copy. */
    private static String stem(String name) {
        return name.replaceAll(" \\d+$", "");
    }

    /** The name itself if nothing has it, or else with the next free number: SNIPER, SNIPER 2, SNIPER 3. */
    private String unused(int ship, String name) {
        String stem = stem(name), s = name;
        for (int i = 2; prefs.find(ship, s) != null; i++) {
            String end = " " + i;
            s = stem.substring(0, Math.min(stem.length(), MOST_LETTERS - end.length()))
                            .trim()
                    + end;
        }
        return s;
    }
}
