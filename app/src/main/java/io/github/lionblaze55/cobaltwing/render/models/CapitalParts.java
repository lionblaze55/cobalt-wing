package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Colors.*;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.c;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.lit;

import io.github.lionblaze55.cobaltwing.render.Gfx;

/** The parts of a dreadnought that can be shot off. Each is a mesh of its own. */
public final class CapitalParts {
    private CapitalParts() {}

    /** An engine bell, one unit in radius. When it is shot off, the cowl around it is left with a dark socket. */
    public static Gfx.Mesh engine() {
        Kit k = new Kit();
        float[] metal = c(.13f, .12f, .14f);
        k.nozzle(0, 0, .95f, .95f, metal, lit(1.5f, .5f, .18f));
        k.bands(0, 0, .05f, .62f, .99f, 3, c(.3f, .12f, .12f));
        for (int i = 0; i < 8; i++) {
            double a = i * .7854;
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.bar(new float[] {co * .78f, si * .78f, -.9f}, new float[] {co * 1.0f, si * 1.0f, .1f}, .05f, metal);
        }
        return k.build();
    }

    /** The reactor: a hot core in a cage. */
    public static Gfx.Mesh reactor() {
        Kit k = new Kit();
        float[] rib = c(.36f, .13f, .15f), frame = c(.16f, .15f, .19f);
        k.tube(0, 0, -.62f, .62f, .62f, .62f, 16, lit(1.4f, .62f, .18f));
        for (int i = 0; i < 6; i++) {
            float a = i * 1.0472f, x = (float) Math.cos(a) * .8f, y = (float) Math.sin(a) * .8f;
            k.bar(new float[] {x, y, -.8f}, new float[] {x, y, .8f}, .09f, rib);
        }
        for (int e = -1; e <= 1; e += 2) {
            k.hoop(0, 0, e * .8f - .1f, e * .8f + .1f, .96f, .96f, .74f, 12, frame, frame, frame);
        }
        k.hoop(0, 0, -.06f, .06f, .9f, .9f, .78f, 12, rib, rib, rib);
        for (int i = 0; i < 6; i++) {
            float a = i * 1.0472f + .52f;
            k.box(
                    (float) Math.cos(a) * .33f,
                    (float) Math.sin(a) * .33f,
                    -.64f,
                    .07f,
                    .07f,
                    .05f,
                    lit(1.6f, 1.2f, .7f));
        }
        return k.build();
    }

    /**
     * A flak gun, one unit in radius, on the hull's own mounts. It stands on y = -.6 and its barrels point along -Z.
     */
    public static Gfx.Mesh gun() {
        final Kit k = new Kit();
        k.frame(new float[] {1, 0, 0}, new float[] {0, 0, 1}, new float[] {0, 1, 0}, 0, 0, 0);
        k.tube(0, 0, -.62f, -.4f, .72f, .66f, 14, DARK);
        k.reset();
        k.shell(
                0,
                Kit.SLAB,
                new float[][] {
                    h(-.62f, .34f, .16f, .18f, -.18f),
                    h(-.3f, .6f, .4f, .24f, -.16f),
                    h(.36f, .64f, .42f, .24f, -.16f),
                    h(.7f, .42f, .26f, .2f, -.16f)
                },
                k.stripes(ARMOR, PLATE, PLATE2));
        for (int e = -1; e <= 1; e += 2) {
            // Cheeks
            k.shell(
                    e * .66f,
                    Kit.SLAB,
                    new float[][] {
                        h(-.4f, .08f, .2f, .16f, -.12f), h(-.2f, .13f, .3f, .2f, -.12f), h(.4f, .13f, .3f, .2f, -.12f)
                    },
                    k.stripes(PLATE, ARMOR2));
            // The barrels are raised a little.
            float c = (float) Math.cos(.3), s = (float) Math.sin(.3);
            k.frame(new float[] {1, 0, 0}, new float[] {0, c, s}, new float[] {0, -s, c}, e * .27f, .02f, -.35f);
            k.gun(0, 0, -1.35f, .1f, .062f, DARK, PLATE2, EMBER);
            k.box(0, .02f, -.12f, .17f, .17f, .22f, PLATE);
            k.reset();
            k.box(e * .3f, .29f, .2f, .12f, .05f, .22f, PLATE2);
        }
        // The sight
        k.box(0, .3f, -.02f, .1f, .08f, .14f, DARK);
        k.box(0, .31f, -.17f, .07f, .045f, .02f, HOT);
        k.box(0, -.3f, .72f, .3f, .1f, .06f, SLIT);
        return k.build();
    }
}
