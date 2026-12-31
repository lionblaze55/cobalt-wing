package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Colors.*;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.c;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.s;

import io.github.lionblaze55.cobaltwing.render.Gfx;
import java.util.Random;

/** The freighters of Convoy Home: a cockpit block, a long open spine hung with cargo, and a big engine section. */
public final class Freighter {
    /** Where the engines end: x, y, z and radius, in units. */
    public static final float[][] NOZZLES = {
        {2.7f, 1.3f, 16.6f, 1.25f},
        {-2.7f, 1.3f, 16.6f, 1.25f},
        {2.7f, -1.5f, 16.6f, 1.25f},
        {-2.7f, -1.5f, 16.6f, 1.25f}
    };

    private final Kit k = new Kit();
    private final Random r = new Random(12);

    private Freighter() {
        k.pal = OURS;
    }

    public static Gfx.Mesh build() {
        Freighter f = new Freighter();
        f.spine();
        f.racks();
        f.cargo();
        f.cockpit();
        f.engines();
        return f.k.build();
    }

    /** A keel tube inside a square truss. */
    private void spine() {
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
    }

    /** What the cargo hangs on. */
    private void racks() {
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
    }

    /** Containers and tanks. No two of the bays are loaded the same. */
    private void cargo() {
        float[][] load = {COBALT, WHITE, AMBER, WHITE, COBALT, WHITE, WHITE, COBALT},
                shade = {COBALT2, WHITE2, c(.42f, .24f, .07f), WHITE2, COBALT2, WHITE2, WHITE2, COBALT2};
        for (int i = 0; i < 3; i++) {
            float z = -4.75f + i * 5.7f;
            for (int e = -1; e <= 1; e += 2) { // Containers on either side, lying against the truss
                int n = i * 2 + (e + 1) / 2;
                k.frame(new float[] {0, -e, 0}, new float[] {e, 0, 0}, new float[] {0, 0, 1}, e * 4.15f, 0, 0);
                container(z, 1.95f, 2.35f, 2.35f, load[n], shade[n]);
                k.reset();
            }
            if (i != 1) {
                k.frame(new float[] {1, 0, 0}, new float[] {0, 1, 0}, new float[] {0, 0, 1}, 0, 3.05f, 0);
                container(z, 1.75f, 1.35f, 2.35f, load[6 + i / 2], shade[6 + i / 2]);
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
    }

    /** A cargo container, clamped at both ends. Its frame's Y points away from the spine. */
    private void container(float z, float w, float t, float l, float[] col, float[] dark) {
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

    /** A blunt wedge with a raised bridge, set off from the cargo by a collar. */
    private void cockpit() {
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
                (x, y, z) -> switch (k.facet) {
                    case 0 -> WHITE;
                    case 1 -> z < -13.6f ? COBALT : WHITE;
                    case 2 -> BLACK;
                    case 3 -> WHITE2;
                    default -> STEEL2;
                });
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
    }

    /** A drum of machinery in armor, with radiators that glow at the root. */
    private void engines() {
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
                k.stripes(WHITE2, COBALT, WHITE, STEEL, STEEL2));
        Machinery.field(k, r, -2.9f, 2.9f, 11.2f, 14.1f, 3.05f, 1.3f, .6f);
        k.frame(new float[] {1, 0, 0}, new float[] {0, -1, 0}, new float[] {0, 0, 1}, 0, 0, 0);
        Machinery.field(k, r, -2.9f, 2.9f, 11.2f, 14.1f, 3.05f, 1.3f, .6f);
        k.reset();
        for (int e = -1; e <= 1; e += 2) {
            k.box(e * 5.1f, 0, 12.6f, .16f, .75f, 1.2f, STEEL2);
            for (int i = 0; i < 4; i++) {
                k.box(e * 5.25f, 0, 11.75f + i * .56f, .08f, .62f, .1f, OURS[6]);
            }
            for (int u = -1; u <= 1; u += 2) { // Four radiators in an X
                k.blade(
                        new float[][] {b(e * 3.9f, u * 2.4f, 10.8f, 14.8f, .2f), b(e * 7.8f, u * 6, 12.2f, 15.6f, .08f)
                        },
                        new float[][] {STEEL},
                        null,
                        false);
                k.bar(new float[] {e * 4, u * 2.6f, 11}, new float[] {e * 7.9f, u * 6.05f, 12.2f}, .13f, WHITE);
                k.bar(new float[] {e * 4, u * 2.6f, 12.9f}, new float[] {e * 7.8f, u * 6.05f, 14}, .1f, OURS[6]);
                k.light(e * 8, u * 6.15f, 14, .16f, e < 0 ? RED : WARM);
            }
        }
        for (float[] n : NOZZLES) {
            k.nozzle(n[0], n[1], n[2], n[3], STEEL2, DRIVE);
            k.bands(n[0], n[1], n[2] - 1.5f, n[2] - .5f, n[3] * 1.02f, 2, WHITE2);
        }
    }
}
