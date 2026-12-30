package io.github.lionblaze55.cobaltwing.render;

import static io.github.lionblaze55.cobaltwing.render.Capital.*;
import static io.github.lionblaze55.cobaltwing.render.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.Kit.c;
import static io.github.lionblaze55.cobaltwing.render.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.Kit.lit;
import static io.github.lionblaze55.cobaltwing.render.Kit.s;

import io.github.lionblaze55.cobaltwing.core.Hulls;
import java.util.Random;

/**
 * Everything bigger than a fighter and smaller than a dreadnought: the convoy's freighters, the Hollow's frigates,
 * generators and citadel, and what floats around the shipyard. One unit is UNIT meters, as in the dreadnought, so the
 * hull detail in the shader comes out at the same size on all of them.
 */
final class Structures {
    private Structures() {}

    static final float UNIT = 2.5f;
    /** Where the freighter's and the frigate's engines end: x, y, z and radius, in units. */
    static final float[][] FREIGHTER_NOZZLES = {
        {2.7f, 1.3f, 16.6f, 1.25f},
        {-2.7f, 1.3f, 16.6f, 1.25f},
        {2.7f, -1.5f, 16.6f, 1.25f},
        {-2.7f, -1.5f, 16.6f, 1.25f}
    };

    static final float[][] FRIGATE_NOZZLES = {{4.2f, -.6f, 25.4f, 2.1f}, {-4.2f, -.6f, 25.4f, 2.1f}};

    // Your side builds in off-white and cobalt over dark machinery, with amber where hands and cranes go.
    private static final float[] WHITE = c(.60f, .63f, .68f),
            WHITE2 = c(.42f, .45f, .51f),
            STEEL = c(.23f, .25f, .30f),
            STEEL2 = c(.15f, .165f, .20f),
            BLACK = c(.06f, .065f, .08f);
    private static final float[] COBALT = c(.10f, .24f, .60f),
            COBALT2 = c(.07f, .15f, .38f),
            AMBER = c(.66f, .38f, .09f),
            GLASS = lit(.45f, .85f, 1.35f),
            WARM = lit(1.5f, 1.15f, .75f),
            RED = {1.4f, .15f, .08f, 1},
            DRIVE = lit(.35f, .8f, 1.6f);
    private static final float[][] YARD = {STEEL, STEEL2, STEEL2, BLACK, WHITE2, COBALT2, {.9f, .55f, .2f, .5f}};

    /** A cargo container, clamped at both ends. Its frame's Y points away from the spine. */
    private static void container(Kit k, Random r, float z, float w, float t, float l, float[] col, float[] dark) {
        k.shell(
                0,
                Kit.SLAB,
                new float[][] {
                    h(z - l, w * .9f, t * .9f, t * .9f, 0),
                    h(z - l + .35f, w, t, t, 0),
                    h(z + l - .35f, w, t, t, 0),
                    h(z + l, w * .9f, t * .9f, t * .9f, 0)
                },
                (x, y, q) -> k.facet == 0 || k.facet == 2 ? col : dark);
        // Ribs, as on any container
        for (float q = z - l + .9f; q < z + l - .5f; q += .85f) {
            k.block(-w * .6f, w * .6f, q - .16f, q + .16f, t, t + .13f, .04f, dark);
            for (int e = -1; e <= 1; e += 2) {
                k.box(e * w, 0, q, .09f, t * .42f, .14f, dark);
            }
        }
        for (int e = -1; e <= 1; e += 2) {
            k.box(0, 0, z + e * l, w * .55f, t * .5f, .12f, STEEL2);
            k.box(w * .7f, t * .6f, z + e * (l - .2f), .12f, .12f, .12f, AMBER);
        }
        k.block(-w * .3f, w * .3f, z - .5f, z + .5f, t + .1f, t + .3f, .08f, STEEL);
    }

    /** The freighters of Convoy Home: a cockpit block, a long open spine hung with cargo, and a big engine section. */
    static Gfx.Mesh freighter() {
        final Kit k = new Kit();
        final Random r = new Random(12);
        k.pal = YARD;
        // The spine: a keel tube inside a square truss.
        k.tube(0, 0, -8, 10, .75f, .75f, 10, STEEL2);
        for (int x = -1; x <= 1; x += 2) {
            for (int y = -1; y <= 1; y += 2) {
                k.bar(new float[] {x * 1.35f, y * 1.35f, -8}, new float[] {x * 1.35f, y * 1.35f, 10}, .2f, STEEL);
                k.bar(
                        new float[] {x * .4f, y * .95f, -7},
                        new float[] {x * .4f, y * .95f, 9.5f},
                        .11f,
                        x * y > 0 ? AMBER : WHITE2);
            }
        }
        for (int i = 0; i < 9; i++) {
            float z = -8 + i * 2, f = i % 2 == 0 ? 1 : -1;
            for (int e = -1; e <= 1; e += 2) {
                k.bar(new float[] {e * 1.35f, -f * 1.35f, z}, new float[] {e * 1.35f, f * 1.35f, z + 2}, .11f, STEEL);
                k.bar(new float[] {-f * 1.35f, e * 1.35f, z}, new float[] {f * 1.35f, e * 1.35f, z + 2}, .11f, STEEL);
            }
        }
        // The racks, and what they carry. No two of the bays are loaded the same.
        for (int i = 0; i < 4; i++) {
            float z = -7.6f + i * 5.7f;
            k.box(0, 0, z, 6.9f, .34f, .3f, WHITE2);
            k.box(0, 0, z, .34f, 4.6f, .3f, WHITE2);
            for (int e = -1; e <= 1; e += 2) {
                k.box(e * 7, 0, z, .3f, 1.5f, .42f, WHITE);
                k.box(0, e * 4.7f, z, 1.5f, .3f, .42f, WHITE);
                k.light(e * 7.4f, 0, z, .17f, e < 0 ? RED : WARM);
                k.bar(new float[] {e * 6.6f, .3f, z}, new float[] {e * .4f, 4.4f, z}, .14f, STEEL);
                k.bar(new float[] {e * 6.6f, -.3f, z}, new float[] {e * .4f, -4.4f, z}, .14f, STEEL);
            }
        }
        float[][] load = {COBALT, WHITE, AMBER, WHITE, COBALT, WHITE, WHITE, COBALT},
                shade = {COBALT2, WHITE2, c(.42f, .24f, .07f), WHITE2, COBALT2, WHITE2, WHITE2, COBALT2};
        for (int i = 0; i < 3; i++) {
            float z = -4.75f + i * 5.7f;
            for (int e = -1; e <= 1; e += 2) { // Containers on either side, lying against the truss
                int n = i * 2 + (e + 1) / 2;
                k.frame(new float[] {0, -e, 0}, new float[] {e, 0, 0}, new float[] {0, 0, 1}, e * 4.15f, 0, 0);
                container(k, r, z, 1.95f, 2.35f, 2.35f, load[n], shade[n]);
                k.reset();
            }
            if (i != 1) {
                k.frame(new float[] {1, 0, 0}, new float[] {0, 1, 0}, new float[] {0, 0, 1}, 0, 3.05f, 0);
                container(k, r, z, 1.75f, 1.35f, 2.35f, load[6 + i / 2], shade[6 + i / 2]);
                k.reset();
            } else {
                k.block(-1.2f, 1.2f, z - 1.4f, z + 1.4f, 1.3f, 2.1f, .3f, STEEL);
                k.tube(0, 2.9f, z - 1.9f, z + 1.9f, .85f, .85f, 12, WHITE);
                k.bands(0, 2.9f, z - 1.2f, z + 1.2f, .95f, 3, STEEL2);
            }
            // Fuel tanks slung below
            for (int e = -1; e <= 1; e += 2) {
                k.body(
                        e * 1.15f,
                        new float[][] {
                            s(z - 2.3f, .5f, .5f, .5f, -2.75f, 2),
                            s(z - 1.7f, 1.08f, 1.08f, 1.08f, -2.75f, 2),
                            s(z + 1.7f, 1.08f, 1.08f, 1.08f, -2.75f, 2),
                            s(z + 2.3f, .5f, .5f, .5f, -2.75f, 2)
                        },
                        14,
                        (x, y, q) -> Math.abs(q - z) > 1.9f ? WHITE2 : WHITE);
            }
            for (int e = -1; e <= 1; e += 2) {
                k.bands(e * 1.15f, -2.75f, z - .9f, z + .9f, 1.13f, 2, AMBER);
            }
        }
        // The cockpit block: a blunt wedge with a raised bridge, set off from the cargo by a collar.
        k.tube(0, 0, -9, -7.8f, 2, 2, 12, STEEL2);
        k.hoop(0, 0, -8.8f, -8.2f, 2.5f, 2.5f, 1.9f, 12, AMBER, BLACK, STEEL);
        k.shell(
                0,
                Kit.CHINE,
                new float[][] {
                    h(-17, 1.1f, .35f, .45f, -.25f),
                    h(-15.8f, 2.4f, .95f, .95f, -.2f),
                    h(-13, 3.5f, 1.75f, 1.5f, -.1f),
                    h(-10, 3.7f, 2, 1.8f, 0),
                    h(-8.9f, 2.9f, 1.7f, 1.5f, 0)
                },
                (x, y, z) -> k.facet == 0
                        ? WHITE
                        : k.facet == 1
                                ? (z < -13.6f ? COBALT : WHITE)
                                : k.facet == 2 ? BLACK : k.facet == 3 ? WHITE2 : STEEL2);
        k.shell(
                0,
                Kit.SLAB,
                new float[][] {
                    h(-14.4f, .8f, .25f, .5f, 1.5f),
                    h(-13.4f, 1.35f, .95f, .6f, 1.7f),
                    h(-10.8f, 1.5f, 1.15f, .6f, 1.8f),
                    h(-9.8f, 1.1f, .7f, .6f, 1.8f)
                },
                (x, y, z) -> k.facet == 1 && z < -12.5f ? COBALT2 : k.facet == 0 ? WHITE : WHITE2);
        // The bridge windows
        for (int i = -2; i <= 2; i++) {
            k.box(i * .44f, 2.02f, -14.02f + Math.abs(i) * .05f, .17f, .2f, .3f, GLASS);
        }
        for (int e = -1; e <= 1; e += 2) {
            for (int i = 0; i < 3; i++) {
                k.box(e * (1.36f + i * .04f), 2.05f, -12.9f + i * .85f, .1f, .16f, .28f, GLASS);
            }
            // Docking collars
            k.frame(new float[] {0, 0, 1}, new float[] {0, 1, 0}, new float[] {e, 0, 0}, 0, -.1f, -11.4f);
            k.tube(0, 0, 3.4f, 4.4f, 1, .95f, 12, STEEL);
            k.hoop(0, 0, 4.2f, 4.65f, 1.15f, 1.15f, .8f, 12, AMBER, BLACK, STEEL);
            k.tube(0, 0, 4.2f, 4.35f, .78f, .78f, 12, BLACK);
            k.reset();
            k.box(e * 1.2f, -.55f, -16.5f, .3f, .14f, .4f, WARM);
            k.box(e * 2.6f, .95f, -11.6f, .7f, .14f, 1.1f, STEEL);
            k.bar(new float[] {e * 1.7f, .4f, -16.2f}, new float[] {e * 1.9f, .3f, -18.6f}, .07f, STEEL);
        }
        Machinery.dish(k, .2f, 2.9f, -10.6f, .95f, 1);
        k.bar(new float[] {-.7f, 2.8f, -10.8f}, new float[] {-.8f, 5.2f, -10.3f}, .06f, STEEL);
        k.light(-.8f, 5.2f, -10.3f, .13f, RED);
        // The engine section: a drum of machinery in armor, with radiators that glow at the root.
        k.tube(0, 0, 9.4f, 10.4f, 2.6f, 2.6f, 14, STEEL2);
        k.shell(
                0,
                Kit.SLAB,
                new float[][] {
                    h(10, 3.6f, 2.1f, 2.1f, 0),
                    h(11, 4.9f, 3, 3, 0),
                    h(14.2f, 5.1f, 3.1f, 3.1f, 0),
                    h(15.2f, 4.5f, 2.6f, 2.6f, 0)
                },
                (x, y, z) -> k.facet == 0
                        ? WHITE2
                        : k.facet == 1 ? COBALT : k.facet == 2 ? WHITE : k.facet == 3 ? STEEL : STEEL2);
        Machinery.field(k, r, -2.9f, 2.9f, 11.2f, 14.1f, 3.05f, 1.3f, .6f);
        k.frame(new float[] {1, 0, 0}, new float[] {0, -1, 0}, new float[] {0, 0, 1}, 0, 0, 0);
        Machinery.field(k, r, -2.9f, 2.9f, 11.2f, 14.1f, 3.05f, 1.3f, .6f);
        k.reset();
        for (int e = -1; e <= 1; e += 2) {
            k.box(e * 5.1f, 0, 12.6f, .16f, .75f, 1.2f, STEEL2);
            for (int i = 0; i < 4; i++) {
                k.box(e * 5.25f, 0, 11.75f + i * .56f, .08f, .62f, .1f, YARD[6]);
            }
            for (int u = -1; u <= 1; u += 2) { // Four radiators in an X
                k.blade(
                        new float[][] {b(e * 3.9f, u * 2.4f, 10.8f, 14.8f, .2f), b(e * 7.8f, u * 6, 12.2f, 15.6f, .08f)
                        },
                        new float[][] {STEEL},
                        null,
                        false);
                k.bar(new float[] {e * 4, u * 2.6f, 11}, new float[] {e * 7.9f, u * 6.05f, 12.2f}, .13f, WHITE);
                k.bar(new float[] {e * 4, u * 2.6f, 12.9f}, new float[] {e * 7.8f, u * 6.05f, 14}, .1f, YARD[6]);
                k.light(e * 8, u * 6.15f, 14, .16f, e < 0 ? RED : WARM);
            }
        }
        for (float[] n : FREIGHTER_NOZZLES) {
            k.nozzle(n[0], n[1], n[2], n[3], STEEL2, DRIVE);
            k.bands(n[0], n[1], n[2] - 1.5f, n[2] - .5f, n[3] * 1.02f, 2, WHITE2);
        }
        return k.build();
    }

    /** A Hollow frigate: the dreadnought's little sister, with a forked bow and a broken crown. */
    static Gfx.Mesh frigate() {
        final Kit k = new Kit();
        final Random r = new Random(5);
        k.pal = PALETTE;
        k.shell(
                0,
                EDGE,
                new float[][] {
                    h(-15, 4, 1.6f, 2, 0),
                    h(-10, 6.4f, 2.8f, 3, 0),
                    h(6, 7.6f, 3.4f, 3.6f, 0),
                    h(19, 7, 3.2f, 3.4f, 0),
                    h(22.5f, 5.6f, 2.4f, 2.6f, 0)
                },
                (x, y, z) -> k.facet == 0
                        ? PLATE
                        : k.facet == 1 ? ARMOR : k.facet == 2 ? DARK : k.facet == 3 ? PLATE2 : DARK);
        for (int e = -1; e <= 1; e += 2) {
            // The prongs
            k.shell(
                    e * 4.1f,
                    EDGE,
                    new float[][] {
                        h(-31, .2f, .2f, .25f, -.4f),
                        h(-24, 1.5f, 1, 1.2f, -.2f),
                        h(-14, 2.6f, 1.9f, 2, 0),
                        h(-8, 2.4f, 1.6f, 2, 0)
                    },
                    (x, y, z) -> k.facet == 0
                            ? ARMOR
                            : k.facet == 1
                                    ? (z < -20 ? ARMOR2 : PLATE)
                                    : k.facet == 2 ? (z < -14 ? EMBER : DARK) : PLATE2);
            k.blade(
                    new float[][] {
                        b(e * 6.6f, .4f, 2, 21, .9f), b(e * 13, -1.4f, 11, 23, .5f), b(e * 17.5f, 1.8f, 19, 26, .12f)
                    },
                    new float[][] {PLATE, ARMOR},
                    EMBER,
                    false);
            k.blade(
                    new float[][] {b(e * 6, -1.6f, 6, 18, .7f), b(e * 10.5f, -7.5f, 15, 21, .12f)},
                    new float[][] {ARMOR2},
                    EMBER,
                    false);
            k.shell(
                    e * 4.1f,
                    RIDGE,
                    new float[][] {h(-7, 1.2f, .3f, 1.2f, 3), h(-5, 1.5f, 1.5f, 1.4f, 3), h(9, 1.5f, 1.5f, 1.2f, 3.2f)},
                    (x, y, z) -> k.facet == 1 ? ARMOR2 : PLATE2);
            Machinery.field(k, r, e * 4.1f - .85f, e * 4.1f + .85f, -4.6f, 8.6f, 4.6f, 1.6f, .7f);
            Machinery.field(k, r, e > 0 ? .5f : -2.4f, e > 0 ? 2.4f : -.5f, -7, 8, 3.05f, 1.4f, .5f);
            for (int i = 0; i < 4; i++) {
                float z = -5 + i * 4.6f, w = 6.75f + i * .3f;
                k.box(e * w, .1f, z, .9f, .5f, .8f, PLATE);
                k.bar(new float[] {e * w, .1f, z}, new float[] {e * (w + 2.6f), .4f, z - .6f}, .16f, DARK);
            }
            k.box(e * 5.4f, 2, 14, .5f, .12f, 3.4f, EMBER);
        }
        k.box(0, .2f, -15.1f, 2.6f, .5f, .2f, HOT);
        for (int i = -3; i <= 3; i++) {
            k.box(i * .75f, .2f, -15.3f, .14f, .7f, .2f, DARK);
        }
        // The tower and its crown
        k.shell(
                0,
                TIER,
                new float[][] {h(9.5f, 2.6f, 2.4f, 2, 4.4f), h(11.5f, 4, 2.6f, 2, 4.4f), h(19.5f, 4, 2.6f, 2, 4.4f)},
                (x, y, z) -> k.facet == 0 ? PLATE : k.facet == 1 ? ARMOR2 : PLATE2);
        k.shell(
                0,
                TIER,
                new float[][] {h(12, 1.6f, 1.6f, 1.2f, 8), h(13.4f, 2.5f, 1.6f, 1.2f, 8), h(18.5f, 2.5f, 1.6f, 1.2f, 8)
                },
                (x, y, z) -> k.facet == 0 ? ARMOR : k.facet == 1 ? ARMOR2 : PLATE);
        for (int i = -3; i <= 3; i++) {
            k.box(i * .42f, 8.3f, 12.4f, .14f, .22f, .5f, HOT);
        }
        for (int e = -1; e <= 1; e += 2) {
            k.blade(
                    new float[][] {
                        b(e * 2.3f, 8.6f, 13.5f, 18.5f, .4f),
                        b(e * 5.2f, 13, 16.5f, 20, .25f),
                        b(e * 6.6f, 17, 19.5f, 21.3f, .06f)
                    },
                    new float[][] {PLATE, ARMOR},
                    EMBER,
                    false);
            Machinery.wall(k, e, e * 4);
            Machinery.field(k, r, 2.8f, 5.8f, 12, 19, 0, 1.6f, .4f);
            k.reset();
        }
        k.blade(
                new float[][] {b(0, 9.4f, 14.5f, 18.6f, .35f), b(0, 20, 19.4f, 21.2f, .06f)},
                new float[][] {ARMOR},
                EMBER,
                false);
        Machinery.dish(k, 0, 6.7f, 10.6f, .7f, 1);
        k.blade(
                new float[][] {b(0, -2.8f, 4, 21, .9f), b(0, -7.6f, 13, 22, .5f), b(0, -11.5f, 20, 24, .1f)},
                new float[][] {PLATE2, ARMOR},
                EMBER,
                false);
        for (float[] n : FRIGATE_NOZZLES) {
            k.hoop(n[0], n[1], 20.5f, 24.4f, 2.9f, 2.6f, 2.1f, 16, ARMOR, DARK, PLATE2);
            k.nozzle(n[0], n[1], n[2], n[3], DARK, lit(1.5f, .5f, .18f));
        }
        return k.build();
    }

    /** Stands the kit up: what is built along Z from here on rises along Y. */
    private static void upright(Kit k) {
        k.frame(new float[] {1, 0, 0}, new float[] {0, 0, -1}, new float[] {0, 1, 0}, 0, 0, 0);
    }

    /** Turns the kit to face outward from the axis at an angle: X runs around, Y points out and Z runs down. */
    private static void facing(Kit k, double a, float out, float y) {
        float co = (float) Math.cos(a), si = (float) Math.sin(a);
        k.frame(new float[] {-si, 0, co}, new float[] {co, 0, si}, new float[] {0, -1, 0}, co * out, y, si * out);
    }

    /** A generator: a violet coil held between two claws. */
    static Gfx.Mesh generator() {
        final Kit k = new Kit();
        final Random r = new Random(8);
        k.pal = PALETTE;
        final float[] arc = lit(1.2f, .35f, .95f);
        upright(k);
        k.tube(0, 0, -5, 5, 2.4f, 2.4f, 16, arc);
        for (int i = -3; i <= 3; i++) {
            k.hoop(
                    0,
                    0,
                    i * 1.45f - .3f,
                    i * 1.45f + .3f,
                    3.5f,
                    3.5f,
                    2.3f,
                    16,
                    i % 2 == 0 ? PLATE : ARMOR2,
                    DARK,
                    PLATE2);
        }
        for (int e = -1; e <= 1; e += 2) {
            k.body(
                    0,
                    new float[][] {
                        s(e * 5, 4.6f, 4.6f, 4.6f, 0, 2),
                        s(e * 6.4f, 5.4f, 5.4f, 5.4f, 0, 2),
                        s(e * 8, 3.6f, 3.6f, 3.6f, 0, 2),
                        s(e * 9.6f, 1.2f, 1.2f, 1.2f, 0, 2)
                    },
                    8,
                    (x, y, z) -> Math.abs(z) < 5.8f ? PLATE2 : Math.abs(z) < 7.3f ? ARMOR : PLATE);
            k.tube(0, 0, Math.min(e * 9, e * 12.5f), Math.max(e * 9, e * 12.5f), .28f, .28f, 6, DARK);
            k.light(0, 0, e * 12.6f, .4f, arc);
        }
        k.reset();
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + .4;
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            facing(k, a, 6.2f, 0);
            k.shell(
                    0,
                    Kit.BRICK,
                    new float[][] {
                        h(-6, .7f, .5f, .6f, -.4f),
                        h(-3.5f, 1.2f, 1, .8f, .4f),
                        h(3.5f, 1.2f, 1, .8f, .4f),
                        h(6, .7f, .5f, .6f, -.4f)
                    },
                    (x, y, z) -> k.facet == 0 ? ARMOR : k.facet == 1 ? PLATE : PLATE2);
            k.block(-.25f, .25f, -2.8f, 2.8f, 1.4f, 1.55f, 0, arc);
            k.reset();
            for (int e = -1; e <= 1; e += 2) {
                k.bar(
                        new float[] {co * 5.4f, e * 3.4f, si * 5.4f},
                        new float[] {co * 3.4f, e * 2.9f, si * 3.4f},
                        .35f,
                        PLATE2);
                k.bar(
                        new float[] {co * 6.8f, e * 5.6f, si * 6.8f},
                        new float[] {co * 9.6f, e * 8.2f, si * 9.6f},
                        .3f,
                        ARMOR);
                k.light(co * 9.8f, e * 8.4f, si * 9.8f, .3f, EMBER);
            }
        }
        return k.build();
    }

    /**
     * A Hollow stronghold with eight sides, stacked in tiers that keep to a ball of radius R (which is what you collide
     * with). The big one is the citadel, with a claw on its roof for the core; the small ones ring it.
     */
    static Gfx.Mesh fortress(final float R, boolean citadel) {
        final Kit k = new Kit();
        final Random r = new Random(citadel ? 21 : 22);
        k.pal = PALETTE;
        final int sides = 8;
        float turn = (float) Math.PI / 8;
        float[][] tiers = citadel ? Hulls.CITADEL_TIERS : Hulls.FORT_TIERS;
        for (int t = 0; t + 1 < tiers.length; t++) {
            final float y0 = tiers[t][0] * R,
                    y1 = tiers[t + 1][0] * R,
                    w0 = tiers[t][1] * R,
                    w1 = tiers[t + 1][1] * R,
                    wide = Math.max(w0, w1),
                    wall = y1 - y0,
                    mid = (y0 + y1) / 2;
            final boolean band = citadel ? t == 4 : t == 2;
            final int tt = t;
            // Each tier is an upright drum of eight walls, set back from the one below or above it.
            float out = band ? wide : wide * .985f;
            upright(k);
            k.body(
                    0,
                    new float[][] {s(y0 + .02f, out, out, out, 0, 2), s(y1 - .02f, out, out, out, 0, 2)},
                    sides,
                    (x, y, z) -> tt % 2 == 0 ? PLATE2 : PLATE);
            k.reset();
            float face = out * (float) Math.cos(Math.PI / sides), half = out * (float) Math.sin(Math.PI / sides);
            for (int i = 0; i < sides; i++) {
                // The body's corners sit half a step around, so its walls face these ways.
                double a = (i + 1) * 2 * Math.PI / sides;
                facing(k, a, face, mid);
                if (band) {
                    k.block(-half * .96f, half * .96f, -wall * .3f, wall * .3f, 0, .5f, .2f, ARMOR2);
                    k.block(-half * .9f, half * .9f, -wall * .10f, wall * .10f, .5f, .62f, 0, EMBER);
                    for (int q = -3; q <= 3; q++) {
                        k.block(
                                q * half * .27f - .35f,
                                q * half * .27f + .35f,
                                -wall * .34f,
                                wall * .34f,
                                0,
                                1.1f,
                                .2f,
                                PLATE);
                    }
                } else {
                    Machinery.field(
                            k,
                            r,
                            -half * .9f,
                            half * .9f,
                            -wall * .42f,
                            wall * .42f,
                            0,
                            citadel ? 9.5f : 4.4f,
                            citadel ? 1.8f : 1);
                    k.block(-half * .98f, half * .98f, wall * .43f, wall * .5f, 0, .7f, .2f, ARMOR2);
                }
                k.reset();
                // The corners
                double c = a + Math.PI / sides;
                facing(k, c, out, mid);
                k.shell(
                        0,
                        Kit.BRICK,
                        new float[][] {h(-wall * .5f, .7f, .5f, .7f, 0), h(wall * .5f, .7f, .5f, .7f, 0)},
                        (x, y, z) -> ARMOR);
                if (t % 2 == 0) {
                    k.block(-.12f, .12f, -wall * .36f, wall * .36f, .5f, .6f, 0, EMBER);
                }
                k.reset();
            }
            // The roof of the tier, where it steps in
            float inner = t + 2 < tiers.length ? Math.max(tiers[t + 1][1], tiers[t + 2][1]) * R : 0;
            if (inner > 0 && inner < wide - 2) {
                for (int i = 0; i < sides; i++) {
                    double a = (i + 1) * 2 * Math.PI / sides;
                    float co = (float) Math.cos(a),
                            si = (float) Math.sin(a),
                            f0 = inner * (float) Math.cos(Math.PI / sides) + .4f,
                            f1 = face - .8f;
                    if (f1 - f0 > 1) {
                        k.frame(new float[] {-si, 0, co}, new float[] {0, 1, 0}, new float[] {co, 0, si}, 0, y1, 0);
                        Machinery.field(k, r, -inner * .34f, inner * .34f, f0, f1, 0, citadel ? 5.5f : 3.4f, 1.4f);
                        k.reset();
                    }
                }
            }
        }
        // Spires: a crown standing out from the widest band, and spikes above and below.
        for (int i = 0; i < sides; i++) {
            double a = (i + 1.5) * 2 * Math.PI / sides;
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.frame(new float[] {co, 0, si}, new float[] {0, 1, 0}, new float[] {-si, 0, co}, 0, 0, 0);
            if (citadel) {
                k.blade(
                        new float[][] {
                            b(R * .97f, -R * .1f, -3, 3, 1.6f),
                            b(R * 1.12f, R * .12f, -2, 2.4f, 1),
                            b(R * 1.16f, R * (i % 2 == 0 ? .62f : .42f), -.4f, .6f, .2f)
                        },
                        new float[][] {PLATE, ARMOR},
                        EMBER,
                        false);
                k.blade(
                        new float[][] {
                            b(R * .93f, -R * .16f, -2.4f, 2.4f, 1.2f),
                            b(R * .98f, -R * (i % 2 == 0 ? .7f : .5f), -.4f, .4f, .2f)
                        },
                        new float[][] {ARMOR2},
                        EMBER,
                        false);
            } else if (i % 2 == 0) {
                k.blade(
                        new float[][] {b(R * .93f, -R * .1f, -1.4f, 1.4f, .7f), b(R * 1.2f, R * .7f, -.3f, .4f, .12f)},
                        new float[][] {ARMOR},
                        EMBER,
                        false);
            }
            k.reset();
        }
        upright(k);
        k.body(
                0,
                new float[][] {
                    s(-R * (citadel ? 1.55f : 1.5f), .15f, .15f, .15f, 0, 2),
                    s(-R * .9f, R * .2f, R * .2f, R * .2f, 0, 2)
                },
                8,
                (x, y, z) -> ARMOR2);
        k.reset();
        if (citadel) { // Four claws around the core, which floats at 205 meters
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + turn;
                float co = (float) Math.cos(a), si = (float) Math.sin(a);
                k.frame(new float[] {co, 0, si}, new float[] {0, 1, 0}, new float[] {-si, 0, co}, 0, 0, 0);
                k.blade(
                        new float[][] {
                            b(11, 65, -3, 3, 1.4f),
                            b(20.5f, 76, -2.4f, 2.4f, 1.2f),
                            b(20, 90, -1.6f, 1.6f, .8f),
                            b(13, 101, -.3f, .4f, .2f)
                        },
                        new float[][] {PLATE, ARMOR, ARMOR},
                        EMBER,
                        false);
                k.reset();
            }
            upright(k);
            k.hoop(0, 0, 66.6f, 68, 9, 8, 5.5f, 16, ARMOR, EMBER, PLATE2);
            k.reset();
        }
        return k.build();
    }

    /**
     * What floats around the shipyard, about 12 units from the middle to either end: a crane, half a ship, a habitat.
     */
    static Gfx.Mesh yard(int which) {
        final Kit k = new Kit();
        final Random r = new Random(30 + which);
        k.pal = YARD;
        if (which == 0) { // A crane: a triangular truss with a cab on rails and a hook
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
                        new float[][] {h(e * 11.6f - .9f, 1.7f, 1.9f, 1.4f, 0), h(e * 11.6f + .9f, 1.7f, 1.9f, 1.4f, 0)
                        },
                        (x, y, z) -> k.facet % 2 == 0 ? WHITE2 : STEEL);
                k.light(0, 2.2f, e * 11.6f, .22f, RED);
            }
            k.shell(
                    0,
                    Kit.SLAB,
                    new float[][] {
                        h(1.6f, 1.5f, 1, 1, -1.9f), h(2.4f, 1.9f, 1.3f, 1.2f, -1.9f), h(5.4f, 1.9f, 1.3f, 1.2f, -1.9f)
                    },
                    (x, y, z) -> k.facet == 0 ? AMBER : k.facet == 1 ? AMBER : STEEL);
            k.box(0, -1.7f, 1.8f, 1.1f, .35f, .35f, GLASS);
            for (int e = -1; e <= 1; e += 2) {
                k.bar(new float[] {e * .5f, -3, 4}, new float[] {e * .5f, -7.5f, 4}, .06f, STEEL2);
                k.box(e * 1.6f, -.8f, 3.9f, .3f, .4f, 1, STEEL2);
            }
            k.box(0, -7.8f, 4, 1.2f, .3f, .5f, AMBER);
            k.bar(new float[] {0, -8, 4}, new float[] {0, -9.3f, 4}, .2f, STEEL);
            k.bar(new float[] {0, -9.3f, 4}, new float[] {.9f, -9, 4}, .2f, STEEL);
        } else if (which == 1) { // A ship on the stocks: ribs along a keel, with the plating done at one end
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
            for (int i = 0; i < 26; i++) { // Hull plates, thinning out toward the bow
                double a = r.nextFloat() * 6.28;
                float z = 10.6f - r.nextFloat() * r.nextFloat() * 17,
                        f = (z + 10) / 2.6f,
                        w = 2.2f + 2.9f * (float) Math.sin((f + 1.4) / 9 * 2.4),
                        co = (float) Math.cos(a),
                        si = (float) Math.sin(a);
                k.frame(
                        new float[] {-si, co, 0},
                        new float[] {co, si, 0},
                        new float[] {0, 0, 1},
                        co * w,
                        si * w * .86f,
                        z);
                k.block(-1.15f, 1.15f, -1.2f, 1.2f, .1f, .3f, .1f, i % 5 == 0 ? COBALT : i % 2 == 0 ? WHITE2 : WHITE);
                k.reset();
            }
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
            // The scaffold and its work lights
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
        } else { // A habitat: a banded drum between docking nodes, with solar wings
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
            for (int e = -1; e <= 1; e += 2) {
                k.tube(0, 0, Math.min(e * 5.8f, e * 8), Math.max(e * 5.8f, e * 8), 1.5f, 1.5f, 14, STEEL2);
                k.shell(
                        0,
                        Kit.BRICK,
                        new float[][] {h(e * 8.7f - 1.2f, 1.9f, 1.9f, 1.9f, 0), h(e * 8.7f + 1.2f, 1.9f, 1.9f, 1.9f, 0)
                        },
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
        return k.build();
    }
}
