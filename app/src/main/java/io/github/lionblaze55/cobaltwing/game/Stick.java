package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.game.Touches.Touch;
import io.github.lionblaze55.cobaltwing.render.Ui;

/**
 * The touch stick. It appears wherever a thumb lands on the left half of the screen and stays there until that thumb
 * lifts, so center and full turn are always in the same place while you hold it.
 */
final class Stick extends Part {
    /** The part of the travel around the middle that does nothing, and the slant that still counts as straight. */
    private static final float DEAD = .08f, STRAIGHT = .12f;
    /** The buttons are in the top left corner, down to here, and along the top. */
    private static final float CORNER_W = 128, CORNER_H = 94, TOP_ROW = 40;

    /** What it asks for, from -1 to 1. */
    float roll, pitch;

    private Touch thumb;

    Stick(App a) {
        super(a);
    }

    @Override
    void begin() {
        release();
    }

    void release() {
        thumb = null;
        roll = pitch = 0;
    }

    /** The size of the ring. Its edge is always a full turn. */
    private float radius() {
        return 52 * prefs.stickSize;
    }

    /** Finds the thumb that steers, and follows it. */
    void update() {
        release();
        // If several fingers rest there, the one that has moved furthest from where it landed steers. That way a palm
        // that lies still never keeps the thumb from steering, whichever came first.
        float most = -1;
        for (Touch t : touches) {
            if (!t.down || t.job == Touch.Job.GAUGE || t.button >= 0 || t.sx >= ui.w * .5f) {
                continue;
            }
            float moved = (float) Math.hypot(t.x - t.sx, t.y - t.sy);
            // On a button or an upgrade card a touch is a tap, until it turns into a drag.
            boolean tap = t.sy <= (t.sx < CORNER_W ? CORNER_H : TOP_ROW) || app.hud.cards.under(t.sx, t.sy);
            if (t.job != Touch.Job.STICK && tap && moved < 12) {
                continue;
            }
            t.job = Touch.Job.STICK;
            t.taken = true;
            if (moved > most) {
                most = moved;
                thumb = t;
            }
        }
        if (thumb != null) {
            steer(thumb.x - thumb.sx, thumb.y - thumb.sy);
        }
    }

    private void steer(float dx, float dy) {
        // Above 100%, sensitivity brings the full turn in from the ring's edge. Below, it makes the middle gentler.
        float quick = Math.max(1, prefs.sensitivity), gentle = Math.min(1, prefs.sensitivity);
        // Near an edge of the screen the travel to that side shrinks to the room there is, so a full turn is always in
        // reach.
        float full = radius() / quick;
        float u = dx / (dx < 0 ? V3.clamp(thumb.sx - 6, 8, full) : full);
        float v = dy / (dy > 0 ? V3.clamp(ui.h - 6 - thumb.sy, 8, full) : full);
        float length = Math.min(1, (float) Math.hypot(u, v));
        length *= gentle + (1 - gentle) * length * length;
        if (length < DEAD) {
            return;
        }
        // Fine aim near the middle, full turn at the rim.
        float a = (length - DEAD) / (1 - DEAD);
        a *= .55f + .45f * a;
        // Diagonals reach full deflection on both axes at the rim, like any other direction.
        float big = Math.max(Math.abs(u), Math.abs(v));
        roll = straighten(u / big) * a;
        pitch = straighten(v / big) * a;
    }

    /** A push that is nearly straight is straight: a few degrees of slant shouldn't climb or dive. */
    private static float straighten(float v) {
        return Math.signum(v) * Math.max(0, (Math.abs(v) - STRAIGHT) / (1 - STRAIGHT));
    }

    /** Nobody is steering. */
    boolean idle() {
        return thumb == null;
    }

    /** Shows only while a thumb is on it. */
    void draw() {
        if (thumb == null) {
            return;
        }
        float dx = thumb.x - thumb.sx, dy = thumb.y - thumb.sy;
        // The knob stops at the ring.
        float out = Math.max(1, (float) Math.hypot(dx, dy) / radius());
        drawAt(thumb.sx, thumb.sy, dx / out, dy / out);
    }

    /** A ring, and a knob dx, dy from its middle. */
    void drawAt(float x, float y, float dx, float dy) {
        float knob = 15 * prefs.stickSize;
        ui.circle(x, y, radius(), 1, Ui.INK, .45f);
        ui.line(x - 5, y, x + 5, y, 1, Ui.INK, .25f);
        ui.line(x, y - 5, x, y + 5, 1, Ui.INK, .25f);
        ui.disc(x + dx, y + dy, knob, Ui.INK, .28f);
        ui.circle(x + dx, y + dy, knob, 1.1f, Ui.INK, .9f);
    }
}
