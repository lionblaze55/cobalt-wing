package io.github.lionblaze55.cobaltwing.game;

import java.util.ArrayList;

import io.github.lionblaze55.cobaltwing.game.Touches.Touch;

/** Fingers on the screen. Android reports them on its own thread; the game takes them in once a frame. */
final class Touches {
    public static final class Touch { public int id, key; float mx, my, still; boolean moved; // key: never reused, unlike id. still: seconds since it last moved.
         public float x, y, sx, sy; public boolean down, released, fresh, taken; int btn = -1; }
    private final ArrayList<Touch> touches;
    Touches(ArrayList<Touch> list) { touches = list; }
    private int touchKeys;
    private final ArrayList<float[]> inbox = new ArrayList<>();

    /** kind: 0 down, 1 move, 2 up, 3 all fingers cancelled by the system, 4 only the fingers in the bit mask id are still down. Coordinates in pixels. Safe to call from any thread. */
    public void touchEvent(int kind, int id, float px, float py) {
        synchronized (inbox) { inbox.add(new float[]{kind, id, px, py}); }
    }

    /** Takes in what the fingers did since the last frame, in the units the screens are laid out in: sx and sy of them to a pixel. */
    void pump(float sx, float sy) {
        for (int i = touches.size() - 1; i >= 0; i--) {
            Touch t = touches.get(i);
            if (t.released) touches.remove(i); else t.fresh = false;
        }
        synchronized (inbox) {
            for (float[] e : inbox) {
                if (e[0] == 3) { // A system gesture took over: let go of everything, and don't count it as taps.
                    for (Touch c : touches) if (!c.released) { c.released = true; c.down = false; c.taken = true; }
                    continue;
                }
                if (e[0] == 4) { // A lift that never arrived would leave a ghost finger holding the stick or a button.
                    for (Touch c : touches) if (!c.released && ((int) e[1] >> c.id & 1) == 0) { c.released = true; c.down = false; c.taken = true; }
                    continue;
                }
                int id = (int) e[1]; float x = e[2] * sx, y = e[3] * sy;
                Touch t = null;
                for (Touch c : touches) if (c.id == id && !c.released) t = c;
                if (e[0] == 0) { if (t != null) { t.released = true; t.down = false; t.taken = true; } t = new Touch(); t.id = id; t.key = ++touchKeys; t.x = t.sx = t.mx = x; t.y = t.sy = t.my = y; t.down = true; t.fresh = true; touches.add(t); }
                else if (t != null) { t.x = x; t.y = y; if (e[0] == 2) { t.released = true; t.down = false; } }
            }
            inbox.clear();
        }
    }
}
