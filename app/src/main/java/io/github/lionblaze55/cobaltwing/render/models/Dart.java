package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.on;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.s;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.seams;

/**
 * The Dart: a needle of a cockpit in front of one great engine, with three fins. Shaped like the thing it is named for.
 */
final class Dart extends ShipModel {
    Dart(Kit k, Palette c) {
        super(k, c);
    }

    @Override
    void build() {
        fuselage();
        engine();
        spine();
        fins();
        sensor();
    }

    /** A needle, with the cockpit in it. */
    private void fuselage() {
        k.shell(
                0,
                Kit.CHINE,
                seams(
                        new float[][] {
                            h(-9.4f, .03f, .025f, .025f, 0),
                            h(-7.6f, .2f, .15f, .12f, 0),
                            h(-6, .36f, .25f, .2f, 0),
                            h(-4.2f, .56f, .37f, .3f, .02f),
                            h(-2.4f, .7f, .47f, .38f, .05f),
                            h(-1, .6f, .45f, .4f, .08f),
                            h(.4f, .42f, .4f, .4f, .1f)
                        },
                        -6,
                        -2.3f),
                (x, y, z) -> {
                    if (on(z, -6, -2.3f)) {
                        return DARK;
                    }
                    if (z < -7.6f) {
                        return PAINT;
                    }
                    return switch (k.facet) {
                        case -1, 0, 1 -> z > -2.3f ? METAL : HULL;
                        case 2 -> z > -5 && z < -2.3f ? GLOW : DARK;
                        default -> SHADE;
                    };
                });
        canopy(
                new float[][] {
                    s(-5.4f, .05f, .04f, .04f, .26f, 2),
                    s(-4.5f, .3f, .27f, .2f, .33f, 2),
                    s(-3.3f, .41f, .42f, .25f, .43f, 2),
                    s(-2.3f, .41f, .42f, .25f, .5f, 2),
                    s(-1.4f, .27f, .22f, .2f, .54f, 2),
                    s(-.9f, .05f, .04f, .04f, .52f, 2)
                },
                -3.9f,
                -2.7f);
    }

    /** Air goes in through a ring around the fuselage. */
    private void engine() {
        k.hoop(0, .1f, -1.1f, .7f, 1.02f, 1.12f, .88f, 18, HULL, DARK, PAINT);
        k.frontCap = DARK;
        k.body(
                0,
                seams(
                        new float[][] {
                            s(-.2f, .7f, .7f, .7f, .1f, 2),
                            s(.7f, 1.1f, 1.1f, 1.1f, .1f, 2),
                            s(2.6f, 1.1f, 1.1f, 1.1f, .1f, 2),
                            s(3.4f, 1.04f, 1.04f, 1.04f, .1f, 2),
                            s(4.3f, .9f, .9f, .9f, .1f, 2),
                            s(5, .74f, .74f, .74f, .1f, 2)
                        },
                        1.5f,
                        3.4f),
                16,
                (x, y, z) -> on(z, 1.5f, 3.4f)
                        ? DARK
                        : z > 3.4f ? HOT : z > 2.5f && z < 3.1f ? PAINT : y < -.25f ? SHADE : HULL);
        k.bands(0, .1f, 3.8f, 4.4f, 1.0f, 1, DARK);
        k.bands(0, .1f, 4.45f, 4.45f, .9f, 1, DARK);
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(90 + i * 120);
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.bar(
                    new float[] {co * .3f, .1f + si * .3f, -.5f},
                    new float[] {co * .93f, .1f + si * .93f, -.5f},
                    .05f,
                    DARK);
        }
    }

    /** From the cockpit over the engine to the fin. */
    private void spine() {
        k.shell(
                0,
                Kit.BRICK,
                new float[][] {
                    h(-1.7f, .1f, .06f, .1f, .56f),
                    h(-.9f, .2f, .16f, .3f, 1.02f),
                    h(1.2f, .22f, .14f, .2f, 1.2f),
                    h(2.6f, .14f, .08f, .1f, 1.16f)
                },
                k.stripes(HULL, METAL));
        k.vents(0, 1.35f, -.6f, .9f, .13f, 4, 1, DARK);
    }

    /** One up, two down and out, with a gun on each of those. */
    private void fins() {
        lined(
                new float[][] {b(0, 1.12f, 1.6f, 4.9f, .13f), b(0, 2.5f, 3.4f, 5.9f, .07f), b(0, 3.6f, 5, 6.6f, .03f)},
                new float[][] {HULL, PAINT},
                null,
                false,
                .5f,
                DARK);
        lined(
                new float[][] {
                    b(.9f, -.32f, .9f, 4.8f, .17f), b(3.5f, -1.45f, 3.3f, 5.8f, .09f), b(4.2f, -3, 5, 6.7f, .03f)
                },
                new float[][] {HULL, PAINT},
                GLOW,
                true,
                .45f,
                DARK);
        for (int e = -1; e <= 1; e += 2) {
            k.shell(
                    e * 2.2f,
                    Kit.BRICK,
                    new float[][] {
                        h(1.0f, .12f, .12f, .12f, -1.08f),
                        h(1.6f, .25f, .22f, .22f, -1.1f),
                        h(3.7f, .25f, .22f, .22f, -1.1f),
                        h(4.3f, .13f, .1f, .1f, -1.1f)
                    },
                    k.stripes(METAL, DARK));
            k.gun(e * 2.2f, -1.1f, -3.6f, 1.5f, .075f, DARK, METAL, GLOW);
        }
    }

    /** Under the nose. */
    private void sensor() {
        k.body(
                0,
                new float[][] {
                    s(-7.2f, .03f, .03f, .03f, -.2f, 2),
                    s(-6.7f, .16f, .05f, .12f, -.16f, 2),
                    s(-6, .03f, .03f, .03f, -.2f, 2)
                },
                8,
                (x, y, z) -> DARK);
    }
}
