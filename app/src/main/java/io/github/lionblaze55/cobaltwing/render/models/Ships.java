package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.on;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.s;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.seams;

import io.github.lionblaze55.cobaltwing.content.PaintJob;
import io.github.lionblaze55.cobaltwing.render.Gfx;

/**
 * The seven ship models: yours in a file each, the Hollow's in HollowShips. Each one is assembled from a few kinds of solid part: bodies, wings, tubes and
 * engine bells. Colors are set per face, so paint has crisp edges, and normals are worked out at the end,
 * so curved parts shade smoothly while real edges stay sharp.
 *
 * Forward is -Z, up is +Y, and a ship is about 11 units long.
 */
public final class Ships {
    /** Where each ship's engines end, by shape: x, y, z and radius. The exhaust rings start there too. */
    public static final float[][][] NOZZLES = {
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
            case 2 -> Bulwark.build(k, c);
            case 3 -> Talon.build(k, c);
            case 5 -> Broadside.build(k, c);
            case 8 -> HollowShips.drone(k, c);
            case 9 -> HollowShips.raider(k, c);
            case 10 -> HollowShips.hunter(k, c);
            default -> {
                shape = 0;
                Dart.build(k, c);
            }
        }
        for (float[] e : NOZZLES[shape]) {
            k.nozzle(e[0], e[1], e[2], e[3], c.D, c.G);
        }
        return k.build();
    }

    /** A glazed canopy with frames across it at the given places and one along the top. */
    static void canopy(Kit k, Palette c, float[][] st, float... frames) {
        final float[] glass = c.GLASS, frame = c.D;
        k.body(0, seams(st, frames), 12, (x, y, z) -> on(z, frames) || k.facet == 2 ? frame : glass);
    }

    /** A blade with a dark line across its first piece, part of the way along. */
    static void lined(Kit k, float[][] sec, float[][] cols, float[] lead, boolean mirror, float at, float[] line) {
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
    static void missile(Kit k, Palette c, float x, float y, final float z0, float rail) {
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
}
