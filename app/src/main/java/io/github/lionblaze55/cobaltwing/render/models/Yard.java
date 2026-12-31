package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Colors.*;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.c;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.s;

import io.github.lionblaze55.cobaltwing.render.Gfx;
import java.util.Random;

/** What floats around the shipyard, about 12 units from the middle to either end. */
public final class Yard {
    public static final int CRANE = 0, SHIP = 1, HABITAT = 2;

    private final Kit k = new Kit();
    private final Random r;

    private Yard(int which) {
        r = new Random(30 + which);
        k.pal = OURS;
    }

    /** which: CRANE, SHIP or HABITAT. */
    public static Gfx.Mesh build(int which) {
        Yard y = new Yard(which);
        switch (which) {
            case CRANE -> y.crane();
            case SHIP -> y.ship();
            default -> y.habitat();
        }
        return y.k.build();
    }

    /** A triangular truss with a cab on rails and a hook. */
    private void crane() {
        float[][] c = {{0, 1.3f}, {1.2f, -.7f}, {-1.2f, -.7f}};
        for (float[] q : c) {
            k.bar(new float[] {q[0], q[1], -12}, new float[] {q[0], q[1], 12}, .2f, AMBER);
        }
        for (int i = 0; i <= 12; i++) {
            float z = -12 + i * 2;
            for (int j = 0; j < 3; j++) {
                float[] p = c[j], q = c[(j + 1) % 3];
                k.bar(new float[] {p[0], p[1], z}, new float[] {q[0], q[1], z}, .1f, STEEL);
                if (i < 12) {
                    k.bar(new float[] {p[0], p[1], z}, new float[] {q[0], q[1], z + 2}, .09f, STEEL);
                }
            }
        }
        for (int e = -1; e <= 1; e += 2) {
            k.shell(
                    0,
                    Kit.BRICK,
                    new float[][] {h(e * 11.6f - .9f, 1.7f, 1.9f, 1.4f, 0), h(e * 11.6f + .9f, 1.7f, 1.9f, 1.4f, 0)},
                    (x, y, z) -> k.facet % 2 == 0 ? WHITE2 : STEEL);
            k.light(0, 2.2f, e * 11.6f, .22f, RED);
        }
        k.shell(
                0,
                Kit.SLAB,
                new float[][] {
                    h(1.6f, 1.5f, 1, 1, -1.9f), h(2.4f, 1.9f, 1.3f, 1.2f, -1.9f), h(5.4f, 1.9f, 1.3f, 1.2f, -1.9f)
                },
                k.stripes(AMBER, AMBER, STEEL));
        k.box(0, -1.7f, 1.8f, 1.1f, .35f, .35f, GLASS);
        for (int e = -1; e <= 1; e += 2) {
            k.bar(new float[] {e * .5f, -3, 4}, new float[] {e * .5f, -7.5f, 4}, .06f, STEEL2);
            k.box(e * 1.6f, -.8f, 3.9f, .3f, .4f, 1, STEEL2);
        }
        k.box(0, -7.8f, 4, 1.2f, .3f, .5f, AMBER);
        k.bar(new float[] {0, -8, 4}, new float[] {0, -9.3f, 4}, .2f, STEEL);
        k.bar(new float[] {0, -9.3f, 4}, new float[] {.9f, -9, 4}, .2f, STEEL);
    }

    /** A ship on the stocks: ribs along a keel, with the plating done at one end. */
    private void ship() {
        k.shell(
                0,
                Kit.BRICK,
                new float[][] {h(-12, .4f, .4f, .4f, -3.4f), h(-9, .8f, .6f, .6f, -4), h(11.5f, .8f, .6f, .6f, -4)},
                (x, y, z) -> STEEL);
        for (int i = 0; i < 9; i++) {
            float z = -10 + i * 2.6f, w = 2.2f + 2.9f * (float) Math.sin((i + 1.4) / 9 * 2.4), t = w * .86f;
            float[] prev = null;
            for (int j = 0; j <= 10; j++) {
                double a = Math.PI * (-.5 + j * (i % 3 == 1 ? 1.62 : 2) / 10);
                float[] q = {(float) Math.cos(a) * w, (float) Math.sin(a) * t, z};
                if (prev != null) {
                    k.bar(prev, q, .17f, i % 4 == 3 ? AMBER : STEEL);
                }
                prev = q;
            }
        }
        for (int j = 0; j < 6; j++) {
            double a = Math.PI * (j / 3.0 + .17);
            k.bar(
                    new float[] {(float) Math.cos(a) * 4, (float) Math.sin(a) * 3.5f, -7.4f},
                    new float[] {(float) Math.cos(a) * 5, (float) Math.sin(a) * 4.3f, 8},
                    .13f,
                    STEEL2);
        }
        plating();
        shipEngines();
        scaffold();
    }

    /** Hull plates, thinning out toward the bow. */
    private void plating() {
        for (int i = 0; i < 26; i++) { // Hull plates, thinning out toward the bow
            double a = r.nextFloat() * 6.28;
            float z = 10.6f - r.nextFloat() * r.nextFloat() * 17,
                    f = (z + 10) / 2.6f,
                    w = 2.2f + 2.9f * (float) Math.sin((f + 1.4) / 9 * 2.4),
                    co = (float) Math.cos(a),
                    si = (float) Math.sin(a);
            k.frame(new float[] {-si, co, 0}, new float[] {co, si, 0}, new float[] {0, 0, 1}, co * w, si * w * .86f, z);
            k.block(-1.15f, 1.15f, -1.2f, 1.2f, .1f, .3f, .1f, i % 5 == 0 ? COBALT : i % 2 == 0 ? WHITE2 : WHITE);
            k.reset();
        }
    }

    /** Three engine bells, not yet covered. */
    private void shipEngines() {
        for (int i = 0; i < 3; i++) {
            double a = i * 2.1 + .6;
            k.hoop(
                    (float) Math.cos(a) * 1.9f,
                    (float) Math.sin(a) * 1.7f,
                    10.6f,
                    13,
                    .9f,
                    1.3f,
                    .8f,
                    14,
                    STEEL2,
                    BLACK,
                    STEEL);
            k.tube((float) Math.cos(a) * 1.9f, (float) Math.sin(a) * 1.7f, 10.4f, 11, .85f, .85f, 12, BLACK);
        }
    }

    /** The scaffold around it and its work lights. */
    private void scaffold() {
        for (int e = -1; e <= 1; e += 2) {
            k.bar(new float[] {e * 7, -5, -8}, new float[] {e * 7, -5, 9}, .2f, AMBER);
            for (int i = 0; i < 4; i++) {
                float z = -7 + i * 5;
                k.bar(new float[] {e * 7, -5, z}, new float[] {e * 7, 5, z}, .14f, AMBER);
                k.bar(new float[] {e * 7, 2, z}, new float[] {e * 4.6f, 1, z}, .1f, AMBER);
                k.light(e * 7, 5.2f, z, .2f, WARM);
            }
        }
        for (int i = 0; i < 4; i++) {
            k.bar(new float[] {-7, -5, -7 + i * 5}, new float[] {7, -5, -7 + i * 5}, .14f, AMBER);
        }
    }

    /** A banded drum between docking nodes, with solar wings. */
    private void habitat() {
        k.body(
                0,
                new float[][] {
                    s(-6, 2.2f, 2.2f, 2.2f, 0, 2),
                    s(-5, 3.4f, 3.4f, 3.4f, 0, 2),
                    s(5, 3.4f, 3.4f, 3.4f, 0, 2),
                    s(6, 2.2f, 2.2f, 2.2f, 0, 2)
                },
                20,
                (x, y, z) -> Math.abs(z) > 5 ? STEEL : WHITE);
        for (int i = -2; i <= 2; i++) {
            k.hoop(
                    0,
                    0,
                    i * 2.3f - .22f,
                    i * 2.3f + .22f,
                    3.7f,
                    3.7f,
                    3.3f,
                    20,
                    i == 0 ? COBALT : WHITE2,
                    STEEL2,
                    STEEL);
        }
        habitatWindows();
        for (int e = -1; e <= 1; e += 2) {
            habitatEnd(e);
        }
    }

    /** Windows all around, some of them dark, and struts between them. */
    private void habitatWindows() {
        for (int i = 0; i < 20; i++) {
            double a = i * Math.PI / 10 + .157;
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.frame(
                    new float[] {-si, co, 0},
                    new float[] {co, si, 0},
                    new float[] {0, 0, 1},
                    co * 3.36f,
                    si * 3.36f,
                    0);
            for (int q = -1; q <= 1; q += 2) {
                if (r.nextInt(3) > 0) {
                    k.block(
                            -.28f,
                            .28f,
                            q * 1.15f - .2f,
                            q * 1.15f + .2f,
                            0,
                            .09f,
                            0,
                            r.nextInt(3) == 0 ? GLASS : WARM);
                }
            }
            if (i % 4 == 0) {
                k.block(-.3f, .3f, -4.6f, 4.6f, .2f, .55f, .12f, STEEL);
            }
            k.reset();
        }
    }

    /** A docking node and a pair of solar wings. e is the end: -1 or 1. */
    private void habitatEnd(int e) {
        k.tube(0, 0, Math.min(e * 5.8f, e * 8), Math.max(e * 5.8f, e * 8), 1.5f, 1.5f, 14, STEEL2);
        k.shell(
                0,
                Kit.BRICK,
                new float[][] {h(e * 8.7f - 1.2f, 1.9f, 1.9f, 1.9f, 0), h(e * 8.7f + 1.2f, 1.9f, 1.9f, 1.9f, 0)},
                (x, y, z) -> k.facet % 2 == 0 ? WHITE2 : STEEL);
        k.hoop(0, 0, e * 10.3f - .45f, e * 10.3f + .45f, 1.35f, 1.35f, .9f, 14, AMBER, BLACK, STEEL);
        k.tube(0, 0, e * 10.2f - .1f, e * 10.2f + .1f, .88f, .88f, 14, e > 0 ? GLASS : BLACK);
        k.bar(new float[] {0, e * 3.4f, 0}, new float[] {0, e * 13, 0}, .22f, STEEL);
        for (int q = -1; q <= 1; q += 2) {
            k.box(q * 1.75f, e * 8.9f, 0, 1.45f, 3.6f, .07f, c(.035f, .07f, .20f));
            k.box(q * 1.75f, e * 8.9f, 0, 1.52f, .07f, .12f, WHITE2);
            for (int i = -1; i <= 1; i += 2) {
                k.box(q * 1.75f, e * 8.9f + i * 3.6f, 0, 1.52f, .08f, .12f, WHITE2);
                k.box(q * 1.75f, e * 8.9f + i * 1.8f, 0, 1.5f, .04f, .1f, STEEL);
            }
            for (int i = -1; i <= 1; i++) {
                k.box(q * 1.75f + i * .97f, e * 8.9f, 0, .035f, 3.6f, .1f, STEEL);
            }
        }
        k.light(0, e * 13.2f, 0, .22f, RED);
    }
}
