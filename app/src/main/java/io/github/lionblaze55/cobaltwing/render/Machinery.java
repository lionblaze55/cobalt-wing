package io.github.lionblaze55.cobaltwing.render;

import static io.github.lionblaze55.cobaltwing.render.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.Kit.s;

import java.util.Random;

/** The small stuff that covers a big ship: plating, housings, grilles, pipes, tanks and hatches. */
final class Machinery {
    static final float[] MOUNTS = {-140, -50, 50, 130}, RIBS = {-160, -118, -76, -28, 28, 76, 108};

    private Machinery() {}

    /**
     * Covers a flat stretch of hull, x0 to x1 by z0 to z1 at height y, with machinery. The stretch is split again and
     * again until the pieces are about size across, and each piece gets one thing: plating, a housing, a grille, pipes,
     * a tank, a hatch. Splitting keeps everything lined up, so it looks built and not scattered.
     */
    static void field(Kit k, Random r, float x0, float x1, float z0, float z1, float y, float size, float tall) {
        final float[] PLATE = k.pal[0],
                PLATE2 = k.pal[1],
                DECK = k.pal[2],
                DARK = k.pal[3],
                ARMOR2 = k.pal[5],
                SLIT = k.pal[6];
        float w = x1 - x0, l = z1 - z0;
        if (w <= .3f || l <= .3f) {
            return;
        }
        if (Math.max(w, l) > size * (1 + r.nextFloat() * .9f)) {
            float f = .34f + r.nextFloat() * .32f;
            if (w > l) {
                float m = x0 + w * f;
                field(k, r, x0, m, z0, z1, y, size, tall);
                field(k, r, m, x1, z0, z1, y, size, tall);
            } else {
                float m = z0 + l * f;
                field(k, r, x0, x1, z0, m, y, size, tall);
                field(k, r, x0, x1, m, z1, y, size, tall);
            }
            return;
        }
        float gap = .07f + r.nextFloat() * .16f,
                pick = r.nextFloat(),
                up = tall * (.18f + r.nextFloat() * .4f),
                cx = (x0 + x1) / 2,
                cz = (z0 + z1) / 2;
        x0 += gap;
        x1 -= gap;
        z0 += gap;
        z1 -= gap;
        w = x1 - x0;
        l = z1 - z0;
        if (w < .25f || l < .25f) {
            return;
        }
        float tone = r.nextFloat();
        float[] col = tone < .5f ? PLATE2 : tone < .8f ? PLATE : tone < .93f ? DECK : ARMOR2;
        // Bare plate
        if (pick < .15f) {
            return;
        }
        if (pick < .46f) {
            k.block(x0, x1, z0, z1, y, y + up * .6f, .12f, col);
            return;
        }
        if (pick < .66f) { // A housing with something on its roof
            k.block(x0, x1, z0, z1, y, y + up * .7f, .1f, col);
            float a = x0 + w * (.1f + r.nextFloat() * .3f),
                    c = z0 + l * (.1f + r.nextFloat() * .3f),
                    aw = w * (.35f + r.nextFloat() * .2f),
                    cl = l * (.35f + r.nextFloat() * .2f);
            k.block(a, a + aw, c, c + cl, y + up * .7f, y + up * 1.5f, .1f, r.nextInt(3) == 0 ? PLATE : PLATE2);
            if (r.nextInt(4) == 0) {
                k.block(
                        a + aw * .3f,
                        a + aw * .6f,
                        c + cl * .3f,
                        c + cl * .6f,
                        y + up * 1.5f,
                        y + up * 2.1f,
                        .05f,
                        DECK);
            }
            return;
        }
        if (pick < .77f) { // A grille: slats over a dark well, some with heat under them
            boolean hot = r.nextInt(5) == 0 && Math.max(w, l) < 2.8f, across = w < l;
            int n = 3 + r.nextInt(3);
            k.block(x0, x1, z0, z1, y, y + .06f, 0, hot ? SLIT : DARK);
            for (int i = 0; i < n; i++) {
                float f0 = (i + .22f) / n, f1 = (i + .78f) / n;
                if (across) {
                    k.block(x0, x1, z0 + l * f0, z0 + l * f1, y, y + up * .55f, .06f, PLATE2);
                } else {
                    k.block(x0 + w * f0, x0 + w * f1, z0, z1, y, y + up * .55f, .06f, PLATE2);
                }
            }
            return;
        }
        if (pick < .88f) { // A run of pipes with clamps
            boolean along = l > w;
            float span = along ? w : l;
            int n = Math.max(2, Math.min(4, (int) (span / .55f)));
            float rad = Math.min(.24f, span / n * .3f);
            for (int i = 0; i < n; i++) {
                float o = span * ((i + .5f) / n - .5f);
                if (along) {
                    k.block(
                            cx + o - rad,
                            cx + o + rad,
                            z0,
                            z1,
                            y,
                            y + rad * 2.2f,
                            rad * .6f,
                            i % 2 == 0 ? PLATE2 : ARMOR2);
                } else {
                    k.block(
                            x0,
                            x1,
                            cz + o - rad,
                            cz + o + rad,
                            y,
                            y + rad * 2.2f,
                            rad * .6f,
                            i % 2 == 0 ? PLATE2 : ARMOR2);
                }
            }
            for (int e = -1; e <= 1; e += 2) {
                if (along) {
                    k.block(x0, x1, cz + e * l * .3f - .14f, cz + e * l * .3f + .14f, y, y + rad * 2.6f, .05f, PLATE);
                } else {
                    k.block(cx + e * w * .3f - .14f, cx + e * w * .3f + .14f, z0, z1, y, y + rad * 2.6f, .05f, PLATE);
                }
            }
            return;
        }
        if (pick < .945f && w > .7f && l > .9f) { // A tank on its side
            float rad = Math.min(w * .42f, tall * .5f);
            k.body(
                    cx,
                    new float[][] {
                        s(z0, rad * .55f, rad * .55f, rad * .55f, y + rad * .7f, 2),
                        s(z0 + l * .14f, rad, rad, rad, y + rad * .7f, 2),
                        s(z1 - l * .14f, rad, rad, rad, y + rad * .7f, 2),
                        s(z1, rad * .55f, rad * .55f, rad * .55f, y + rad * .7f, 2)
                    },
                    8,
                    (px, py, pz) -> PLATE);
            return;
        }
        if (pick < .985f) { // A hatch, lit around its lid
            k.block(x0, x1, z0, z1, y, y + up * .35f, .08f, PLATE2);
            float hw = Math.min(w, l) * .3f;
            k.block(cx - hw, cx + hw, cz - hw, cz + hw, y + up * .35f, y + up * .35f + .05f, 0, SLIT);
            k.block(
                    cx - hw * .82f,
                    cx + hw * .82f,
                    cz - hw * .82f,
                    cz + hw * .82f,
                    y + up * .35f,
                    y + up * .35f + .16f,
                    .04f,
                    ARMOR2);
            return;
        }
        k.block(cx - .5f, cx + .5f, cz - .5f, cz + .5f, y, y + .4f, .1f, PLATE2); // A mast
        k.block(cx - .09f, cx + .09f, cz - .09f, cz + .09f, y, y + tall * 1.8f, .06f, DARK);
        k.light(cx, y + tall * 1.8f, cz, .13f, Capital.EMBER);
    }

    /**
     * Turns the kit so that a field lies on a wall facing +X or -X: its X runs up the wall and its Y stands out from
     * it.
     */
    static void wall(Kit k, int e, float x) {
        k.frame(new float[] {0, 1, 0}, new float[] {e, 0, 0}, new float[] {0, 0, 1}, x, 0, 0);
    }

    /** A Hollow fighter parked nose out, at its real size. Nothing gives away the scale of a ship like another ship. */
    static void parked(Kit k, float x, float y, float z, int e) {
        k.frame(new float[] {0, 0, e}, new float[] {0, 1, 0}, new float[] {-e, 0, 0}, x, y, z);
        k.shell(
                0,
                Kit.SPEAR,
                new float[][] {
                    h(-2.2f, .06f, .04f, .04f, 0),
                    h(-.6f, .34f, .28f, .2f, 0),
                    h(1, .5f, .34f, .26f, 0),
                    h(1.8f, .3f, .24f, .2f, 0)
                },
                (a, b, c) -> k.facet == 0 ? Capital.ARMOR : Capital.PLATE);
        k.blade(
                new float[][] {b(.4f, 0, -.2f, 1.5f, .1f), b(1.7f, -.25f, .2f, 1.7f, .03f)},
                new float[][] {Capital.ARMOR},
                Capital.EMBER,
                true);
        k.reset();
    }

    /** A dish on a post, tipped forward and to one side. */
    static void dish(Kit k, float x, float y, float z, float rad, int e) {
        k.block(x - .5f, x + .5f, z - .5f, z + .5f, y, y + rad * .9f, .2f, Capital.PLATE2);
        float c = .82f, s = .57f; // It looks forward and up.
        k.frame(new float[] {1, 0, 0}, new float[] {0, c, s}, new float[] {0, -s, c}, x + e * .3f, y + rad * 1.2f, z);
        k.body(
                0,
                new float[][] {
                    s(-rad * .3f, rad, rad, rad, 0, 2),
                    s(0, rad * .7f, rad * .7f, rad * .7f, 0, 2),
                    s(rad * .16f, rad * .2f, rad * .2f, rad * .2f, 0, 2)
                },
                14,
                (px, py, pz) -> k.facet == -1 ? Capital.DECK : Capital.PLATE);
        k.bar(new float[] {0, 0, -rad * .3f}, new float[] {0, 0, -rad * .95f}, .1f, Capital.PLATE2);
        k.light(0, 0, -rad, .2f, Capital.EMBER);
        k.reset();
    }

    /** A row of small guns poking out of a wall. For show: the ones that shoot are bodies of their own. */
    static void casemate(Kit k, int e, float x, float y, float z) {
        k.box(x + e * .3f, y, z, .7f, 1, 1.7f, Capital.PLATE);
        k.box(x + e * .9f, y, z, .3f, .5f, 1.2f, Capital.DARK);
        for (int q = -1; q <= 1; q += 2) {
            k.bar(
                    new float[] {x, y, z + q * .55f},
                    new float[] {x + e * 4.2f, y + .25f, z + q * .55f},
                    .17f,
                    Capital.DARK);
            k.bar(
                    new float[] {x + e * 3.5f, y + .2f, z + q * .55f},
                    new float[] {x + e * 4.3f, y + .26f, z + q * .55f},
                    .26f,
                    Capital.PLATE2);
        }
    }

    private static boolean near(float z, float[] at, float d) {
        for (float a : at) {
            if (Math.abs(z - a) < d) {
                return true;
            }
        }
        return false;
    }
}
