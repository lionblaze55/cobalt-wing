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
    /** The pause and view buttons are above this. */
    private static final float TOP_ROW = 66;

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

    /** How far the thumb travels for a full turn. Sensitivity shortens it; it never caps the turn. */
    private float travel() {
        return V3.clamp(52 / prefs.sensitivity, 30, 104);
    }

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
            boolean tap = t.sy <= TOP_ROW || app.hud.cards.under(t.sx, t.sy);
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
        // Near an edge of the screen the travel to that side shrinks to the room there is, so a full turn is always in
        // reach.
        float full = travel();
        float u = dx / (dx < 0 ? V3.clamp(thumb.sx - 6, 8, full) : full);
        float v = dy / (dy > 0 ? V3.clamp(ui.h - 6 - thumb.sy, 8, full) : full);
        float length = (float) Math.hypot(u, v);
        if (length < DEAD) {
            return;
        }
        // Fine aim near the middle, full turn at the rim.
        float a = (Math.min(1, length) - DEAD) / (1 - DEAD);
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

    /** A ring the size of its travel, and a knob under the thumb. At rest it waits in the corner, faintly. */
    void draw() {
        float r = travel(), x = r + 36, y = ui.h - r - 36, dx = 0, dy = 0;
        boolean held = thumb != null;
        if (held) {
            x = thumb.sx;
            y = thumb.sy;
            dx = thumb.x - x;
            dy = thumb.y - y;
            float out = Math.max(1, (float) Math.hypot(dx, dy) / r);
            dx /= out;
            dy /= out;
        }
        ui.circle(x, y, r, 1, Ui.INK, held ? .45f : .22f);
        ui.line(x - 5, y, x + 5, y, 1, Ui.INK, .25f);
        ui.line(x, y - 5, x, y + 5, 1, Ui.INK, .25f);
        ui.disc(x + dx, y + dy, 15, Ui.INK, held ? .28f : .12f);
        ui.circle(x + dx, y + dy, 15, 1.1f, Ui.INK, held ? .9f : .35f);
    }
}
