package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.on;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.s;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.seams;

/**
 * What the models of the fighters share: the kit they are built with, their colors, and a few parts more than one of them
 * has. Forward is -Z, up is +Y and right is +X. A loop over e from -1 to 1 does the left side and then the right.
 */
abstract class ShipModel {
    final Kit k;
    /** See Palette. */
    final float[] HULL, SHADE, DARK, METAL, PAINT, GLOW, HOT, MARK, EDGE, GLASS;

    ShipModel(Kit k, Palette c) {
        this.k = k;
        HULL = c.HULL;
        SHADE = c.SHADE;
        DARK = c.DARK;
        METAL = c.METAL;
        PAINT = c.PAINT;
        GLOW = c.GLOW;
        HOT = c.HOT;
        MARK = c.MARK;
        EDGE = c.EDGE;
        GLASS = c.GLASS;
    }

    abstract void build();

    /** A glazed canopy with frames across it at the given places and one along the top. */
    void canopy(float[][] st, float... frames) {
        k.body(0, seams(st, frames), 12, (x, y, z) -> on(z, frames) || k.facet == 2 ? DARK : GLASS);
    }

    /** A blade with a dark line across its first piece, part of the way along. */
    void lined(float[][] sec, float[][] cols, float[] lead, boolean mirror, float at, float[] line) {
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
    void missile(float x, float y, final float z0, float rail) {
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
                (px, py, pz) -> pz < z0 + 1 ? PAINT : pz > z0 + 2.6f ? DARK : HULL);
        for (int i = 0; i < 4; i++) {
            k.roll(45 + i * 90, x, y, 0);
            k.blade(
                    new float[][] {b(.2f, 0, z0 + 2.5f, z0 + 3.2f, .02f), b(.46f, 0, z0 + 2.9f, z0 + 3.25f, .01f)},
                    new float[][] {DARK},
                    null,
                    false);
        }
        k.reset();
        if (rail != 0) {
            k.box(x, y + rail * .3f, z0 + 1.7f, .05f, .12f, .7f, METAL);
        }
    }
}
