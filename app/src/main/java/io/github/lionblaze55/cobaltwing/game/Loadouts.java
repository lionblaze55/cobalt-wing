package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.Names;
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

    private static final float ROW_H = 38;

    /** What the rows need to know about the ship: its saved loadout, the one it started from, and what can be done. */
    private record State(Loadout l, Saved now, Saved from, boolean changed, boolean full) {}

    /** The saved loadouts of this ship, and the button to save the current one. */
    void list(Loadout l, float x, float y, float w) {
        Saved now = fitted(l), from = prefs.flown(l.ship);
        State st = new State(l, now, from, now == null && (from != null || !l.isStandard()), full(l.ship));
        String hint = null;
        int n = 0;
        for (Saved s : new ArrayList<>(prefs.saved)) {
            if (s.fit().ship == l.ship) {
                String h = row(s, st, x, y, w);
                hint = h != null ? h : hint;
                y += ROW_H + 4;
                n++;
            }
        }
        if (buttonIf(now == null && !st.full, "SAVE AS LOADOUT", x, y + 2, w, 34)) {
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
        boolean told = hint == null && app.time >= since && app.time - since < 2.5f;
        String note;
        if (hint != null) {
            note = hint;
        } else if (told) {
            note = news;
        } else {
            note = undo ? "The changes you had weren't saved." : advice(st, n);
        }
        float a = told || hint != null ? 1 : .7f;
        ui.wrapped(note, x + 2, y + 44, undo ? w - 80 : w, 7, told ? Ui.GREEN : Ui.INK, a);
    }

    /** The line under the list, when there is nothing else to say. */
    private static String advice(State st, int saved) {
        if (saved == 0) {
            return "Keeps what is fitted now under a name.";
        }
        if (st.changed && st.from != null) {
            return "Save the changes, or tap " + st.from.name() + " to undo them.";
        }
        return st.changed && st.full ? "Full. Save over one, or delete one." : "Tap a loadout to fit it.";
    }

    /** One saved loadout and its buttons. Returns what the icon under a finger does, or null. */
    private String row(Saved s, State st, float x, float y, float w) {
        boolean wide = w > 260, edited = st.changed && s == st.from;
        float icon = wide ? 30 : 25, step = icon + 3, saveW = st.changed ? wide ? 56 : 44 : 0;
        float ix = x + w - 3 * step - 2, iy = y + (ROW_H - icon) / 2, room = ix - x - saveW - 3;
        int color = s == st.now ? Ui.GREEN : edited ? Ui.AMBER : Ui.INK;
        String what = edited ? "CHANGED, NOT SAVED" : describe(s.fit());
        rowBack(x, y, w, ROW_H, hovering(x, y, room, ROW_H), color == Ui.INK ? Ui.COBALT : color);
        float glow = s == lit ? 1 - (app.time - since) / .8f : 0;
        if (glow > 0 && glow <= 1) {
            ui.rect(x, y, w, ROW_H, Ui.GREEN, .4f * glow);
        }
        ui.text(s.name(), x + 11, y + 8, Ui.fit(s.name(), 9, room - 14), color, 1, 0);
        ui.text(what, x + 11, y + 23, Ui.fit(what, 6.5f, room - 14), edited ? Ui.AMBER : Ui.DIM, 1, 0);
        if (st.changed && button("SAVE", ix - saveW, iy, saveW - 3, icon, edited ? Ui.AMBER : Ui.COBALT, edited)) {
            saveOver(s, st.l.copy(), edited);
        }
        if (iconButton(Icon.RENAME, true, ix, iy, icon)) {
            askName(s.name(), name -> rename(s, name));
        }
        if (iconButton(Icon.DUPLICATE, !st.full, ix + step, iy, icon)) {
            duplicate(s, s == st.now);
        }
        if (iconButton(Icon.DELETE, true, ix + 2 * step, iy, icon)) {
            app.question.ask(
                    "DELETE " + s.name() + "?",
                    "The loadout is gone for good. What is fitted on the ship now stays.",
                    "DELETE",
                    () -> delete(s));
        }
        if (tappedIn(x, y, room, ROW_H, true)) {
            fit(s, st);
        }
        for (Icon i : Icon.values()) {
            if (hovering(ix + i.ordinal() * step, iy, icon, icon)) {
                return i + " " + s.name();
            }
        }
        return null;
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

    /** Puts a saved loadout on. Changes that weren't saved are kept for UNDO. */
    private void fit(Saved s, State st) {
        int ship = st.l.ship;
        if (st.changed) {
            lost = st.l.copy();
            lostFrom = prefs.from[ship];
        }
        prefs.hangar[ship] = s.fit().copy();
        prefs.from[ship] = s.name();
        tell(st.changed && s == st.from ? "CHANGES UNDONE." : s.name() + " FITTED.", s);
    }

    /** own: the changes were made to this one, so there is nothing to ask. */
    private void saveOver(Saved s, Loadout fit, boolean own) {
        if (own) {
            overwrite(s, fit);
        } else {
            app.question.ask(
                    "OVERWRITE " + s.name() + "?",
                    "It becomes what is fitted now: " + describe(fit) + ".",
                    "OVERWRITE",
                    () -> overwrite(s, fit));
        }
    }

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

    /** Puts the current parts into a loadout that is already there. */
    private void overwrite(Saved old, Loadout fit) {
        int at = prefs.saved.indexOf(old);
        if (at >= 0) {
            Saved s = new Saved(old.name(), fit);
            prefs.saved.set(at, s);
            prefs.from[fit.ship] = s.name();
            tell(s.name() + " SAVED.", s);
        }
    }

    /** Gives one another name. If that is taken, it asks which of the two to keep. */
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

    /** Takes one away. It has been asked about by now. */
    private void delete(Saved s) {
        prefs.saved.remove(s);
        if (prefs.from[s.fit().ship].equals(s.name())) {
            prefs.from[s.fit().ship] = "";
        }
        tell(s.name() + " DELETED.", null);
    }

    /** Shows a short message, and lights up the row it is about. */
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
