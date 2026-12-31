package io.github.lionblaze55.cobaltwing.render;

import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;

/** The edge of the combat zone. */
final class Fence {
    private static final float SHOWN_FROM = 480, CELL = 60;

    /** The color of the wall that is being drawn. */
    private float r, g, b;

    private final Scene scene;

    /** The ends of whatever line is being drawn. */
    private final V3 from = new V3(), to = new V3();

    Fence(Scene scene) {
        this.scene = scene;
    }

    /**
     * The edge of the combat zone: a grid on every face of the box the player is getting close to, the ceiling
     * and floor included. It shows from well back, brightens on the way in and turns amber near the edge. Close up
     * the mesh gets finer, since it is solid, and a crash into it flashes red. Lines stop at the corners of the box, so
     * two walls meet in a visible corner.
     */
    void draw(World w, Ship me) {
        if (me == null) {
            return;
        }
        float[] lim = w.collisions.zone(), p = {me.pos.x, me.pos.y, me.pos.z};
        for (int axis = 0; axis < 3; axis++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                boolean ground = axis == 1 && sign < 0 && w.env.ground; // It is the floor there.
                float away = lim[axis] - sign * p[axis]; // Negative once through it.
                if (!ground && away <= SHOWN_FROM) {
                    wall(axis, sign * lim[axis], away, lim, p, me.boundaryT);
                }
            }
        }
    }

    /** One wall: big squares around where the ship is, and a fine mesh right where it would hit. */
    private void wall(int axis, float at, float away, float[] lim, float[] p, float boundaryT) {
        // Blue from afar and orange up close, and red for a moment after a bump.
        float k = .18f + .72f * V3.clamp(1 - away / SHOWN_FROM, 0, 1), warn = V3.clamp(1 - away / 160, 0, 1);
        float hit = away < 60 ? V3.clamp(boundaryT * 2, 0, 1) : 0;
        r = .15f + .95f * warn;
        g = .5f + .1f * warn;
        b = 1 - .88f * warn;
        k += hit * .6f;
        r += (1.5f - r) * hit;
        g += (.25f - g) * hit;
        b += (.16f - b) * hit;
        int u = (axis + 1) % 3, v = (axis + 2) % 3;
        float reach = CELL * 8;
        float cu = (float) Math.floor(p[u] / CELL) * CELL, cv = (float) Math.floor(p[v] / CELL) * CELL;
        for (int i = -8; i <= 9; i++) {
            float lu = cu + i * CELL, lv = cv + i * CELL;
            line(axis, at, u, lu, v, reach, 1.2f, k * Math.max(0, 1 - Math.abs(lu - p[u]) / reach), .01f, lim, p);
            line(axis, at, v, lv, u, reach, 1.2f, k * Math.max(0, 1 - Math.abs(lv - p[v]) / reach), .01f, lim, p);
        }
        float fine = V3.clamp(1 - away / 220, 0, 1) * .6f + hit * .4f, cell = CELL / 4, span = cell * 9;
        if (fine <= .01f) {
            return;
        }
        float fu = (float) Math.floor(p[u] / cell) * cell, fv = (float) Math.floor(p[v] / cell) * cell;
        for (int i = -9; i <= 10; i++) { // A round patch
            float lu = fu + i * cell,
                    lv = fv + i * cell,
                    hu = (float) Math.sqrt(Math.max(0, span * span - (lu - p[u]) * (lu - p[u]))),
                    hv = (float) Math.sqrt(Math.max(0, span * span - (lv - p[v]) * (lv - p[v])));
            line(axis, at, u, lu, v, hu, .5f, fine * hu / span, .02f, lim, p);
            line(axis, at, v, lv, u, hv, .5f, fine * hv / span, .02f, lim, p);
        }
    }

    /**
     * One line of the mesh on the wall across axis: it stands at place on the axis u, and runs along v as far as half
     * either side of the ship. Lines fainter than faint or outside the zone are left out.
     */
    private void line(
            int axis,
            float at,
            int u,
            float place,
            int v,
            float half,
            float thick,
            float k,
            float faint,
            float[] lim,
            float[] p) {
        float from = Math.max(-lim[v], p[v] - half), to = Math.min(lim[v], p[v] + half);
        if (Math.abs(place) <= lim[u] && k > faint && to > from) {
            scene.glow.beam(
                    at(this.from, axis, at, u, place, from),
                    at(this.to, axis, at, u, place, to),
                    thick,
                    r * k,
                    g * k,
                    b * k,
                    1);
        }
    }

    /** A point given as three (axis, value) pairs. */
    private static V3 at(V3 out, int a0, float c0, int a1, float c1, float c2) {
        return out.set(
                a0 == 0 ? c0 : a1 == 0 ? c1 : c2, a0 == 1 ? c0 : a1 == 1 ? c1 : c2, a0 == 2 ? c0 : a1 == 2 ? c1 : c2);
    }
}
