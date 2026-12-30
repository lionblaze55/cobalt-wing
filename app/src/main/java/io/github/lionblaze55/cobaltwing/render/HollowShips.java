package io.github.lionblaze55.cobaltwing.render;

import static io.github.lionblaze55.cobaltwing.render.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.Kit.lit;
import static io.github.lionblaze55.cobaltwing.render.Kit.on;
import static io.github.lionblaze55.cobaltwing.render.Kit.s;
import static io.github.lionblaze55.cobaltwing.render.Kit.seams;

/** The enemy's three ships: dark blades with glowing edges. */
final class HollowShips {
    private HollowShips() {}

    /** DRONE: an eye in a faceted shell, gripped by three curved claws that close in ahead of it. */
    static void drone(Kit k, Palette c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, E = c.E;
        k.crease = .93f;
        k.frontCap = E;
        k.body(
                0,
                seams(
                        new float[][] {
                            s(-1.5f, .82f, .82f, .82f, 0, 2),
                            s(-.9f, 1.3f, 1.3f, 1.3f, 0, 2),
                            s(.2f, 1.5f, 1.5f, 1.5f, 0, 2),
                            s(1.4f, 1.2f, 1.2f, 1.2f, 0, 2),
                            s(2.3f, .66f, .66f, .66f, 0, 2)
                        },
                        .2f),
                8,
                (x, y, z) -> on(z, .2f) ? E : z < -.9f ? D : y < -.3f ? S : W);
        k.crease = .64f;
        k.hoop(0, 0, -1.78f, -1.45f, .9f, .96f, .52f, 12, D, D, D);
        k.light(0, 0, -1.62f, .2f, lit(1.6f, .7f, .35f));
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(90 + i * 120);
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.bar(new float[] {co * 1.2f, si * 1.2f, .5f}, new float[] {co * 2.2f, si * 2.2f, .5f}, .12f, D);
            // Each claw is built lying down, pointing forward.
            k.frame(new float[] {0, 0, -1}, new float[] {co, si, 0}, new float[] {si, -co, 0}, 0, 0, 0);
            k.blade(
                    new float[][] {
                        b(-2.4f, .8f, -.4f, .4f, .1f),
                        b(-.6f, 2.2f, -1, .9f, .15f),
                        b(1.6f, 2.5f, -.8f, .7f, .11f),
                        b(3.5f, 2, -.42f, .32f, .07f),
                        b(4.8f, 1.2f, -.07f, .05f, .03f)
                    },
                    new float[][] {W, M, W, W},
                    E,
                    false);
            k.reset();
        }
    }

    /** RAIDER: a flat wedge with two jaws that reach out ahead of its nose and curl in. */
    static void raider(Kit k, Palette c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, E = c.E;
        k.shell(
                0,
                Kit.SPEAR,
                seams(
                        new float[][] {
                            h(-4.9f, .04f, .03f, .03f, 0),
                            h(-3.2f, .55f, .34f, .28f, 0),
                            h(-.4f, 1.3f, .62f, .5f, 0),
                            h(2.2f, 1.15f, .6f, .5f, 0),
                            h(3.9f, .64f, .5f, .48f, 0)
                        },
                        -.4f,
                        2.2f),
                (x, y, z) -> on(z, -.4f, 2.2f) ? E : k.facet == 0 ? M : k.facet == 1 ? W : k.facet == 2 ? S : D);
        for (int e = -1; e <= 1; e += 2) {
            // Eyes
            k.body(
                    e * .38f,
                    new float[][] {
                        s(-3, .03f, .02f, .02f, .27f, 2),
                        s(-2.4f, .15f, .08f, .04f, .33f, 2),
                        s(-1.5f, .2f, .09f, .04f, .44f, 2),
                        s(-1.2f, .03f, .02f, .02f, .47f, 2)
                    },
                    6,
                    (x, y, z) -> c.GLASS);
            k.body(
                    e * 1.05f,
                    new float[][] {
                        s(-.8f, .05f, .05f, .05f, -.26f, 2),
                        s(.2f, .3f, .24f, .24f, -.26f, 2),
                        s(2.6f, .32f, .26f, .26f, -.26f, 2),
                        s(3.4f, .16f, .14f, .14f, -.26f, 2)
                    },
                    6,
                    (x, y, z) -> D);
            // Tail spikes
            k.body(
                    e * 1.2f,
                    new float[][] {
                        s(2, .2f, .15f, .15f, .08f, 2),
                        s(4.4f, .12f, .1f, .1f, .08f, 2),
                        s(6.6f, .02f, .02f, .02f, .08f, 2)
                    },
                    6,
                    (x, y, z) -> z > 5.4f ? E : D);
        }
        k.blade(
                new float[][] {
                    b(1, 0, -1.7f, 2.4f, .22f),
                    b(3.5f, -.3f, -3.7f, -.3f, .18f),
                    b(4, -.42f, -5.7f, -3.3f, .11f),
                    b(3.3f, -.5f, -7.6f, -6.3f, .03f)
                },
                new float[][] {W, M, W},
                E,
                true);
        k.blade(
                new float[][] {b(.5f, .42f, .6f, 3.2f, .1f), b(1.6f, 1.9f, 2.7f, 4.1f, .03f)},
                new float[][] {W},
                E,
                true);
    }

    /** HUNTER: a spear with a prong either side and four blades swept forward around it. Aces fly these. */
    static void hunter(Kit k, Palette c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, E = c.E;
        final float[][] st = {
            h(-8.8f, .03f, .03f, .03f, 0),
            h(-6.6f, .22f, .18f, .16f, 0),
            h(-4.8f, .48f, .4f, .34f, 0),
            h(-2, .98f, .76f, .6f, 0),
            h(2, 1.3f, .94f, .74f, 0),
            h(4.3f, .9f, .66f, .58f, 0),
            h(5.3f, .54f, .46f, .44f, 0)
        };
        k.shell(
                0,
                Kit.SPEAR,
                seams(st, -2, 2),
                (x, y, z) ->
                        z < -6.6f || on(z, -2, 2) ? E : k.facet == 0 ? M : k.facet == 1 ? W : k.facet == 2 ? S : D);
        k.body(
                0,
                new float[][] {
                    s(-4.8f, .05f, .03f, .02f, .3f, 2),
                    s(-4.1f, .34f, .16f, .05f, .36f, 2),
                    s(-2.4f, .6f, .22f, .05f, .56f, 2),
                    s(-1.8f, .05f, .03f, .02f, .64f, 2)
                },
                6,
                (x, y, z) -> c.GLASS);
        for (int i = 0; i < 6; i++) { // A backbone that glows between its plates.
            float z = -1.2f + i * .9f,
                    f = z < 2 ? (z + 2) / 4 : 1 - (z - 2) / 2.3f * .3f,
                    top = z < 2 ? .76f + .18f * f : .94f * f;
            k.box(0, top, z, .2f, .07f, .3f, D);
            k.box(0, top + .03f, z + .43f, .1f, .04f, .09f, E);
        }
        for (int e = -1; e <= 1; e += 2) {
            k.body(
                    e * 1.55f,
                    new float[][] {
                        s(-7.4f, .03f, .03f, .03f, -.1f, 2),
                        s(-5.6f, .1f, .08f, .08f, -.1f, 2),
                        s(-1.5f, .2f, .16f, .16f, -.1f, 2),
                        s(1.2f, .36f, .3f, .3f, -.1f, 2),
                        s(3.9f, .38f, .32f, .32f, -.1f, 2),
                        s(4.8f, .18f, .16f, .16f, -.1f, 2)
                    },
                    6,
                    (x, y, z) -> z < -5.6f ? E : D);
            k.body(
                    e * .95f,
                    new float[][] {
                        s(4, .2f, .16f, .16f, .1f, 2),
                        s(5.6f, .12f, .1f, .1f, .1f, 2),
                        s(7.4f, .02f, .02f, .02f, .1f, 2)
                    },
                    6,
                    (x, y, z) -> z > 6.2f ? E : D);
        }
        for (int up = -1; up <= 1; up += 2) {
            k.blade(
                    new float[][] {
                        b(.9f, up * .3f, -2.9f, 3.4f, .18f),
                        b(2.6f, up * .84f, -4, .8f, .15f),
                        b(3.9f, up * 1.25f, -4.9f, -1.1f, .13f),
                        b(5.6f, up * 2.05f, -7.8f, -6.3f, .04f)
                    },
                    new float[][] {M, W, W},
                    E,
                    true);
        }
        k.blade(
                new float[][] {b(0, .86f, 1.5f, 4.6f, .12f), b(0, 2.7f, 4.1f, 5.5f, .03f)},
                new float[][] {W},
                E,
                false);
        k.blade(new float[][] {b(0, -.7f, 2, 4.6f, .1f), b(0, -1.9f, 4, 5.2f, .03f)}, new float[][] {S}, E, false);
    }
}
