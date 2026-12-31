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
final class Talon {
    private Talon() {}

    static void build(Kit k, Palette c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, P = c.P, G = c.G, H = c.H;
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
                        return D;
                    }
                    if (z < -4.9f) {
                        return P;
                    }
                    return switch (k.facet) {
                        case -1, 0, 1 -> z > 1.2f ? M : W;
                        case 2 -> z > -3.4f && z < 1.2f ? G : D;
                        default -> S;
                    };
                });
        Ships.canopy(
                k,
                c,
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
        k.vents(0, .66f, 1.5f, 2.9f, .2f, 4, 1, D);
        k.bar(new float[] {0, .6f, 3.2f}, new float[] {0, 1.5f, 3.9f}, .03f, D); // Aerial
        // The plates that join the pod to the booms.
        float[][] shoulder = {{.5f, -1.5f}, {1.75f, -.9f}, {1.75f, 3.3f}, {.45f, 3.7f}};
        for (int e = -1; e <= 1; e += 2) {
            k.frame(new float[] {e, 0, 0}, new float[] {0, 1, 0}, new float[] {0, 0, 1}, 0, 0, 0);
            k.plate(shoulder, -.16f, .14f, .1f, M, W, S);
        }
        k.reset();
        for (int e = -1; e <= 1; e += 2) {
            final float bx = e * 2;
            // Launcher: four missiles look out of the front.
            k.frontCap = D;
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
                    (x, y, z) -> on(z, -5.9f) ? D : z < -5.9f ? P : k.facet == 0 ? W : k.facet == 4 ? S : M);
            for (int i = 0; i < 4; i++) {
                k.tube(
                        bx + (i % 2 == 0 ? -.19f : .19f),
                        -.04f + (i < 2 ? .19f : -.19f),
                        -6.95f,
                        -6.68f,
                        .02f,
                        .13f,
                        8,
                        P);
            }
            k.tube(bx, -.04f, -3.4f, .4f, .2f, .24f, 8, D); // The beam
            k.box(bx, .2f, -1.6f, .09f, .06f, 1.5f, W);
            // Engine: an open intake, a painted band and a hot end.
            k.hoop(bx, 0, -.1f, .9f, .6f, .7f, .5f, 14, W, D, P);
            k.frontCap = D;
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
                    (x, y, z) -> on(z, 3.3f) ? D : z > 3.3f ? H : z > 2.2f && z < 2.8f ? P : y < -.2f ? S : W);
            k.bands(bx, 0, 3.75f, 4.3f, .68f, 1, D);
            k.vents(bx, .7f, 1.2f, 2, .16f, 3, 1, D);
        }
        // Wings sweep forward from the engines, tips turned down, with a missile on each tip and one underneath.
        Ships.lined(
                k,
                new float[][] {
                    b(2.55f, 0, 1.1f, 4.5f, .16f), b(4.6f, -.12f, -.5f, 2.5f, .1f), b(6.3f, -.25f, -1.9f, .1f, .04f)
                },
                new float[][] {W, P},
                G,
                true,
                .5f,
                D);
        k.blade(
                new float[][] {b(6.3f, -.25f, -1.7f, .1f, .04f), b(6.7f, -1.4f, -.9f, .5f, .02f)},
                new float[][] {P},
                G,
                true);
        k.blade(
                new float[][] {b(2.2f, .58f, 2.5f, 4.8f, .09f), b(3.15f, 2.3f, 4.1f, 5.4f, .03f)},
                new float[][] {P, W},
                null,
                true);
        for (int e = -1; e <= 1; e += 2) {
            Ships.missile(k, c, e * 6.3f, .02f, -2.7f, 0);
            Ships.missile(k, c, e * 4, -.62f, -1, 1);
            k.gun(e * 1.3f, -.5f, -4.2f, -.4f, .075f, D, M, G);
            k.box(e * 1.3f, -.34f, .3f, .2f, .17f, .9f, M);
        }
    }
}
