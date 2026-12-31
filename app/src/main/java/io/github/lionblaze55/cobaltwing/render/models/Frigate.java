package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Colors.*;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.lit;

import io.github.lionblaze55.cobaltwing.render.Gfx;
import java.util.Random;

/** A Hollow frigate: the dreadnought's little sister, with a forked bow and a broken crown. */
public final class Frigate {
    /** Where the engines end: x, y, z and radius, in units. */
    public static final float[][] NOZZLES = {{4.2f, -.6f, 25.4f, 2.1f}, {-4.2f, -.6f, 25.4f, 2.1f}};

    private final Kit k = new Kit();
    private final Random r = new Random(5);

    private Frigate() {
        k.pal = HOLLOW;
    }

    public static Gfx.Mesh build() {
        Frigate f = new Frigate();
        f.hull();
        for (int e = -1; e <= 1; e += 2) {
            f.side(e);
        }
        f.mouth();
        f.tower();
        f.stern();
        return f.k.build();
    }

    private void hull() {
        k.shell(
                0,
                EDGE,
                new float[][] {
                    h(-15, 4, 1.6f, 2, 0),
                    h(-10, 6.4f, 2.8f, 3, 0),
                    h(6, 7.6f, 3.4f, 3.6f, 0),
                    h(19, 7, 3.2f, 3.4f, 0),
                    h(22.5f, 5.6f, 2.4f, 2.6f, 0)
                },
                k.stripes(PLATE, ARMOR, DARK, PLATE2, DARK));
    }

    /** Everything there is one of on each side: a prong of the bow, the wings, a ridge and the guns. e is -1 or 1. */
    private void side(int e) {
        // The prongs
        k.shell(
                e * 4.1f,
                EDGE,
                new float[][] {
                    h(-31, .2f, .2f, .25f, -.4f),
                    h(-24, 1.5f, 1, 1.2f, -.2f),
                    h(-14, 2.6f, 1.9f, 2, 0),
                    h(-8, 2.4f, 1.6f, 2, 0)
                },
                (x, y, z) -> switch (k.facet) {
                    case 0 -> ARMOR;
                    case 1 -> z < -20 ? ARMOR2 : PLATE;
                    case 2 -> z < -14 ? EMBER : DARK;
                    default -> PLATE2;
                });
        k.blade(
                new float[][] {
                    b(e * 6.6f, .4f, 2, 21, .9f), b(e * 13, -1.4f, 11, 23, .5f), b(e * 17.5f, 1.8f, 19, 26, .12f)
                },
                new float[][] {PLATE, ARMOR},
                EMBER,
                false);
        k.blade(
                new float[][] {b(e * 6, -1.6f, 6, 18, .7f), b(e * 10.5f, -7.5f, 15, 21, .12f)},
                new float[][] {ARMOR2},
                EMBER,
                false);
        k.shell(
                e * 4.1f,
                RIDGE,
                new float[][] {h(-7, 1.2f, .3f, 1.2f, 3), h(-5, 1.5f, 1.5f, 1.4f, 3), h(9, 1.5f, 1.5f, 1.2f, 3.2f)},
                (x, y, z) -> k.facet == 1 ? ARMOR2 : PLATE2);
        Machinery.field(k, r, e * 4.1f - .85f, e * 4.1f + .85f, -4.6f, 8.6f, 4.6f, 1.6f, .7f);
        Machinery.field(k, r, e > 0 ? .5f : -2.4f, e > 0 ? 2.4f : -.5f, -7, 8, 3.05f, 1.4f, .5f);
        for (int i = 0; i < 4; i++) {
            float z = -5 + i * 4.6f, w = 6.75f + i * .3f;
            k.box(e * w, .1f, z, .9f, .5f, .8f, PLATE);
            k.bar(new float[] {e * w, .1f, z}, new float[] {e * (w + 2.6f), .4f, z - .6f}, .16f, DARK);
        }
        k.box(e * 5.4f, 2, 14, .5f, .12f, 3.4f, EMBER);
    }

    /** The slit between the prongs. */
    private void mouth() {
        k.box(0, .2f, -15.1f, 2.6f, .5f, .2f, HOT);
        for (int i = -3; i <= 3; i++) {
            k.box(i * .75f, .2f, -15.3f, .14f, .7f, .2f, DARK);
        }
    }

    /** The tower and its broken crown. */
    private void tower() {
        k.shell(
                0,
                TIER,
                new float[][] {h(9.5f, 2.6f, 2.4f, 2, 4.4f), h(11.5f, 4, 2.6f, 2, 4.4f), h(19.5f, 4, 2.6f, 2, 4.4f)},
                k.stripes(PLATE, ARMOR2, PLATE2));
        k.shell(
                0,
                TIER,
                new float[][] {h(12, 1.6f, 1.6f, 1.2f, 8), h(13.4f, 2.5f, 1.6f, 1.2f, 8), h(18.5f, 2.5f, 1.6f, 1.2f, 8)
                },
                k.stripes(ARMOR, ARMOR2, PLATE));
        for (int i = -3; i <= 3; i++) {
            k.box(i * .42f, 8.3f, 12.4f, .14f, .22f, .5f, HOT);
        }
        for (int e = -1; e <= 1; e += 2) {
            k.blade(
                    new float[][] {
                        b(e * 2.3f, 8.6f, 13.5f, 18.5f, .4f),
                        b(e * 5.2f, 13, 16.5f, 20, .25f),
                        b(e * 6.6f, 17, 19.5f, 21.3f, .06f)
                    },
                    new float[][] {PLATE, ARMOR},
                    EMBER,
                    false);
            Machinery.wall(k, e, e * 4);
            Machinery.field(k, r, 2.8f, 5.8f, 12, 19, 0, 1.6f, .4f);
            k.reset();
        }
        k.blade(
                new float[][] {b(0, 9.4f, 14.5f, 18.6f, .35f), b(0, 20, 19.4f, 21.2f, .06f)},
                new float[][] {ARMOR},
                EMBER,
                false);
    }

    /** A dish, the fin below and the engines. */
    private void stern() {
        Machinery.dish(k, 0, 6.7f, 10.6f, .7f, 1);
        k.blade(
                new float[][] {b(0, -2.8f, 4, 21, .9f), b(0, -7.6f, 13, 22, .5f), b(0, -11.5f, 20, 24, .1f)},
                new float[][] {PLATE2, ARMOR},
                EMBER,
                false);
        for (float[] n : NOZZLES) {
            k.hoop(n[0], n[1], 20.5f, 24.4f, 2.9f, 2.6f, 2.1f, 16, ARMOR, DARK, PLATE2);
            k.nozzle(n[0], n[1], n[2], n[3], DARK, lit(1.5f, .5f, .18f));
        }
    }
}
