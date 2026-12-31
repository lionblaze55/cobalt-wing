package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.on;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.s;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.seams;

/**
 * The Broadside: a broad armored wedge under bent wings. Each wing carries two heavy cannons, one above the other, at
 * the bend.
 */
final class Broadside extends ShipModel {
    Broadside(Kit k, Palette c) {
        super(k, c);
    }

    @Override
    void build() {
        hull();
        spine();
        wings();
        cannonsAndEngines();
        keel();
    }

    /** The wedge, and the cockpit in it. */
    private void hull() {
        k.shell(
                0,
                Kit.SLAB,
                seams(
                        new float[][] {
                            h(-6.1f, .55f, .1f, .12f, 0),
                            h(-5.3f, .85f, .3f, .26f, 0),
                            h(-3.6f, 1.2f, .52f, .4f, .02f),
                            h(-1, 1.6f, .74f, .52f, .06f),
                            h(1.6f, 1.74f, .8f, .56f, .08f),
                            h(3.7f, 1.6f, .76f, .56f, .08f),
                            h(4.9f, 1.25f, .58f, .5f, .08f)
                        },
                        -3.6f,
                        -1,
                        1.6f),
                (x, y, z) -> {
                    if (on(z, -3.6f, -1, 1.6f)) {
                        return DARK;
                    }
                    if (z < -5.3f) {
                        return PAINT;
                    }
                    return switch (k.facet) {
                        case -1, 0, 1 -> z > 1.6f && z < 2.4f ? PAINT : HULL;
                        case 2 -> DARK;
                        default -> SHADE;
                    };
                });
        canopy(
                new float[][] {
                    s(-5, .1f, .04f, .04f, .24f, 3),
                    s(-4.3f, .5f, .22f, .2f, .34f, 3),
                    s(-3.2f, .62f, .32f, .2f, .5f, 3),
                    s(-2.2f, .6f, .3f, .2f, .62f, 3),
                    s(-1.6f, .3f, .1f, .1f, .7f, 3)
                },
                -3.8f,
                -2.7f);
    }

    /** Armored, with an intake at the front and slats along the top. */
    private void spine() {
        k.frontCap = DARK;
        k.shell(
                0,
                Kit.BRICK,
                seams(
                        new float[][] {
                            h(-1.2f, .62f, .26f, .3f, .92f), h(3, .66f, .3f, .3f, .98f), h(4.4f, .36f, .12f, .2f, .86f)
                        },
                        -.9f),
                (x, y, z) -> z < -.9f ? MARK : on(z, -.9f) ? DARK : k.facet == 0 ? HULL : METAL);
        k.vents(0, 1.3f, -.4f, 2.8f, .4f, 7, 1, DARK);
        k.bar(new float[] {.5f, 1.2f, 3.4f}, new float[] {.5f, 2.3f, 4.1f}, .03f, DARK);
    }

    /** They rise to a bend, then drop to the tips. */
    private void wings() {
        lined(
                new float[][] {
                    b(1.5f, .3f, -.9f, 3.9f, .2f),
                    b(3.5f, 1.3f, -.3f, 3.7f, .17f),
                    b(5.3f, .1f, 1, 3.8f, .09f),
                    b(6.4f, -.75f, 2, 4, .04f)
                },
                new float[][] {HULL, HULL, PAINT},
                GLOW,
                true,
                .5f,
                DARK);
    }

    /** Two cannons in a housing at the bend of each wing, and an engine either side of the tail. */
    private void cannonsAndEngines() {
        for (int e = -1; e <= 1; e += 2) {
            final float gx = e * 3.5f, gy = 1.3f;
            k.frontCap = DARK;
            k.shell(
                    gx,
                    Kit.BRICK,
                    seams(
                            new float[][] {
                                h(-1.8f, .34f, .56f, .56f, gy),
                                h(-1.1f, .46f, .7f, .7f, gy),
                                h(2.5f, .46f, .7f, .7f, gy),
                                h(3.4f, .28f, .4f, .4f, gy)
                            },
                            -.3f,
                            1.9f),
                    (x, y, z) -> on(z, -.3f, 1.9f)
                            ? DARK
                            : z > -.3f && z < .5f ? PAINT : k.facet == 0 || k.facet == 4 ? METAL : SHADE);
            k.gun(gx, gy + .34f, -5.8f, -1.4f, .11f, DARK, METAL, GLOW);
            k.gun(gx, gy - .34f, -5.8f, -1.4f, .11f, DARK, METAL, GLOW);
            k.box(gx, gy, -3.2f, .05f, .34f, .12f, DARK); // A brace between the barrels
            // Spent heat glows out of the back
            k.backCap = GLOW;
            k.tube(gx, gy, 3.3f, 3.5f, .2f, .2f, 8, DARK);
            // Engines sit in housings either side of the tail.
            k.shell(
                    e * .9f,
                    Kit.BRICK,
                    new float[][] {
                        h(2.6f, .5f, .5f, .5f, .1f), h(3.4f, .74f, .7f, .66f, .1f), h(5.1f, .72f, .68f, .64f, .1f)
                    },
                    (x, y, z) -> k.facet == 0 ? METAL : z > 4.4f ? HOT : DARK);
        }
    }

    /** The fin below, and a sensor tray under the nose. */
    private void keel() {
        k.blade(
                new float[][] {b(0, -.5f, 1.2f, 4.6f, .12f), b(0, -1.9f, 3.3f, 5.1f, .04f)},
                new float[][] {PAINT},
                null,
                false);
        k.box(0, -.52f, -2.6f, .5f, .08f, .9f, DARK); // Sensor tray under the nose
    }
}
