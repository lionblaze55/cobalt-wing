package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.on;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.s;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.seams;

/**
 * The Talon: a cockpit pod set back between two long booms. Each boom has a missile launcher at the front and an engine
 * at the back. The wings sweep forward.
 */
final class Talon extends ShipModel {
    Talon(Kit k, Palette c) {
        super(k, c);
    }

    @Override
    void build() {
        pod();
        joints();
        booms();
        wings();
    }

    /** The cockpit, with an aerial behind it. */
    private void pod() {
        k.shell(
                0,
                Kit.CHINE,
                seams(
                        new float[][] {
                            h(-5.9f, .05f, .04f, .04f, 0),
                            h(-4.9f, .28f, .2f, .16f, 0),
                            h(-3.4f, .55f, .4f, .3f, .02f),
                            h(-1.2f, .78f, .56f, .42f, .05f),
                            h(1.2f, .8f, .58f, .46f, .06f),
                            h(3, .6f, .44f, .38f, .06f),
                            h(4.3f, .22f, .18f, .18f, .06f)
                        },
                        -3.4f,
                        1.2f),
                (x, y, z) -> {
                    if (on(z, -3.4f, 1.2f)) {
                        return DARK;
                    }
                    if (z < -4.9f) {
                        return PAINT;
                    }
                    return switch (k.facet) {
                        case -1, 0, 1 -> z > 1.2f ? METAL : HULL;
                        case 2 -> z > -3.4f && z < 1.2f ? GLOW : DARK;
                        default -> SHADE;
                    };
                });
        canopy(
                new float[][] {
                    s(-4.5f, .05f, .04f, .04f, .3f, 2),
                    s(-3.5f, .34f, .28f, .2f, .4f, 2),
                    s(-2.2f, .44f, .42f, .25f, .52f, 2),
                    s(-1, .44f, .4f, .25f, .58f, 2),
                    s(-.1f, .28f, .2f, .2f, .6f, 2),
                    s(.5f, .05f, .04f, .04f, .58f, 2)
                },
                -2.9f,
                -1.6f);
        k.vents(0, .66f, 1.5f, 2.9f, .2f, 4, 1, DARK);
        k.bar(new float[] {0, .6f, 3.2f}, new float[] {0, 1.5f, 3.9f}, .03f, DARK); // Aerial
    }

    /** The plates that join the pod to the booms. */
    private void joints() {
        float[][] shoulder = {{.5f, -1.5f}, {1.75f, -.9f}, {1.75f, 3.3f}, {.45f, 3.7f}};
        for (int e = -1; e <= 1; e += 2) {
            k.frame(new float[] {e, 0, 0}, new float[] {0, 1, 0}, new float[] {0, 0, 1}, 0, 0, 0);
            k.plate(shoulder, -.16f, .14f, .1f, METAL, HULL, SHADE);
        }
        k.reset();
    }

    /** Each has a launcher in front and an engine behind. */
    private void booms() {
        for (int e = -1; e <= 1; e += 2) {
            final float bx = e * 2;
            // Launcher: four missiles look out of the front.
            k.frontCap = DARK;
            k.shell(
                    bx,
                    Kit.BRICK,
                    seams(
                            new float[][] {
                                h(-6.7f, .42f, .42f, .42f, -.04f),
                                h(-3.9f, .44f, .44f, .44f, -.04f),
                                h(-3.3f, .26f, .28f, .28f, -.04f)
                            },
                            -5.9f),
                    (x, y, z) -> on(z, -5.9f)
                            ? DARK
                            : z < -5.9f ? PAINT : k.facet == 0 ? HULL : k.facet == 4 ? SHADE : METAL);
            for (int i = 0; i < 4; i++) {
                k.tube(
                        bx + (i % 2 == 0 ? -.19f : .19f),
                        -.04f + (i < 2 ? .19f : -.19f),
                        -6.95f,
                        -6.68f,
                        .02f,
                        .13f,
                        8,
                        PAINT);
            }
            k.tube(bx, -.04f, -3.4f, .4f, .2f, .24f, 8, DARK); // The beam
            k.box(bx, .2f, -1.6f, .09f, .06f, 1.5f, HULL);
            // Engine: an open intake, a painted band and a hot end.
            k.hoop(bx, 0, -.1f, .9f, .6f, .7f, .5f, 14, HULL, DARK, PAINT);
            k.frontCap = DARK;
            k.body(
                    bx,
                    seams(
                            new float[][] {
                                s(.4f, .5f, .5f, .5f, 0, 2),
                                s(1, .7f, .7f, .7f, 0, 2),
                                s(3.3f, .7f, .7f, .7f, 0, 2),
                                s(4.2f, .62f, .62f, .62f, 0, 2),
                                s(4.8f, .56f, .56f, .56f, 0, 2)
                            },
                            3.3f),
                    14,
                    (x, y, z) -> on(z, 3.3f)
                            ? DARK
                            : z > 3.3f ? HOT : z > 2.2f && z < 2.8f ? PAINT : y < -.2f ? SHADE : HULL);
            k.bands(bx, 0, 3.75f, 4.3f, .68f, 1, DARK);
            k.vents(bx, .7f, 1.2f, 2, .16f, 3, 1, DARK);
        }
    }

    /** They sweep forward from the engines, tips turned down, with a missile on each tip and one underneath. */
    private void wings() {
        lined(
                new float[][] {
                    b(2.55f, 0, 1.1f, 4.5f, .16f), b(4.6f, -.12f, -.5f, 2.5f, .1f), b(6.3f, -.25f, -1.9f, .1f, .04f)
                },
                new float[][] {HULL, PAINT},
                GLOW,
                true,
                .5f,
                DARK);
        k.blade(
                new float[][] {b(6.3f, -.25f, -1.7f, .1f, .04f), b(6.7f, -1.4f, -.9f, .5f, .02f)},
                new float[][] {PAINT},
                GLOW,
                true);
        k.blade(
                new float[][] {b(2.2f, .58f, 2.5f, 4.8f, .09f), b(3.15f, 2.3f, 4.1f, 5.4f, .03f)},
                new float[][] {PAINT, HULL},
                null,
                true);
        for (int e = -1; e <= 1; e += 2) {
            missile(e * 6.3f, .02f, -2.7f, 0);
            missile(e * 4, -.62f, -1, 1);
            k.gun(e * 1.3f, -.5f, -4.2f, -.4f, .075f, DARK, METAL, GLOW);
            k.box(e * 1.3f, -.34f, .3f, .2f, .17f, .9f, METAL);
        }
    }
}
