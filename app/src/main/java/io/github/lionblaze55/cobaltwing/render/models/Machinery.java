package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Colors.*;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.s;

import java.util.Random;

/** The small stuff that covers a big ship: plating, housings, grilles, pipes, tanks and hatches. */
public final class Machinery {
    /** Where the dreadnought has its guns and its ribs, along Z. Capital leaves room for them. */
    static final float[] MOUNTS = {-140, -50, 50, 130}, RIBS = {-160, -118, -76, -28, 28, 76, 108};

    private Machinery() {}

    /**
     * Covers a flat stretch of hull, x0 to x1 by z0 to z1 at height y, with machinery. The stretch is split again and
     * again until the pieces are about size across, and each piece gets one thing: plating, a housing, a grille, pipes,
     * a tank, a hatch. Splitting keeps everything lined up, so it looks built and not scattered.
     */
    static void field(Kit k, Random r, float x0, float x1, float z0, float z1, float y, float size, float tall) {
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
        float gap = .07f + r.nextFloat() * .16f, pick = r.nextFloat(), up = tall * (.18f + r.nextFloat() * .4f);
        Spot p = new Spot(x0 + gap, x1 - gap, z0 + gap, z1 - gap, y, up, tall);
        if (p.w() < .25f || p.l() < .25f) {
            return;
        }
        float tone = r.nextFloat();
        float[] col = tone < .5f ? k.pal[1] : tone < .8f ? k.pal[0] : tone < .93f ? k.pal[2] : k.pal[5];
        if (pick < .15f) {
            return; // Bare hull
        }
        if (pick < .46f) {
            k.block(p.x0, p.x1, p.z0, p.z1, y, y + up * .6f, .12f, col);
        } else if (pick < .66f) {
            housing(k, r, p, col);
        } else if (pick < .77f) {
            grille(k, r, p);
        } else if (pick < .88f) {
            pipes(k, p);
        } else if (pick < .945f && p.w() > .7f && p.l() > .9f) {
            tank(k, p);
        } else if (pick < .985f) {
            hatch(k, p);
        } else {
            mast(k, p);
        }
    }

    /** Where one thing goes: the rectangle, the height it stands on, about how tall it is, and how tall it may be. */
    private record Spot(float x0, float x1, float z0, float z1, float y, float up, float tall) {
        float w() {
            return x1 - x0;
        }

        float l() {
            return z1 - z0;
        }

        float cx() {
            return (x0 + x1) / 2;
        }

        float cz() {
            return (z0 + z1) / 2;
        }
    }

    /** A block with something on its roof. */
    private static void housing(Kit k, Random r, Spot p, float[] col) {
        float w = p.w(), l = p.l(), y = p.y, up = p.up;
        k.block(p.x0, p.x1, p.z0, p.z1, y, y + up * .7f, .1f, col);
        float a = p.x0 + w * (.1f + r.nextFloat() * .3f),
                c = p.z0 + l * (.1f + r.nextFloat() * .3f),
                aw = w * (.35f + r.nextFloat() * .2f),
                cl = l * (.35f + r.nextFloat() * .2f);
        k.block(a, a + aw, c, c + cl, y + up * .7f, y + up * 1.5f, .1f, r.nextInt(3) == 0 ? k.pal[0] : k.pal[1]);
        if (r.nextInt(4) == 0) {
            float x = a + aw * .3f, z = c + cl * .3f;
            k.block(x, a + aw * .6f, z, c + cl * .6f, y + up * 1.5f, y + up * 2.1f, .05f, k.pal[2]);
        }
    }

    /** Slats over a dark well, some with heat under them. */
    private static void grille(Kit k, Random r, Spot p) {
        float w = p.w(), l = p.l(), y = p.y, top = y + p.up * .55f;
        boolean hot = r.nextInt(5) == 0 && Math.max(w, l) < 2.8f;
        int n = 3 + r.nextInt(3);
        k.block(p.x0, p.x1, p.z0, p.z1, y, y + .06f, 0, hot ? k.pal[6] : k.pal[3]);
        for (int i = 0; i < n; i++) {
            float f0 = (i + .22f) / n, f1 = (i + .78f) / n;
            if (w < l) {
                k.block(p.x0, p.x1, p.z0 + l * f0, p.z0 + l * f1, y, top, .06f, k.pal[1]);
            } else {
                k.block(p.x0 + w * f0, p.x0 + w * f1, p.z0, p.z1, y, top, .06f, k.pal[1]);
            }
        }
    }

    /** A run of pipes the long way, held by two clamps. */
    private static void pipes(Kit k, Spot p) {
        float w = p.w(), l = p.l(), cx = p.cx(), cz = p.cz(), y = p.y;
        boolean along = l > w;
        float span = along ? w : l;
        int n = Math.max(2, Math.min(4, (int) (span / .55f)));
        float rad = Math.min(.24f, span / n * .3f);
        for (int i = 0; i < n; i++) {
            float o = span * ((i + .5f) / n - .5f);
            float[] col = i % 2 == 0 ? k.pal[1] : k.pal[5];
            if (along) {
                k.block(cx + o - rad, cx + o + rad, p.z0, p.z1, y, y + rad * 2.2f, rad * .6f, col);
            } else {
                k.block(p.x0, p.x1, cz + o - rad, cz + o + rad, y, y + rad * 2.2f, rad * .6f, col);
            }
        }
        for (int e = -1; e <= 1; e += 2) {
            if (along) {
                float z = cz + e * l * .3f;
                k.block(p.x0, p.x1, z - .14f, z + .14f, y, y + rad * 2.6f, .05f, k.pal[0]);
            } else {
                float x = cx + e * w * .3f;
                k.block(x - .14f, x + .14f, p.z0, p.z1, y, y + rad * 2.6f, .05f, k.pal[0]);
            }
        }
    }

    /** A tank on its side. */
    private static void tank(Kit k, Spot p) {
        float rad = Math.min(p.w() * .42f, p.tall * .5f), end = rad * .55f, l = p.l(), y = p.y + rad * .7f;
        float[] col = k.pal[0];
        k.body(
                p.cx(),
                new float[][] {
                    s(p.z0, end, end, end, y, 2),
                    s(p.z0 + l * .14f, rad, rad, rad, y, 2),
                    s(p.z1 - l * .14f, rad, rad, rad, y, 2),
                    s(p.z1, end, end, end, y, 2)
                },
                8,
                (px, py, pz) -> col);
    }

    /** A hatch, lit around its lid. */
    private static void hatch(Kit k, Spot p) {
        float cx = p.cx(), cz = p.cz(), y = p.y + p.up * .35f, hw = Math.min(p.w(), p.l()) * .3f, lid = hw * .82f;
        k.block(p.x0, p.x1, p.z0, p.z1, p.y, y, .08f, k.pal[1]);
        k.block(cx - hw, cx + hw, cz - hw, cz + hw, y, y + .05f, 0, k.pal[6]);
        k.block(cx - lid, cx + lid, cz - lid, cz + lid, y, y + .16f, .04f, k.pal[5]);
    }

    /** A mast with a lamp. */
    private static void mast(Kit k, Spot p) {
        float cx = p.cx(), cz = p.cz(), y = p.y, top = y + p.tall * 1.8f;
        k.block(cx - .5f, cx + .5f, cz - .5f, cz + .5f, y, y + .4f, .1f, k.pal[1]);
        k.block(cx - .09f, cx + .09f, cz - .09f, cz + .09f, y, top, .06f, k.pal[3]);
        k.light(cx, top, cz, .13f, EMBER);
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
                k.stripes(ARMOR, PLATE));
        k.blade(
                new float[][] {b(.4f, 0, -.2f, 1.5f, .1f), b(1.7f, -.25f, .2f, 1.7f, .03f)},
                new float[][] {ARMOR},
                EMBER,
                true);
        k.reset();
    }

    /** A dish on a post, tipped forward and to one side. */
    static void dish(Kit k, float x, float y, float z, float rad, int e) {
        k.block(x - .5f, x + .5f, z - .5f, z + .5f, y, y + rad * .9f, .2f, PLATE2);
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
                (px, py, pz) -> k.facet == -1 ? DECK : PLATE);
        k.bar(new float[] {0, 0, -rad * .3f}, new float[] {0, 0, -rad * .95f}, .1f, PLATE2);
        k.light(0, 0, -rad, .2f, EMBER);
        k.reset();
    }

    /** A row of small guns poking out of a wall. For show: the ones that shoot are bodies of their own. */
    static void casemate(Kit k, int e, float x, float y, float z) {
        k.box(x + e * .3f, y, z, .7f, 1, 1.7f, PLATE);
        k.box(x + e * .9f, y, z, .3f, .5f, 1.2f, DARK);
        for (int q = -1; q <= 1; q += 2) {
            k.bar(new float[] {x, y, z + q * .55f}, new float[] {x + e * 4.2f, y + .25f, z + q * .55f}, .17f, DARK);
            k.bar(
                    new float[] {x + e * 3.5f, y + .2f, z + q * .55f},
                    new float[] {x + e * 4.3f, y + .26f, z + q * .55f},
                    .26f,
                    PLATE2);
        }
    }
}
