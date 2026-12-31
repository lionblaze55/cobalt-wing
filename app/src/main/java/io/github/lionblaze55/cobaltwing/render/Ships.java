package io.github.lionblaze55.cobaltwing.render;

import static io.github.lionblaze55.cobaltwing.render.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.Kit.on;
import static io.github.lionblaze55.cobaltwing.render.Kit.s;
import static io.github.lionblaze55.cobaltwing.render.Kit.seams;

import io.github.lionblaze55.cobaltwing.content.PaintJob;

/**
 * The seven ship models. Each one is assembled from a few kinds of solid part: bodies, wings, tubes and
 * engine bells. Colors are set per face, so paint has crisp edges, and normals are worked out at the end,
 * so curved parts shade smoothly while real edges stay sharp.
 *
 * Forward is -Z, up is +Y, and a ship is about 11 units long.
 */
public final class Ships {
    /** Where each ship's engines end, by shape: x, y, z and radius. The exhaust rings start there too. */
    static final float[][][] NOZZLES = {
        {{0, .1f, 5.7f, .74f}},
        {},
        {{1.15f, .2f, 5.8f, .8f}, {-1.15f, .2f, 5.8f, .8f}},
        {{2, 0, 5.4f, .56f}, {-2, 0, 5.4f, .56f}},
        {},
        {{.9f, .1f, 5.7f, .62f}, {-.9f, .1f, 5.7f, .62f}},
        {},
        {},
        {{0, 0, 2.9f, .46f}},
        {{0, 0, 3.8f, .6f}},
        {{0, 0, 5.3f, .56f}}
    };

    private Ships() {}

    /**
     * Cobalt Squadron's ships are sharp-edged pale armor over dark machinery, with team paint (blue, or red for the red
     * team), and engines, guns and intakes that are things of their own. The Hollow's are dark blades with glowing
     * edges. None of them is shaped like an airplane.
     */
    public static Gfx.Mesh build(int shape, int team, PaintJob job) {
        Kit k = new Kit();
        Palette c = new Palette(shape >= 8, team == 1, job);
        switch (shape) {
            case 2 -> bulwark(k, c);
            case 3 -> talon(k, c);
            case 5 -> broadside(k, c);
            case 8 -> HollowShips.drone(k, c);
            case 9 -> HollowShips.raider(k, c);
            case 10 -> HollowShips.hunter(k, c);
            default -> {
                shape = 0;
                dart(k, c);
            }
        }
        for (float[] e : NOZZLES[shape]) {
            k.nozzle(e[0], e[1], e[2], e[3], c.D, c.G);
        }
        return k.build();
    }

    /** A glazed canopy with frames across it at the given places and one along the top. */
    private static void canopy(Kit k, Palette c, float[][] st, float... frames) {
        final float[] glass = c.GLASS, frame = c.D;
        k.body(0, seams(st, frames), 12, (x, y, z) -> on(z, frames) || k.facet == 2 ? frame : glass);
    }

    /** A blade with a dark line across its first piece, part of the way along. */
    private static void lined(
            Kit k, float[][] sec, float[][] cols, float[] lead, boolean mirror, float at, float[] line) {
        float[] a = sec[0], b = sec[1];
        float len = (float) Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1])), e = .035f / len;
        float[][] out = new float[sec.length + 2][], oc = new float[cols.length + 2][];
        out[0] = a;
        for (int i = 0; i < 2; i++) {
            float f = at + (i == 0 ? -e : e);
            float[] q = new float[5];
            for (int j = 0; j < 5; j++) {
                q[j] = a[j] + (b[j] - a[j]) * f;
            }
            out[1 + i] = q;
        }
        System.arraycopy(sec, 1, out, 3, sec.length - 1);
        oc[0] = cols[0];
        oc[1] = line;
        oc[2] = cols[0];
        System.arraycopy(cols, 1, oc, 3, cols.length - 1);
        k.blade(out, oc, lead, mirror);
    }

    /** A missile on its rail, nose at z0. */
    private static void missile(Kit k, Palette c, float x, float y, final float z0, float rail) {
        final float[] P = c.P, W = c.W, D = c.D;
        k.body(
                x,
                new float[][] {
                    s(z0, .03f, .03f, .03f, y, 2),
                    s(z0 + .7f, .2f, .2f, .2f, y, 2),
                    s(z0 + 1, .22f, .22f, .22f, y, 2),
                    s(z0 + 2.6f, .22f, .22f, .22f, y, 2),
                    s(z0 + 3.1f, .22f, .22f, .22f, y, 2),
                    s(z0 + 3.3f, .13f, .13f, .13f, y, 2)
                },
                8,
                (px, py, pz) -> pz < z0 + 1 ? P : pz > z0 + 2.6f ? D : W);
        for (int i = 0; i < 4; i++) {
            k.roll(45 + i * 90, x, y, 0);
            k.blade(
                    new float[][] {b(.2f, 0, z0 + 2.5f, z0 + 3.2f, .02f), b(.46f, 0, z0 + 2.9f, z0 + 3.25f, .01f)},
                    new float[][] {D},
                    null,
                    false);
        }
        k.reset();
        if (rail != 0) {
            k.box(x, y + rail * .3f, z0 + 1.7f, .05f, .12f, .7f, c.M);
        }
    }

    /**
     * DART: a needle of a cockpit in front of one great engine, with three fins. Shaped like the thing it is named for.
     */
    private static void dart(Kit k, Palette c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, P = c.P, G = c.G, H = c.H;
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
                (x, y, z) -> on(z, -6, -2.3f)
                        ? D
                        : z < -7.6f
                                ? P
                                : k.facet == 2 ? (z > -5 && z < -2.3f ? G : D) : k.facet >= 3 ? S : z > -2.3f ? M : W);
        canopy(
                k,
                c,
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
        // The engine: air goes in through a ring around the fuselage.
        k.hoop(0, .1f, -1.1f, .7f, 1.02f, 1.12f, .88f, 18, W, D, P);
        k.frontCap = D;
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
                (x, y, z) -> on(z, 1.5f, 3.4f) ? D : z > 3.4f ? H : z > 2.5f && z < 3.1f ? P : y < -.25f ? S : W);
        k.bands(0, .1f, 3.8f, 4.4f, 1.0f, 1, D);
        k.bands(0, .1f, 4.45f, 4.45f, .9f, 1, D);
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(90 + i * 120);
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.bar(
                    new float[] {co * .3f, .1f + si * .3f, -.5f},
                    new float[] {co * .93f, .1f + si * .93f, -.5f},
                    .05f,
                    D);
        }
        // A spine from the cockpit over the engine to the fin.
        k.shell(
                0,
                Kit.BRICK,
                new float[][] {
                    h(-1.7f, .1f, .06f, .1f, .56f),
                    h(-.9f, .2f, .16f, .3f, 1.02f),
                    h(1.2f, .22f, .14f, .2f, 1.2f),
                    h(2.6f, .14f, .08f, .1f, 1.16f)
                },
                (x, y, z) -> k.facet == 0 ? W : M);
        k.vents(0, 1.35f, -.6f, .9f, .13f, 4, 1, D);
        // Three fins: one up, two down and out, with a gun on each.
        lined(
                k,
                new float[][] {b(0, 1.12f, 1.6f, 4.9f, .13f), b(0, 2.5f, 3.4f, 5.9f, .07f), b(0, 3.6f, 5, 6.6f, .03f)},
                new float[][] {W, P},
                null,
                false,
                .5f,
                D);
        lined(
                k,
                new float[][] {
                    b(.9f, -.32f, .9f, 4.8f, .17f), b(3.5f, -1.45f, 3.3f, 5.8f, .09f), b(4.2f, -3, 5, 6.7f, .03f)
                },
                new float[][] {W, P},
                G,
                true,
                .45f,
                D);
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
                    (x, y, z) -> k.facet == 0 ? M : D);
            k.gun(e * 2.2f, -1.1f, -3.6f, 1.5f, .075f, D, M, G);
        }
        // A sensor under the nose
        k.body(
                0,
                new float[][] {
                    s(-7.2f, .03f, .03f, .03f, -.2f, 2),
                    s(-6.7f, .16f, .05f, .12f, -.16f, 2),
                    s(-6, .03f, .03f, .03f, -.2f, 2)
                },
                8,
                (x, y, z) -> D);
    }

    /**
     * TALON: a cockpit pod set back between two long booms. Each boom has a missile launcher at the front and an engine
     * at the back. The wings sweep forward.
     */
    private static void talon(Kit k, Palette c) {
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
                (x, y, z) -> on(z, -3.4f, 1.2f)
                        ? D
                        : z < -4.9f
                                ? P
                                : k.facet == 2 ? (z > -3.4f && z < 1.2f ? G : D) : k.facet >= 3 ? S : z > 1.2f ? M : W);
        canopy(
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
        lined(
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
            missile(k, c, e * 6.3f, .02f, -2.7f, 0);
            missile(k, c, e * 4, -.62f, -1, 1);
            k.gun(e * 1.3f, -.5f, -4.2f, -.4f, .075f, D, M, G);
            k.box(e * 1.3f, -.34f, .3f, .2f, .17f, .9f, M);
        }
    }

    /**
     * BROADSIDE: a broad armored wedge under bent wings. Each wing carries two heavy cannons, one above the other, at
     * the bend.
     */
    private static void broadside(Kit k, Palette c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, P = c.P, G = c.G, H = c.H, A = c.A;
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
                (x, y, z) -> on(z, -3.6f, -1, 1.6f)
                        ? D
                        : z < -5.3f ? P : k.facet == 2 ? D : k.facet >= 3 ? S : z > 1.6f && z < 2.4f ? P : W);
        canopy(
                k,
                c,
                new float[][] {
                    s(-5, .1f, .04f, .04f, .24f, 3),
                    s(-4.3f, .5f, .22f, .2f, .34f, 3),
                    s(-3.2f, .62f, .32f, .2f, .5f, 3),
                    s(-2.2f, .6f, .3f, .2f, .62f, 3),
                    s(-1.6f, .3f, .1f, .1f, .7f, 3)
                },
                -3.8f,
                -2.7f);
        // An armored spine with an intake at the front and slats along the top.
        k.frontCap = D;
        k.shell(
                0,
                Kit.BRICK,
                seams(
                        new float[][] {
                            h(-1.2f, .62f, .26f, .3f, .92f), h(3, .66f, .3f, .3f, .98f), h(4.4f, .36f, .12f, .2f, .86f)
                        },
                        -.9f),
                (x, y, z) -> z < -.9f ? A : on(z, -.9f) ? D : k.facet == 0 ? W : M);
        k.vents(0, 1.3f, -.4f, 2.8f, .4f, 7, 1, D);
        k.bar(new float[] {.5f, 1.2f, 3.4f}, new float[] {.5f, 2.3f, 4.1f}, .03f, D);
        // Wings rise to a bend, then drop to the tips.
        lined(
                k,
                new float[][] {
                    b(1.5f, .3f, -.9f, 3.9f, .2f),
                    b(3.5f, 1.3f, -.3f, 3.7f, .17f),
                    b(5.3f, .1f, 1, 3.8f, .09f),
                    b(6.4f, -.75f, 2, 4, .04f)
                },
                new float[][] {W, W, P},
                G,
                true,
                .5f,
                D);
        for (int e = -1; e <= 1; e += 2) {
            final float gx = e * 3.5f, gy = 1.3f;
            k.frontCap = D;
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
                    (x, y, z) ->
                            on(z, -.3f, 1.9f) ? D : z > -.3f && z < .5f ? P : k.facet == 0 || k.facet == 4 ? M : S);
            k.gun(gx, gy + .34f, -5.8f, -1.4f, .11f, D, M, G);
            k.gun(gx, gy - .34f, -5.8f, -1.4f, .11f, D, M, G);
            k.box(gx, gy, -3.2f, .05f, .34f, .12f, D); // A brace between the barrels
            // Spent heat glows out of the back
            k.backCap = G;
            k.tube(gx, gy, 3.3f, 3.5f, .2f, .2f, 8, D);
            // Engines sit in housings either side of the tail.
            k.shell(
                    e * .9f,
                    Kit.BRICK,
                    new float[][] {
                        h(2.6f, .5f, .5f, .5f, .1f), h(3.4f, .74f, .7f, .66f, .1f), h(5.1f, .72f, .68f, .64f, .1f)
                    },
                    (x, y, z) -> k.facet == 0 ? M : z > 4.4f ? H : D);
        }
        // Keel
        k.blade(
                new float[][] {b(0, -.5f, 1.2f, 4.6f, .12f), b(0, -1.9f, 3.3f, 5.1f, .04f)},
                new float[][] {P},
                null,
                false);
        k.box(0, -.52f, -2.6f, .5f, .08f, .9f, D); // Sensor tray under the nose
    }

    /**
     * BULWARK: three overlapping shells of armor, a slit to see through, and a shield emitter ring held out ahead on
     * each side.
     */
    private static void bulwark(Kit k, Palette c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, P = c.P, G = c.G, H = c.H, A = c.A;
        final Paint armor = (x, y, z) -> k.facet == 2 ? M : k.facet >= 3 ? S : W;
        k.frontCap = M;
        k.shell(
                0,
                Kit.SLAB,
                seams(
                        new float[][] {
                            h(-5.9f, 1, .34f, .4f, 0), h(-5, 1.4f, .62f, .6f, .02f), h(-2.6f, 1.78f, .86f, .74f, .06f)
                        },
                        -5),
                (x, y, z) -> on(z, -5) ? D : z < -5 ? P : armor.at(x, y, z));
        k.frontCap = D;
        k.shell(
                0,
                Kit.SLAB,
                seams(new float[][] {h(-2.9f, 1.95f, 1, .82f, .08f), h(1.8f, 2.2f, 1.14f, .92f, .12f)}, .7f, 1.4f),
                (x, y, z) -> on(z, .7f, 1.4f) ? D : z > .7f && z < 1.4f && k.facet < 2 ? P : armor.at(x, y, z));
        k.frontCap = D;
        k.shell(
                0,
                Kit.SLAB,
                new float[][] {
                    h(1.5f, 2.36f, 1.26f, .98f, .14f), h(4, 2.36f, 1.24f, .98f, .14f), h(5.1f, 1.9f, .95f, .8f, .14f)
                },
                (x, y, z) -> k.facet == 0 ? S : armor.at(x, y, z));
        // The slit: glass behind thick bars.
        k.body(
                0,
                new float[][] {
                    s(-5.3f, .6f, .1f, .1f, .5f, 4),
                    s(-4.7f, 1.02f, .2f, .15f, .66f, 4),
                    s(-3.7f, 1.1f, .22f, .15f, .84f, 4),
                    s(-3.2f, .7f, .08f, .1f, .92f, 4)
                },
                12,
                (x, y, z) -> c.GLASS);
        for (int i = -2; i <= 2; i++) {
            k.bar(new float[] {i * .42f, .6f, -5.25f}, new float[] {i * .46f, 1.05f, -3.3f}, .055f, M);
        }
        // A hatch, slats over the engines and an aerial.
        k.box(0, 1.24f, -1.2f, .5f, .05f, .5f, M);
        k.box(0, 1.3f, -1.2f, .32f, .04f, .32f, D);
        for (int e = -1; e <= 1; e += 2) {
            k.vents(e * 1.1f, 1.42f, 2, 3.8f, .6f, 6, 1, D);
        }
        k.bar(new float[] {-1.5f, 1.3f, .6f}, new float[] {-1.5f, 2.6f, 1.2f}, .035f, D);
        // Two cannons under the prow
        for (int e = -1; e <= 1; e += 2) {
            k.gun(e * .95f, -.52f, -6.7f, -3.6f, .1f, D, M, G);
            k.box(e * .95f, -.56f, -3.2f, .3f, .2f, .8f, M);
        }
        k.blade(
                new float[][] {b(2.1f, .05f, -.9f, 1.7f, .3f), b(3.75f, .05f, -.5f, 1.3f, .26f)},
                new float[][] {W},
                null,
                true);
        for (int e = -1; e <= 1; e += 2) {
            final float ax = e * 3.75f;
            // Skirt armor down each side.
            k.frame(new float[] {0, 1, 0}, new float[] {e, 0, 0}, new float[] {0, 0, 1}, e * 2.3f, 0, 0);
            k.plate(new float[][] {{-.95f, -2.2f}, {.5f, -2.6f}, {.5f, 3.9f}, {-.6f, 4.4f}}, 0, .16f, .08f, M, W, S);
            k.reset();
            for (int i = 0; i < 3; i++) {
                k.box(e * 2.48f, -.6f, -1.4f + i * .42f, .02f, .2f, .1f, A);
            }
            // The emitter arm: a stub out from the hull, a boom forward, and the ring.
            k.frontCap = D;
            k.backCap = G;
            k.shell(
                    ax,
                    Kit.BRICK,
                    seams(
                            new float[][] {
                                h(-2.5f, .3f, .3f, .3f, .05f),
                                h(-.6f, .36f, .36f, .36f, .05f),
                                h(1.5f, .36f, .36f, .36f, .05f),
                                h(2, .22f, .22f, .22f, .05f)
                            },
                            -1.6f,
                            -.9f),
                    (x, y, z) -> on(z, -1.6f, -.9f) ? D : z > -1.6f && z < -.9f ? P : k.facet == 0 ? W : M);
            k.hoop(
                    ax,
                    .05f,
                    -3.9f,
                    -2.5f,
                    .96f,
                    1.04f,
                    .72f,
                    16,
                    W,
                    new float[] {G[0] * .6f, G[1] * .6f, G[2] * .6f, .7f},
                    P);
            k.bands(ax, .05f, -3.2f, -3.2f, 1.06f, 1, P);
            for (int i = 0; i < 4; i++) {
                double a = Math.toRadians(45 + i * 90);
                float co = (float) Math.cos(a), si = (float) Math.sin(a);
                k.bar(
                        new float[] {ax + co * .2f, .05f + si * .2f, -2.7f},
                        new float[] {ax + co * .76f, .05f + si * .76f, -2.7f},
                        .04f,
                        D);
            }
            k.light(ax, .05f, -2.9f, .2f, G);
            // Tail fins, up and down.
            k.blade(
                    new float[][] {b(e * 2.25f, .6f, 2.3f, 4.9f, .14f), b(e * 3, 2.2f, 3.8f, 5.4f, .05f)},
                    new float[][] {P, W},
                    null,
                    false);
            k.blade(
                    new float[][] {b(e * 2.25f, -.4f, 2.7f, 4.9f, .12f), b(e * 2.8f, -1.6f, 4, 5.3f, .04f)},
                    new float[][] {M},
                    null,
                    false);
            k.tube(e * 1.15f, .2f, 4.5f, 5.3f, .95f, .9f, 14, D);
            k.bands(e * 1.15f, .2f, 4.75f, 5.1f, .98f, 2, H);
        }
    }
}
