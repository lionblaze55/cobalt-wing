package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.on;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.s;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.seams;

/**
 * The Bulwark: three overlapping shells of armor, a slit to see through, and a shield emitter ring held out ahead on
 * each side.
 */
final class Bulwark extends ShipModel {
    Bulwark(Kit k, Palette c) {
        super(k, c);
    }

    @Override
    void build() {
        shells();
        slit();
        top();
        cannons();
        sides();
    }

    /** Three shells of armor, one over the other. */
    private void shells() {
        final Paint armor = (x, y, z) -> k.facet == 2 ? METAL : k.facet >= 3 ? SHADE : HULL;
        k.frontCap = METAL;
        k.shell(
                0,
                Kit.SLAB,
                seams(
                        new float[][] {
                            h(-5.9f, 1, .34f, .4f, 0), h(-5, 1.4f, .62f, .6f, .02f), h(-2.6f, 1.78f, .86f, .74f, .06f)
                        },
                        -5),
                (x, y, z) -> on(z, -5) ? DARK : z < -5 ? PAINT : armor.at(x, y, z));
        k.frontCap = DARK;
        k.shell(
                0,
                Kit.SLAB,
                seams(new float[][] {h(-2.9f, 1.95f, 1, .82f, .08f), h(1.8f, 2.2f, 1.14f, .92f, .12f)}, .7f, 1.4f),
                (x, y, z) -> on(z, .7f, 1.4f) ? DARK : z > .7f && z < 1.4f && k.facet < 2 ? PAINT : armor.at(x, y, z));
        k.frontCap = DARK;
        k.shell(
                0,
                Kit.SLAB,
                new float[][] {
                    h(1.5f, 2.36f, 1.26f, .98f, .14f), h(4, 2.36f, 1.24f, .98f, .14f), h(5.1f, 1.9f, .95f, .8f, .14f)
                },
                (x, y, z) -> k.facet == 0 ? SHADE : armor.at(x, y, z));
    }

    /** Glass behind thick bars. */
    private void slit() {
        k.body(
                0,
                new float[][] {
                    s(-5.3f, .6f, .1f, .1f, .5f, 4),
                    s(-4.7f, 1.02f, .2f, .15f, .66f, 4),
                    s(-3.7f, 1.1f, .22f, .15f, .84f, 4),
                    s(-3.2f, .7f, .08f, .1f, .92f, 4)
                },
                12,
                (x, y, z) -> GLASS);
        for (int i = -2; i <= 2; i++) {
            k.bar(new float[] {i * .42f, .6f, -5.25f}, new float[] {i * .46f, 1.05f, -3.3f}, .055f, METAL);
        }
    }

    /** A hatch, slats over the engines and an aerial. */
    private void top() {
        k.box(0, 1.24f, -1.2f, .5f, .05f, .5f, METAL);
        k.box(0, 1.3f, -1.2f, .32f, .04f, .32f, DARK);
        for (int e = -1; e <= 1; e += 2) {
            k.vents(e * 1.1f, 1.42f, 2, 3.8f, .6f, 6, 1, DARK);
        }
        k.bar(new float[] {-1.5f, 1.3f, .6f}, new float[] {-1.5f, 2.6f, 1.2f}, .035f, DARK);
    }

    /** Two of them under the prow. */
    private void cannons() {
        for (int e = -1; e <= 1; e += 2) {
            k.gun(e * .95f, -.52f, -6.7f, -3.6f, .1f, DARK, METAL, GLOW);
            k.box(e * .95f, -.56f, -3.2f, .3f, .2f, .8f, METAL);
        }
    }

    /** What there is one of on each side. */
    private void sides() {
        k.blade(
                new float[][] {b(2.1f, .05f, -.9f, 1.7f, .3f), b(3.75f, .05f, -.5f, 1.3f, .26f)},
                new float[][] {HULL},
                null,
                true);
        for (int e = -1; e <= 1; e += 2) {
            skirt(e);
            emitter(e);
            tail(e);
        }
    }

    /** Armor hanging down the side. */
    private void skirt(int e) {
        k.frame(new float[] {0, 1, 0}, new float[] {e, 0, 0}, new float[] {0, 0, 1}, e * 2.3f, 0, 0);
        k.plate(
                new float[][] {{-.95f, -2.2f}, {.5f, -2.6f}, {.5f, 3.9f}, {-.6f, 4.4f}},
                0,
                .16f,
                .08f,
                METAL,
                HULL,
                SHADE);
        k.reset();
        for (int i = 0; i < 3; i++) {
            k.box(e * 2.48f, -.6f, -1.4f + i * .42f, .02f, .2f, .1f, MARK);
        }
    }

    /** A stub out from the hull, a boom forward, and the shield emitter in a ring. */
    private void emitter(int e) {
        final float ax = e * 3.75f;
        k.frontCap = DARK;
        k.backCap = GLOW;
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
                (x, y, z) -> on(z, -1.6f, -.9f) ? DARK : z > -1.6f && z < -.9f ? PAINT : k.facet == 0 ? HULL : METAL);
        k.hoop(
                ax,
                .05f,
                -3.9f,
                -2.5f,
                .96f,
                1.04f,
                .72f,
                16,
                HULL,
                new float[] {GLOW[0] * .6f, GLOW[1] * .6f, GLOW[2] * .6f, .7f},
                PAINT);
        k.bands(ax, .05f, -3.2f, -3.2f, 1.06f, 1, PAINT);
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(45 + i * 90);
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.bar(
                    new float[] {ax + co * .2f, .05f + si * .2f, -2.7f},
                    new float[] {ax + co * .76f, .05f + si * .76f, -2.7f},
                    .04f,
                    DARK);
        }
        k.light(ax, .05f, -2.9f, .2f, GLOW);
    }

    /** A fin up, a fin down, and the housing of an engine. */
    private void tail(int e) {
        k.blade(
                new float[][] {b(e * 2.25f, .6f, 2.3f, 4.9f, .14f), b(e * 3, 2.2f, 3.8f, 5.4f, .05f)},
                new float[][] {PAINT, HULL},
                null,
                false);
        k.blade(
                new float[][] {b(e * 2.25f, -.4f, 2.7f, 4.9f, .12f), b(e * 2.8f, -1.6f, 4, 5.3f, .04f)},
                new float[][] {METAL},
                null,
                false);
        k.tube(e * 1.15f, .2f, 4.5f, 5.3f, .95f, .9f, 14, DARK);
        k.bands(e * 1.15f, .2f, 4.75f, 5.1f, .98f, 2, HOT);
    }
}
