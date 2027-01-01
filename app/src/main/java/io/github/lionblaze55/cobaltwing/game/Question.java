package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.render.Ui;

/** A yes-or-no box over a menu. The screen behind it waits. */
final class Question extends Part {
    private String title, text, yes, no, other;
    private int color;
    private Runnable then, instead;
    boolean open;

    Question(App a) {
        super(a);
    }

    void ask(String title, String text, String yes, Runnable then) {
        ask(title, text, null, null, yes, then);
    }

    /** With a second way out, between CANCEL and the yes. */
    void ask(String title, String text, String other, Runnable instead, String yes, Runnable then) {
        set(title, text, "CANCEL", yes, Ui.RED, then);
        this.other = other;
        this.instead = instead;
    }

    /** For something that harms nobody, with its own word for no. */
    void offer(String title, String text, String no, String yes, Runnable then) {
        set(title, text, no, yes, Ui.AMBER, then);
        other = null;
    }

    private void set(String title, String text, String no, String yes, int color, Runnable then) {
        this.title = title;
        this.text = text;
        this.no = no;
        this.yes = yes;
        this.color = color;
        this.then = then;
        open = true;
    }

    /** The box, with CANCEL, the answer, and sometimes a third one between them. */
    void draw(boolean back) {
        int n = other == null ? 2 : 3;
        float w = Math.min(400, ui.w - 40), h = 150, x = (ui.w - w) / 2, y = (ui.h - h) / 2;
        float bw = (w - 40 - 8 * (n - 1)) / n, by = y + h - 52;
        popupBox(title, x, y, w, h);
        ui.wrapped(text, x + 20, y + 48, w - 40, 8.5f, Ui.INK, 1);
        // Closed first, because an answer may ask the next question.
        if (button(no, x + 20, by, bw, 38, Ui.COBALT, false) || back) {
            open = false;
        } else if (n == 3 && button(other, x + 28 + bw, by, bw, 38, Ui.COBALT, false)) {
            open = false;
            instead.run();
        } else if (button(yes, x + w - 20 - bw, by, bw, 38, color, true)) {
            open = false;
            then.run();
            save();
        }
    }
}
