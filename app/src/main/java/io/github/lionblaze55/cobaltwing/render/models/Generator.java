package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Colors.*;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.lit;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.s;

import io.github.lionblaze55.cobaltwing.render.Gfx;

/** A generator: a violet coil held between two claws. */
public final class Generator {
    private Generator() {}

    public static Gfx.Mesh build() {
        final Kit k = new Kit();
        k.pal = HOLLOW;
        final float[] arc = lit(1.2f, .35f, .95f);
        k.upright();
        k.tube(0, 0, -5, 5, 2.4f, 2.4f, 16, arc);
        for (int i = -3; i <= 3; i++) {
            k.hoop(
                    0,
                    0,
                    i * 1.45f - .3f,
                    i * 1.45f + .3f,
                    3.5f,
                    3.5f,
                    2.3f,
                    16,
                    i % 2 == 0 ? PLATE : ARMOR2,
                    DARK,
                    PLATE2);
        }
        for (int e = -1; e <= 1; e += 2) {
            k.body(
                    0,
                    new float[][] {
                        s(e * 5, 4.6f, 4.6f, 4.6f, 0, 2),
                        s(e * 6.4f, 5.4f, 5.4f, 5.4f, 0, 2),
                        s(e * 8, 3.6f, 3.6f, 3.6f, 0, 2),
                        s(e * 9.6f, 1.2f, 1.2f, 1.2f, 0, 2)
                    },
                    8,
                    (x, y, z) -> Math.abs(z) < 5.8f ? PLATE2 : Math.abs(z) < 7.3f ? ARMOR : PLATE);
            k.tube(0, 0, Math.min(e * 9, e * 12.5f), Math.max(e * 9, e * 12.5f), .28f, .28f, 6, DARK);
            k.light(0, 0, e * 12.6f, .4f, arc);
        }
        k.reset();
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + .4;
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.facing(a, 6.2f, 0);
            k.shell(
                    0,
                    Kit.BRICK,
                    new float[][] {
                        h(-6, .7f, .5f, .6f, -.4f),
                        h(-3.5f, 1.2f, 1, .8f, .4f),
                        h(3.5f, 1.2f, 1, .8f, .4f),
                        h(6, .7f, .5f, .6f, -.4f)
                    },
                    k.stripes(ARMOR, PLATE, PLATE2));
            k.block(-.25f, .25f, -2.8f, 2.8f, 1.4f, 1.55f, 0, arc);
            k.reset();
            for (int e = -1; e <= 1; e += 2) {
                k.bar(
                        new float[] {co * 5.4f, e * 3.4f, si * 5.4f},
                        new float[] {co * 3.4f, e * 2.9f, si * 3.4f},
                        .35f,
                        PLATE2);
                k.bar(
                        new float[] {co * 6.8f, e * 5.6f, si * 6.8f},
                        new float[] {co * 9.6f, e * 8.2f, si * 9.6f},
                        .3f,
                        ARMOR);
                k.light(co * 9.8f, e * 8.4f, si * 9.8f, .3f, EMBER);
            }
        }
        return k.build();
    }
}
