package io.github.lionblaze55.cobaltwing.render;

import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;

/** The edge of the combat zone. */
final class Fence {
    private static final float SHOWN_FROM = 480, CELL = 60;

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
                // The ground is the floor there.
                if (axis == 1 && sign < 0 && w.env.ground) {
                    continue;
                }
                float d = lim[axis] - sign * p[axis]; // How far the wall is. Negative once through it.
                if (d > SHOWN_FROM) {
                    continue;
                }
                float k = .18f + .72f * V3.clamp(1 - d / SHOWN_FROM, 0, 1), warn = V3.clamp(1 - d / 160, 0, 1);
                float r = .15f + .95f * warn, g = .5f + .1f * warn, b = 1 - .88f * warn;
                float hit = d < 60 ? V3.clamp(me.boundaryT * 2, 0, 1) : 0;
                k += hit * .6f;
                r += (1.5f - r) * hit;
                g += (.25f - g) * hit;
                b += (.16f - b) * hit;
                int u = (axis + 1) % 3, v = (axis + 2) % 3;
                float wall = sign * lim[axis], reach = CELL * 8;
                float cu = (float) Math.floor(p[u] / CELL) * CELL, cv = (float) Math.floor(p[v] / CELL) * CELL;
                float u0 = Math.max(-lim[u], p[u] - reach),
                        u1 = Math.min(lim[u], p[u] + reach),
                        v0 = Math.max(-lim[v], p[v] - reach),
                        v1 = Math.min(lim[v], p[v] + reach);
                for (int i = -8; i <= 9; i++) {
                    float lu = cu + i * CELL, lv = cv + i * CELL;
                    float su = k * Math.max(0, 1 - Math.abs(lu - p[u]) / reach),
                            sv = k * Math.max(0, 1 - Math.abs(lv - p[v]) / reach);
                    if (Math.abs(lu) <= lim[u] && su > .01f && v1 > v0) {
                        scene.glow.beam(
                                at(from, axis, wall, u, lu, v, v0),
                                at(to, axis, wall, u, lu, v, v1),
                                1.2f,
                                r * su,
                                g * su,
                                b * su,
                                1);
                    }
                    if (Math.abs(lv) <= lim[v] && sv > .01f && u1 > u0) {
                        scene.glow.beam(
                                at(from, axis, wall, v, lv, u, u0),
                                at(to, axis, wall, v, lv, u, u1),
                                1.2f,
                                r * sv,
                                g * sv,
                                b * sv,
                                1);
                    }
                }
                float fine = V3.clamp(1 - d / 220, 0, 1) * .6f + hit * .4f, cell = CELL / 4, span = cell * 9;
                if (fine <= .01f) {
                    continue;
                }
                float fu = (float) Math.floor(p[u] / cell) * cell, fv = (float) Math.floor(p[v] / cell) * cell;
                for (int i = -9; i <= 10; i++) { // A round patch of fine mesh right where the ship would hit.
                    float lu = fu + i * cell,
                            lv = fv + i * cell,
                            hu = (float) Math.sqrt(Math.max(0, span * span - (lu - p[u]) * (lu - p[u]))),
                            hv = (float) Math.sqrt(Math.max(0, span * span - (lv - p[v]) * (lv - p[v])));
                    float su = fine * hu / span, sv = fine * hv / span;
                    if (Math.abs(lu) <= lim[u] && su > .02f) {
                        scene.glow.beam(
                                at(from, axis, wall, u, lu, v, Math.max(-lim[v], p[v] - hu)),
                                at(to, axis, wall, u, lu, v, Math.min(lim[v], p[v] + hu)),
                                .5f,
                                r * su,
                                g * su,
                                b * su,
                                1);
                    }
                    if (Math.abs(lv) <= lim[v] && sv > .02f) {
                        scene.glow.beam(
                                at(from, axis, wall, v, lv, u, Math.max(-lim[u], p[u] - hv)),
                                at(to, axis, wall, v, lv, u, Math.min(lim[u], p[u] + hv)),
                                .5f,
                                r * sv,
                                g * sv,
                                b * sv,
                                1);
                    }
                }
            }
        }
    }

    /** A point given as three (axis, value) pairs. */
    private static V3 at(V3 out, int a0, float c0, int a1, float c1, int a2, float c2) {
        return out.set(
                a0 == 0 ? c0 : a1 == 0 ? c1 : c2, a0 == 1 ? c0 : a1 == 1 ? c1 : c2, a0 == 2 ? c0 : a1 == 2 ? c1 : c2);
    }
}
