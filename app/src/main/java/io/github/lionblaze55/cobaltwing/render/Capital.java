package io.github.lionblaze55.cobaltwing.render;

import static io.github.lionblaze55.cobaltwing.render.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.Kit.c;
import static io.github.lionblaze55.cobaltwing.render.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.Kit.lit;

import java.util.Random;

/**
 * The Hollow dreadnought, in plan units of Dreadnought.SCALE meters, in the same language as their fighters: dark
 * plate, blood-red armor, edges that glow. Two jaws reach out ahead of the bow, a trench runs down its back between
 * armored ridges to the reactor, a crowned tower stands over the stern, and bladed wings spread either side of the
 * engines.
 *
 * Detail comes in three sizes, so it holds up from across the arena and from inside the trench: the shapes above, a
 * city of machinery over every flat face (see field), and panel seams and lit windows drawn by lit.frag.
 *
 * Its solid parts follow Dreadnought.BOXES, so what you see is what you can hit. It is built as two halves, which
 * come apart when the reactor goes. Engines, reactor and guns are separate meshes, so each can disappear when it is
 * shot off.
 */
final class Capital {
    static final float[] PLATE = c(.21f, .20f, .25f),
            PLATE2 = c(.145f, .14f, .18f),
            DECK = c(.10f, .10f, .125f),
            DARK = c(.05f, .05f, .065f);
    static final float[] ARMOR = c(.38f, .13f, .16f), ARMOR2 = c(.25f, .09f, .12f);
    static final float[] EMBER = {1.25f, .12f, .04f, .8f},
            LAMP = lit(1.5f, 1.1f, .7f),
            SLIT = {.9f, .14f, .05f, .6f},
            HOT = lit(1.6f, .75f, .3f),
            CUT = {1.1f, .4f, .1f, .7f};

    /**
     * What field paints with: two shades of plate, deck, dark, pipes and armor, and the heat in the gaps. Kit.pal holds
     * it.
     */
    static final float[][] PALETTE = {PLATE, PLATE2, DECK, DARK, ARMOR, ARMOR2, SLIT};

    /** Outlines for Kit.shell: the hull (an armored belt over a sloped belly), a ridge, and a blade's edge. */
    static final float[][] HULL = {{1, 1}, {1, 0}, {.7f, -1}},
            RIDGE = {{.62f, 1}, {1, .2f}, {1, -1}},
            TIER = {{.8f, 1}, {1, .6f}, {1, -1}},
            EDGE = {{.25f, 1}, {1, .1f}, {1, -.3f}, {.3f, -1}};

    private final Kit k = new Kit();
    private final Random r;

    /** Which half this is, and the stretch of the ship it covers. */
    private final boolean bow;

    private final float z0, z1;

    private Capital(boolean bow) {
        this.bow = bow;
        k.pal = PALETTE;
        r = new Random(bow ? 40 : 41);
        z0 = bow ? -400 : 0;
        z1 = bow ? 0 : 400;
    }

    /** The part of a run of cross-sections that lies between z0 and z1, or null if none does. */
    private static float[][] clip(float[][] st, float z0, float z1) {
        float a = Math.max(z0, st[0][0]), e = Math.min(z1, st[st.length - 1][0]);
        if (e - a < .01f) {
            return null;
        }
        java.util.ArrayList<float[]> out = new java.util.ArrayList<>();
        out.add(at(st, a));
        for (float[] q : st) {
            if (q[0] > a + .01f && q[0] < e - .01f) {
                out.add(q);
            }
        }
        out.add(at(st, e));
        return out.toArray(new float[0][]);
    }

    private static float[] at(float[][] st, float z) {
        int i = 0;
        while (i + 2 < st.length && st[i + 1][0] < z) {
            i++;
        }
        float[] a = st[i], b = st[i + 1], q = new float[a.length];
        float f = (z - a[0]) / (b[0] - a[0]);
        for (int k = 0; k < q.length; k++) {
            q[k] = a[k] + (b[k] - a[k]) * f;
        }
        q[0] = z;
        return q;
    }

    /** Both halves, each cut across into slices. */
    static Slice[][] slices() {
        final int cuts = 4;
        Slice[][] out = new Slice[2][cuts];
        for (int w = 0; w < 2; w++) {
            float[] f = halfFaces(w);
            int[] size = new int[cuts];
            byte[] in = new byte[f.length / 30];
            for (int t = 0; t < in.length; t++) {
                float z = Math.abs(f[t * 30 + 2] + f[t * 30 + 12] + f[t * 30 + 22]) / 3;
                in[t] = (byte) Math.min(cuts - 1, (int) (z / 50));
                size[in[t]] += 30;
            }
            for (int c = 0; c < cuts; c++) {
                Slice s = out[w][c] = new Slice();
                s.faces = new float[size[c]];
                float[] lo = {1e9f, 1e9f, 1e9f}, hi = {-1e9f, -1e9f, -1e9f};
                int n = 0;
                for (int t = 0; t < in.length; t++) {
                    if (in[t] == c) {
                        System.arraycopy(f, t * 30, s.faces, n, 30);
                        n += 30;
                        for (int v = 0; v < 30; v += 10) {
                            for (int k = 0; k < 3; k++) {
                                lo[k] = Math.min(lo[k], f[t * 30 + v + k]);
                                hi[k] = Math.max(hi[k], f[t * 30 + v + k]);
                            }
                        }
                    }
                }
                s.x = (lo[0] + hi[0]) / 2;
                s.y = (lo[1] + hi[1]) / 2;
                s.z = (lo[2] + hi[2]) / 2;
                s.r = (float) Math.sqrt((hi[0] - lo[0]) * (hi[0] - lo[0])
                                + (hi[1] - lo[1]) * (hi[1] - lo[1])
                                + (hi[2] - lo[2]) * (hi[2] - lo[2]))
                        / 2;
            }
        }
        return out;
    }

    static Gfx.Mesh half(int which) {
        float[] f = halfFaces(which);
        return new Gfx.Mesh(f, f.length, android.opengl.GLES30.GL_TRIANGLES);
    }

    /**
     * which: 0 the bow half, 1 the stern half. It takes a moment, so DreadnoughtView does it on a thread of its own.
     */
    static float[] halfFaces(int which) {
        Capital c = new Capital(which == 0);
        c.hull();
        c.keel();
        c.hangar();
        c.ridges();
        c.gunDecks();
        c.trench();
        c.ribs();
        if (c.bow) {
            c.jaws();
            c.mouth();
        } else {
            c.tower();
            c.stern();
        }
        c.brokenEnd();
        return c.k.faces();
    }

    /** A deck, an armored belt down each side, and a belly that slopes in to the keel. */
    private void hull() {
        float[][] hull = new float[17][];
        for (int i = 0; i <= 16; i++) {
            float z = -200 + i * 25;
            hull[i] = h(z, z < -190 ? 36 : z < -160 ? 39 : 40, 14, z < -190 ? 12 : z < -160 ? 15 : 18, -12);
        }
        float[][] st = clip(hull, z0, z1);
        k.frontCap = bow ? DARK : CUT;
        k.backCap = bow ? CUT : DARK;
        k.shell(
                0,
                HULL,
                st,
                (x, y, z) -> k.facet == 0
                        ? DECK
                        : k.facet == 1
                                ? (((int) Math.floor((z + 200) / 25) & 1) == 0 ? PLATE : PLATE2)
                                : k.facet == 2 ? PLATE2 : DARK);
        for (int i = 0; i < 16; i++) {
            float zc = -187.5f + i * 25;
            if (zc < z0 || zc > z1) {
                continue;
            }
            // The gun decks and the stern wings cover the belt there.
            boolean mouth = i == 1 || i == 9, bare = i >= 4 && i <= 7 || i >= 10;
            for (int e = -1; e <= 1; e += 2) {
                if (mouth) { // A hangar mouth with fighters sitting in it.
                    k.box(e * 40.25f, -5.5f, zc, .3f, 4.6f, 10, DARK);
                    k.box(e * 40.35f, -1.7f, zc, .3f, .3f, 9.4f, HOT);
                    k.box(e * 40.45f, -9.4f, zc, .5f, .25f, 9.4f, SLIT);
                    for (int b = -2; b <= 2; b++) {
                        k.box(e * 40.7f, -5.5f, zc + b * 4.7f, .5f, 4.4f, .35f, PLATE);
                    }
                    for (int b = 0; b < 4; b++) {
                        float zz = zc - 7.05f + b * 4.7f;
                        k.box(e * 42.6f, -8.6f, zz, 2.4f, .25f, 1.7f, PLATE2);
                        k.box(e * 44.9f, -8.4f, zz, .15f, .15f, 1.5f, LAMP);
                        if (b != 2) {
                            Machinery.parked(k, e * 42.4f, -7.7f, zz, e);
                        }
                    }
                    k.box(e * 40.8f, -.7f, zc, .9f, .6f, 10.8f, ARMOR);
                    k.box(e * 40.8f, -10.3f, zc, .9f, .5f, 10.8f, ARMOR);
                } else if (!bare) {
                    if (i % 2 == 1) { // Slabs of armor bolted over the belt, with heat showing under each.
                        k.box(e * 40.6f, -4.6f, zc, .8f, 5.6f, 10.6f, ARMOR2);
                        Machinery.wall(k, e, e * 41.4f);
                        Machinery.field(k, r, -9.4f, .4f, zc - 9.8f, zc + 9.8f, 0, 6, .5f);
                        k.reset();
                        k.box(e * 40.4f, -11.3f, zc, .5f, .3f, 10.6f, EMBER);
                    } else {
                        Machinery.wall(k, e, e * (i == 0 ? 38 : 40));
                        Machinery.field(k, r, -11.2f, 1.2f, zc - 11.6f, zc + 11.6f, 0, 4, 1);
                        k.reset();
                    }
                }
                // A frame between panels
                if (!bare) {
                    k.box(e * 40.3f, -5, zc + 12.5f, .7f, 6.8f, .4f, PLATE);
                }
                // A rail along the deck's edge, with lamps
                k.box(e * 40.2f, 2, zc, .35f, .3f, 12.3f, PLATE);
                for (int w = -1; w <= 1; w++) {
                    k.light(e * 40.7f, 2.1f, zc + w * 8.3f, .16f, w == 0 ? LAMP : EMBER);
                }
                // The slope of the belly, then its flat underside.
                float in = i < 2 ? 1 : 0, slope = (float) Math.sqrt(12 * 12 + 18 * 18);
                if (!bow || i > 1) {
                    k.frame(
                            new float[] {-e * 12 / slope, -18 / slope, 0},
                            new float[] {e * 18 / slope, -12 / slope, 0},
                            new float[] {0, 0, 1},
                            e * 40,
                            -12,
                            0);
                    Machinery.field(k, r, 1, slope - 1, zc - 11.8f, zc + 11.8f, 0, i % 3 == 0 ? 9 : 6.5f, 1.3f);
                    k.box(slope / 2, .2f, zc + 12.5f, slope / 2, .5f, .4f, PLATE);
                    k.reset();
                    k.frame(new float[] {1, 0, 0}, new float[] {0, -1, 0}, new float[] {0, 0, 1}, 0, -30, 0);
                    Machinery.field(k, r, e > 0 ? 7 : -26, e > 0 ? 26 : -7, zc - 12, zc + 12, 0, 8.5f, 1.3f);
                    k.reset();
                }
            }
        }
    }

    /** Where the belly guns sit. */
    private void keel() {
        float[][] keel = clip(
                new float[][] {h(-124, 1, 1, 2, -30), h(-104, 6, 1, 6, -30), h(150, 6, 1, 6, -30), h(172, 1, 1, 2, -30)
                },
                z0,
                z1);
        k.frontCap = bow ? null : CUT;
        k.backCap = bow ? CUT : null;
        k.shell(0, HULL, keel, (x, y, z) -> k.facet == 1 ? ARMOR2 : k.facet == 2 ? PLATE2 : DARK);
        for (float z = -100; z < 150; z += 12.5f) {
            if (z > z0 && z < z1 - 1) {
                for (int e = -1; e <= 1; e += 2) {
                    k.box(e * 6.2f, -31.5f, z + 6, .3f, .25f, 4.4f, EMBER);
                    k.box(e * 6.1f, -31.5f, z, .5f, 1.4f, .5f, PLATE2);
                }
            }
        }
        for (float z : new float[] {-90, 70}) {
            if (z > z0 && z < z1) {
                k.box(0, -36.2f, z, 5, .7f, 5, ARMOR2);
                k.box(0, -37, z, 3.6f, .5f, 3.6f, DARK);
            }
        }
    }

    /** Slung under the keel, open at both ends. */
    private void hangar() {
        float[][] bay = clip(
                new float[][] {h(-52, 13, 5, 5, -38), h(-46, 15, 6, 6, -38), h(26, 15, 6, 6, -38), h(32, 13, 5, 5, -38)
                },
                z0,
                z1);
        k.frontCap = bow ? DARK : CUT;
        k.backCap = bow ? CUT : DARK;
        k.shell(0, Kit.SLAB, bay, (x, y, z) -> k.facet == 1 || k.facet == 3 ? ARMOR2 : PLATE);
        float mouthZ = bow ? -52.2f : 32.2f, out = bow ? -1 : 1;
        k.box(0, -38, mouthZ, 10, 3.4f, .2f, SLIT);
        k.box(0, -35.2f, mouthZ + out * .2f, 9.4f, .3f, .3f, HOT);
        k.box(0, -41.4f, mouthZ + out * 2.6f, 9.6f, .3f, 2.8f, PLATE2);
        for (int i = -3; i <= 3; i++) {
            k.box(i * 3.1f, -38, mouthZ + out * .5f, .25f, 3.2f, .5f, PLATE);
            k.box(i * 3.1f, -41, mouthZ + out * 5.3f, .3f, .15f, .15f, LAMP);
        }
        k.box(0, -34.2f, mouthZ + out * .6f, 11.5f, .6f, 1, ARMOR);
        for (int e = -1; e <= 1; e += 2) {
            Machinery.wall(k, e, e * 15);
            Machinery.field(k, r, -39.8f, -35.8f, Math.max(z0, -44), Math.min(z1, 24), 0, 3.5f, .7f);
            k.reset();
        }
        k.frame(new float[] {1, 0, 0}, new float[] {0, -1, 0}, new float[] {0, 0, 1}, 0, -44, 0);
        Machinery.field(k, r, -9, 9, Math.max(z0, -42), Math.min(z1, 22), 0, 4.5f, .9f);
        k.reset();
    }

    /** Either side of the trench. Guns stand on the tall stretches. */
    private void ridges() {
        float[][] ridge = {
            h(-178, 8, 1, 11, 13),
            h(-166, 9, 11, 11, 13),
            h(-120, 9, 11, 11, 13),
            h(-119, 9, 7.5f, 11, 13),
            h(-70, 9, 7.5f, 11, 13),
            h(-69, 9, 11, 11, 13),
            h(-30, 9, 11, 11, 13),
            h(-29, 9, 7.5f, 11, 13),
            h(29, 9, 7.5f, 11, 13),
            h(30, 9, 11, 11, 13),
            h(70, 9, 11, 11, 13),
            h(71, 9, 7.5f, 11, 13),
            h(109, 9, 7.5f, 11, 13),
            h(110, 9, 11, 11, 13),
            h(170, 9, 11, 11, 13)
        };
        float[][] rs = clip(ridge, z0, z1);
        for (int e = -1; e <= 1; e += 2) {
            k.frontCap = bow ? null : CUT;
            k.backCap = bow ? CUT : null;
            k.shell(
                    e * 30,
                    RIDGE,
                    rs,
                    (x, y, z) -> k.facet == 0 ? PLATE : k.facet == 1 ? (y > 21.5f ? ARMOR : ARMOR2) : PLATE2);
            for (float z = -162.5f; z < 165; z += 25) {
                if (z < z0 || z > z1) {
                    continue;
                }
                // The trench's own walls: what you see most of, from closest up.
                // Buttresses, each with a slit of light
                k.box(e * 20.5f, 11, z + 12.5f, .7f, 9, .8f, PLATE);
                k.box(e * 20.2f, 19.2f, z + 12.5f, .9f, 1, 1.1f, ARMOR);
                k.box(e * 19.7f, 10.5f, z + 12.5f, .12f, 5.5f, .16f, EMBER);
                // Ledges
                k.box(e * 20.6f, 9.6f, z, .5f, .3f, 11.7f, PLATE);
                k.box(e * 20.5f, 15, z, .55f, .22f, 11.7f, ARMOR2);
                k.box(e * 20.75f, 9.1f, z, .25f, .12f, 11, SLIT);
                Machinery.wall(k, -e, e * 21);
                Machinery.field(k, r, 2.6f, 9.1f, z - 11.6f, z + 11.6f, 0, 4, .8f);
                Machinery.field(k, r, 10, 14.7f, z - 11.6f, z + 11.6f, 0, 3.3f, .7f);
                k.reset();
                Machinery.wall(k, e, e * 39);
                Machinery.field(k, r, 2.6f, 14.6f, z - 11.8f, z + 11.8f, 0, 5.4f, .9f);
                k.reset();
                k.box(e * 39.3f, 9, z + 12.5f, .5f, 6.5f, .5f, PLATE);
            }
            // Along the top: machinery, with room left around the guns.
            float[][] tops = {
                {-165, -147.5f, 24},
                {-132.5f, -120.5f, 24},
                {-118.5f, -70.5f, 20.5f},
                {-68.5f, -57.5f, 24},
                {-42.5f, -30.5f, 24},
                {-28.5f, -.1f, 20.5f},
                {.1f, 28.5f, 20.5f},
                {30.5f, 42.5f, 24},
                {57.5f, 69.5f, 24},
                {71.5f, 108.5f, 20.5f},
                {110.5f, 122.5f, 24},
                {137.5f, 143.5f, 24}
            };
            for (float[] q : tops) {
                if (q[0] >= z0 && q[1] <= z1) {
                    Machinery.field(
                            k, r, e * 30 - 5.4f, e * 30 + 5.4f, q[0], q[1], q[2], 3.5f, q[2] < 21 ? 1.7f : 1.1f);
                }
            }
            for (float z : Machinery.MOUNTS) {
                if (z > z0 && z < z1) { // What each gun stands on
                    k.box(e * 30, 24.4f, z, 6.4f, .7f, 6.4f, ARMOR2);
                    k.frame(new float[] {1, 0, 0}, new float[] {0, 0, 1}, new float[] {0, 1, 0}, e * 30, 0, z);
                    k.hoop(0, 0, 25, 26, 5.4f, 5, 3.6f, 16, PLATE, DARK, PLATE2);
                    k.reset();
                    for (int q = -1; q <= 1; q += 2) {
                        k.box(e * 30 + q * 6.5f, 24.3f, z, .3f, .25f, 6, EMBER);
                        for (int c = -1; c <= 1; c += 2) {
                            k.box(e * 30 + q * 5.4f, 25.4f, z + c * 5.4f, .7f, .6f, .7f, PLATE);
                        }
                    }
                }
            }
            for (float z : new float[] {-95, 14, 90}) {
                if (z > z0 && z < z1) {
                    Machinery.dish(k, e * 31, 20.5f, z, 3.4f, e);
                    k.bar(
                            new float[] {e * 34, 20, z + 7},
                            new float[] {e * 34.6f, 33 + r.nextFloat() * 6, z + 8},
                            .2f,
                            DARK);
                    k.bar(
                            new float[] {e * 33, 20, z + 8},
                            new float[] {e * 33.2f, 29 + r.nextFloat() * 6, z + 9},
                            .14f,
                            DARK);
                }
            }
        }
    }

    /** Along the flanks, bow half only (they stop just past the middle). */
    private void gunDecks() {
        float[][] deck = clip(
                new float[][] {h(-110, 3, 3, 3, -5), h(-98, 7, 5, 5, -5), h(-4, 7, 5, 5, -5), h(6, 4, 3, 3, -5)},
                z0,
                z1);
        for (int e = -1; e <= 1; e += 2) {
            k.frontCap = bow ? null : CUT;
            k.backCap = bow ? CUT : null;
            k.shell(
                    e * 47,
                    Kit.SLAB,
                    deck,
                    (x, y, z) -> k.facet == 0
                            ? PLATE
                            : k.facet == 1 ? ARMOR : k.facet == 2 ? PLATE2 : k.facet == 3 ? ARMOR2 : DARK);
            if (!bow) {
                continue;
            }
            for (float z : new float[] {-84, -20}) {
                k.box(e * 47, .2f, z, 5.6f, .4f, 6, ARMOR2);
                k.frame(new float[] {1, 0, 0}, new float[] {0, 0, 1}, new float[] {0, 1, 0}, e * 47, 0, z);
                k.hoop(0, 0, .6f, 1.4f, 5, 4.6f, 3.4f, 16, PLATE, DARK, PLATE2);
                k.reset();
            }
            Machinery.field(k, r, e * 47 - 4, e * 47 + 4, -76, -28, 0, 2.8f, 1.1f);
            for (float z = -92; z < -6; z += 10.4f) {
                Machinery.casemate(k, e, e * 53.8f, -4.8f, z);
            }
            for (float z = -86.8f; z < -8; z += 10.4f) {
                k.box(e * 54, -4.8f, z, .4f, 2.6f, 1.4f, ARMOR);
                k.box(e * 54.3f, -4.8f, z, .2f, .2f, 1, SLIT);
            }
            // Braces under it
            for (float z = -94; z < 0; z += 18) {
                k.bar(new float[] {e * 50, -9.6f, z}, new float[] {e * 37.5f, -16, z}, .6f, PLATE2);
                k.bar(new float[] {e * 45, -10, z + 9}, new float[] {e * 38.5f, -14.5f, z + 9}, .4f, DARK);
            }
        }
    }

    /**
     * The ship's open back: a spine of armored segments with heat showing between them, pipes either side, and
     * machinery along the floor.
     */
    private void trench() {
        for (float z = -192; z < 128; z += 11) {
            float zc = z + 4.5f;
            if (zc < z0 || zc > z1) {
                continue;
            }
            k.block(-3.2f, 3.2f, zc - 4.5f, zc + 4.5f, 2, 3.8f, .5f, ARMOR2);
            k.block(-1.4f, 1.4f, zc - 3.6f, zc - .3f, 3.8f, 4.5f, .2f, ARMOR);
            k.block(-1.4f, 1.4f, zc + .3f, zc + 3.6f, 3.8f, 4.5f, .2f, ARMOR);
            for (int e = -1; e <= 1; e += 2) {
                k.box(e * 3.7f, 2.6f, zc, .8f, .6f, 2.2f, PLATE);
                k.box(e * 3.8f, 3.3f, zc, .5f, .15f, 1.6f, DARK);
                for (int q = -1; q <= 1; q++) {
                    k.bar(
                            new float[] {e * 4.4f, 2.5f, zc + q * 1.3f},
                            new float[] {e * 8.6f, 2.5f, zc + q * 1.3f},
                            .16f,
                            PLATE2);
                }
                k.box(e * 2.4f, 3.9f, zc - 3, .25f, .15f, .8f, DARK);
                k.box(e * 2.4f, 3.9f, zc + 3, .25f, .15f, .8f, DARK);
            }
            k.box(0, 2.6f, zc + 5.5f, 2.3f, .5f, 1, EMBER);
            for (int q = -1; q <= 1; q++) {
                k.box(q * 1.4f, 2.9f, zc + 5.5f, .16f, .55f, 1.1f, DARK);
            }
        }
        for (float z = -175; z < 165; z += 25) {
            if (z >= z0 && z < z1) {
                float end = Math.min(z + 25, z1);
                for (int e = -1; e <= 1; e += 2) {
                    // A frame across the floor
                    k.box(e * 13, 2.3f, z, 7.6f, .35f, .4f, PLATE);
                    // Pipes
                    for (int q = 0; q < 3; q++) {
                        k.bar(
                                new float[] {e * (8.7f + q * .85f), 2.7f + (q == 1 ? .3f : 0), z},
                                new float[] {e * (8.7f + q * .85f), 2.7f + (q == 1 ? .3f : 0), end},
                                q == 1 ? .42f : .3f,
                                q == 1 ? ARMOR2 : PLATE2);
                    }
                    k.bar(new float[] {e * 19.6f, 2.8f, z}, new float[] {e * 19.6f, 2.8f, end}, .5f, PLATE2);
                    k.bar(new float[] {e * 18.6f, 2.4f, z}, new float[] {e * 18.6f, 2.4f, end}, .25f, ARMOR2);
                    // Clamps over them
                    for (float q = z + 4; q < end; q += 8.3f) {
                        k.box(e * 9.6f, 2.9f, q, 1.7f, .75f, .22f, PLATE);
                    }
                    Machinery.field(k, r, e > 0 ? 11.2f : -18, e > 0 ? 18 : -11.2f, z + .6f, end - .6f, 2, 2.9f, 1);
                }
            }
        }
    }

    /** They arch over the trench. Dreadnought.BOXES has one box for each. */
    private void ribs() {
        for (float z : Machinery.RIBS) {
            if (z > z0 && z < z1) {
                float[] prev = null, low = null;
                for (int i = 0; i <= 12; i++) {
                    double a = Math.PI * i / 12;
                    float co = (float) Math.cos(a), si = (float) Math.sin(a);
                    float[] q = {co * 30, 23 + si * 8.5f, z}, p = {co * 27.6f, 21.6f + si * 7.6f, z};
                    if (prev != null) {
                        k.bar(prev, q, .8f, i > 4 && i < 9 ? ARMOR : ARMOR2);
                        k.bar(low, p, .4f, PLATE2);
                        k.bar((i & 1) == 0 ? prev : low, (i & 1) == 0 ? p : q, .24f, PLATE2);
                    }
                    prev = q;
                    low = p;
                }
                for (int i = -1; i <= 1; i += 2) {
                    k.box(i * 8, 30.7f, z, 2.6f, .22f, .95f, EMBER);
                    k.light(i * 27, 27.2f, z, .3f, LAMP);
                }
                k.block(-2.4f, 2.4f, z - 1.6f, z + 1.6f, 31.8f, 33.2f, .4f, ARMOR);
                k.blade(
                        new float[][] {b(0, 33, z - 1.4f, z + 1.6f, .4f), b(0, 40, z + 1.2f, z + 2.6f, .12f)},
                        new float[][] {ARMOR},
                        EMBER,
                        false);
            }
        }
    }

    /** Two blades reaching out ahead of the bow, hot along their edges. */
    private void jaws() {
        for (int e = -1; e <= 1; e += 2) {
            k.shell(
                    e * 28,
                    EDGE,
                    new float[][] {
                        h(-266, .3f, .4f, .4f, -5),
                        h(-242, 4.5f, 3.5f, 4.5f, -5.5f),
                        h(-214, 9, 6.5f, 7, -6),
                        h(-198, 10, 8, 7, -6),
                        h(-160, 10, 9, 7, -5)
                    },
                    (x, y, z) -> k.facet == 0
                            ? ARMOR
                            : k.facet == 1
                                    ? (z < -214 ? ARMOR2 : PLATE)
                                    : k.facet == 2 ? (z < -200 ? EMBER : DARK) : k.facet == 3 ? PLATE2 : DARK);
            Machinery.field(k, r, e * 28 - 2, e * 28 + 2, -211, -181, 1.1f, 2.4f, 1.6f);
            // Teeth of armor along the edges
            for (int i = 0; i < 5; i++) {
                float z = -236 + i * 6, w = 4.8f + i * 1.05f;
                for (int q = -1; q <= 1; q += 2) {
                    k.box(e * 28 + q * w, -5.6f, z, .7f, 1.6f + i * .25f, .7f, PLATE);
                }
            }
            // A barb on the outside of each
            k.blade(
                    new float[][] {b(e * 37, -4, -222, -190, 1.6f), b(e * 52, -2, -206, -186, .5f)},
                    new float[][] {ARMOR2},
                    EMBER,
                    false);
            k.blade(
                    new float[][] {b(e * 37, -8, -212, -188, 1), b(e * 46, -13, -200, -186, .3f)},
                    new float[][] {PLATE2},
                    EMBER,
                    false);
            // A tusk either side of the trench's mouth
            k.blade(
                    new float[][] {b(e * 20.5f, 2, -200, -192, 1), b(e * 19.5f, 15, -196, -193, .25f)},
                    new float[][] {ARMOR},
                    EMBER,
                    false);
            k.bar(new float[] {e * 20, -4, -199}, new float[] {e * 13, -8, -199.6f}, .6f, PLATE2);
            k.bar(new float[] {e * 20, -11, -199}, new float[] {e * 13, -10, -199.6f}, .6f, PLATE2);
        }
    }

    /** The mouth between the jaws, and the great gun slung below it. */
    private void mouth() {
        k.box(0, -9, -200.3f, 15, 2.2f, .4f, SLIT);
        for (int i = -9; i <= 9; i++) {
            k.box(i * 1.6f, -9, -200.8f, .28f, 2.8f, .5f, i % 3 == 0 ? PLATE : DARK);
        }
        k.box(0, -5.4f, -200.6f, 17, .8f, .8f, ARMOR);
        k.box(0, -12.6f, -200.6f, 17, .8f, .8f, ARMOR);
        k.box(0, -6.6f, -200.9f, 14.4f, .18f, .3f, HOT);
        k.gun(0, -21, -248, -196, 1.15f, DARK, PLATE, HOT);
        for (int i = 0; i < 7; i++) {
            float z = -232 + i * 4.6f;
            k.hoop(0, -21, z, z + 1.3f, 2.7f, 2.7f, 1.2f, 10, i % 2 == 0 ? ARMOR2 : PLATE2, DARK, PLATE2);
            if (i < 6) {
                k.tube(0, -21, z + 2.6f, z + 3.2f, 1.6f, 1.6f, 10, SLIT);
            }
        }
        for (int e = -1; e <= 1; e += 2) {
            k.bar(new float[] {e * 2.4f, -20, -204}, new float[] {e * 9, -15, -199.5f}, .5f, PLATE2);
            k.bar(new float[] {e * 2.4f, -22, -206}, new float[] {e * 7, -23, -199.5f}, .5f, PLATE2);
        }
        k.block(-6, 6, -199, -178, 2, 2.6f, .3f, PLATE2);
    }

    /** Three tiers, with the bridge in the top one. */
    private void tower() {
        k.frontCap = PLATE2;
        k.shell(
                0,
                TIER,
                new float[][] {h(168, 28, 14, 14, 16), h(196, 28, 14, 14, 16)},
                (x, y, z) -> k.facet == 0 ? PLATE : k.facet == 1 ? ARMOR : PLATE2);
        k.shell(
                0,
                TIER,
                new float[][] {h(171, 14, 8, 8, 38), h(177, 20, 8, 8, 38), h(196, 20, 8, 8, 38)},
                (x, y, z) -> k.facet == 0 ? PLATE : k.facet == 1 ? ARMOR2 : PLATE);
        k.shell(
                0,
                TIER,
                new float[][] {h(176, 9, 6, 6, 52), h(181, 13, 6, 6, 52), h(195, 13, 6, 6, 52)},
                (x, y, z) -> k.facet == 0 ? ARMOR : k.facet == 1 ? ARMOR2 : PLATE2);
        // The bridge windows, under a brow
        for (int i = -9; i <= 9; i++) {
            k.box(i * .82f, 53, 177.4f, .3f, .55f, 1.4f, HOT);
        }
        k.box(0, 54.6f, 177.4f, 9, .6f, 2, ARMOR);
        k.box(0, 51.8f, 177.2f, 8.4f, .35f, 1.7f, PLATE);
        k.box(0, 49.4f, 177.6f, 7, .12f, 1.2f, SLIT);
        for (int e = -1; e <= 1; e += 2) {
            Machinery.wall(k, e, e * 28);
            Machinery.field(k, r, 3, 22, 169, 195, 0, 3.8f, .9f);
            k.reset();
            Machinery.wall(k, e, e * 20);
            Machinery.field(k, r, 31, 41.5f, 178, 195, 0, 3.2f, .7f);
            k.reset();
            // The face you fly toward
            k.frame(new float[] {1, 0, 0}, new float[] {0, 0, -1}, new float[] {0, 1, 0}, 0, 0, 168);
            Machinery.field(k, r, e > 0 ? 18.5f : -27, e > 0 ? 27 : -18.5f, 3, 23, 0, 2.8f, .8f);
            k.reset();
            Machinery.field(k, r, e > 0 ? 20.4f : -25, e > 0 ? 25 : -20.4f, 170, 195, 30, 2.8f, 1.4f);
            Machinery.field(k, r, e > 0 ? 13.2f : -18, e > 0 ? 18 : -13.2f, 179, 195, 46, 2.4f, 1.2f);
            // Horns sweep up and out from the second tier.
            k.blade(
                    new float[][] {
                        b(e * 20, 38, 174, 195, 1.6f), b(e * 34, 52, 186, 200, 1), b(e * 45, 76, 198, 204, .3f)
                    },
                    new float[][] {PLATE, ARMOR},
                    EMBER,
                    false);
            k.blade(
                    new float[][] {b(e * 8, 57, 183, 194, .9f), b(e * 12, 82, 196, 201, .25f)},
                    new float[][] {ARMOR2},
                    EMBER,
                    false);
            for (int i = 0; i < 3; i++) {
                k.bar(
                        new float[] {e * (3 + i * 1.6f), 57, 185 + i * 2},
                        new float[] {e * (3.2f + i * 1.7f), 66 + (i * 7) % 5 * 2, 186 + i * 2},
                        .14f,
                        DARK);
            }
            // The two lesser towers beside the reactor.
            k.shell(
                    e * 31,
                    TIER,
                    new float[][] {h(145, 5, 6, 6, 30), h(148, 6, 6, 6, 30), h(163, 6, 6, 6, 30)},
                    (x, y, z) -> k.facet == 0 ? PLATE : k.facet == 1 ? ARMOR2 : PLATE2);
            k.shell(
                    e * 31,
                    TIER,
                    new float[][] {h(148, 3.4f, 3, 3, 39), h(151, 4.6f, 3, 3, 39), h(161, 4.6f, 3, 3, 39)},
                    (x, y, z) -> k.facet == 0 ? ARMOR : k.facet == 1 ? ARMOR2 : PLATE);
            for (int i = -3; i <= 3; i++) {
                k.box(e * 31 + i * .8f, 39.4f, 149.1f, .28f, .4f, 1, HOT);
            }
            k.box(e * 31, 40.6f, 149, 3.4f, .35f, 1.6f, ARMOR);
            Machinery.dish(k, e * 31, 42, 156, 2.6f, e);
            k.bar(new float[] {e * 33.5f, 42, 160}, new float[] {e * 34, 56, 161}, .2f, DARK);
            k.light(e * 34, 56, 161, .25f, EMBER);
            Machinery.wall(k, e, e * 37);
            Machinery.field(k, r, 25, 33, 149, 162, 0, 2.6f, .6f);
            k.reset();
        }
        // The crown
        k.blade(
                new float[][] {b(0, 57, 181, 195, 1.1f), b(0, 80, 192, 201, .7f), b(0, 100, 200, 204, .25f)},
                new float[][] {ARMOR, ARMOR2},
                EMBER,
                false);
        // The ring the reactor sits in, braced to the walls.
        k.hoop(0, 17, 159, 169, 17.5f, 18.5f, 14, 28, ARMOR, new float[] {.8f, .16f, .06f, .5f}, PLATE2);
        for (int i = 0; i < 14; i++) {
            double a = i * Math.PI / 7 + .2;
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.bar(
                    new float[] {co * 17.6f, 17 + si * 17.6f, 158.6f},
                    new float[] {co * 18.7f, 17 + si * 18.7f, 169},
                    .7f,
                    PLATE2);
            k.bar(
                    new float[] {co * 14.6f, 17 + si * 14.6f, 158.7f},
                    new float[] {co * 17, 17 + si * 17, 158.7f},
                    .35f,
                    i % 2 == 0 ? HOT : DARK);
        }
        k.tube(0, 17, 167.5f, 168.3f, 14, 14, 24, DARK);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.bar(
                    new float[] {co * 4, 17 + si * 4, 167.3f},
                    new float[] {co * 13.6f, 17 + si * 13.6f, 167.3f},
                    .3f,
                    PLATE2);
        }
        for (int e = -1; e <= 1; e += 2) {
            for (int i = 0; i < 3; i++) {
                k.bar(
                        new float[] {e * 15, 26 - i * 2.4f, 160 + i * 3},
                        new float[] {e * 21, 23 - i * 2, 160 + i * 3},
                        .7f,
                        PLATE2);
                k.bar(
                        new float[] {e * 16, 8 + i * 2, 160 + i * 3},
                        new float[] {e * 21, 6 + i * 2, 160 + i * 3},
                        .7f,
                        PLATE2);
            }
        }
        // The pipes run up into it
        for (int e = -1; e <= 1; e += 2) {
            for (int q = 0; q < 3; q++) {
                k.bar(
                        new float[] {e * (8.7f + q * .85f), 2.8f, 128},
                        new float[] {e * (6.4f + q * 2.4f), 6 + q, 157},
                        q == 1 ? .5f : .34f,
                        q == 1 ? ARMOR2 : PLATE2);
            }
        }
        k.block(-4.2f, 4.2f, 128, 140, 2, 4.8f, .8f, ARMOR2);
        k.block(-2, 2, 131, 139, 4.8f, 5.7f, .3f, ARMOR);
        k.block(-.4f, .4f, 131.5f, 138.5f, 5.7f, 5.85f, 0, EMBER);
    }

    /** Three cowls, and a blade of a wing either side. */
    private void stern() {
        for (int i = -1; i <= 1; i++) {
            k.hoop(i * 26, -14, 196.5f, 205, 15.4f, 14.2f, 12.5f, 28, ARMOR, DARK, PLATE2);
            for (int q = 0; q < 14; q++) {
                double a = q * Math.PI / 7 + .22;
                float co = (float) Math.cos(a), si = (float) Math.sin(a);
                k.bar(
                        new float[] {i * 26 + co * 15.5f, -14 + si * 15.5f, 197},
                        new float[] {i * 26 + co * 14, -14 + si * 14, 206},
                        .55f,
                        q % 2 == 0 ? PLATE : ARMOR2);
            }
            k.tube(i * 26, -14, 200.1f, 200.6f, 12.5f, 12.5f, 24, DARK);
            // What glows in the socket when the engine is gone
            for (int q = 0; q < 6; q++) {
                double a = q * 1.0472 + .52;
                k.box(i * 26 + (float) Math.cos(a) * 6, -14 + (float) Math.sin(a) * 6, 200.8f, .9f, .9f, .3f, CUT);
            }
        }
        for (int e = -1; e <= 1; e += 2) {
            // Small thrusters between the big ones
            for (int q = 0; q < 2; q++) {
                k.nozzle(e * 13, q == 0 ? -1.2f : -27, 203, 2.2f, PLATE2, CUT);
            }
            k.blade(
                    new float[][] {b(e * 39, -6, 58, 197, 4), b(e * 62, -6, 113, 198, 2.6f), b(e * 86, -6, 170, 199, 1)
                    },
                    new float[][] {PLATE, ARMOR},
                    EMBER,
                    false);
            k.blade(
                    new float[][] {b(e * 80, -5, 168, 199, 1), b(e * 90, 16, 188, 203, .3f)},
                    new float[][] {ARMOR2},
                    EMBER,
                    false);
            k.blade(
                    new float[][] {b(e * 80, -7, 170, 199, 1), b(e * 86, -22, 188, 202, .3f)},
                    new float[][] {ARMOR2},
                    EMBER,
                    false);
            for (int i = 0; i < 4; i++) {
                k.nozzle(e * (44 + i * 4.6f), -6, 200, 1.8f - i * .16f, PLATE2, CUT);
            }
            // Fences along the wings
            for (int i = 0; i < 3; i++) {
                float x = e * (45 + i * 8), lead = 74 + i * 24;
                for (int q = -1; q <= 1; q += 2) {
                    k.box(
                            x,
                            -6 + q * (3.5f - i * .55f),
                            (lead + 192) / 2 + 6,
                            .35f,
                            .5f,
                            (192 - lead) / 2 - 8,
                            i == 1 ? ARMOR2 : PLATE);
                }
            }
            // The wing thins toward its tip, so what stands on it leans with it.
            float turn = .0565f;
            k.frame(new float[] {e, -turn, 0}, new float[] {0, 1, 0}, new float[] {0, 0, 1}, e * 39, -2.5f, 0);
            Machinery.field(k, r, 7, 13.4f, 118, 184, 0, 3.4f, 1);
            Machinery.field(k, r, 14.6f, 21.4f, 142, 186, 0, 3.2f, .8f);
            k.reset();
            k.light(e * 90, 16.4f, 203, .5f, LAMP);
            k.light(e * 86, -22.4f, 202, .5f, LAMP);
        }
        // A fin under the stern
        k.blade(
                new float[][] {b(0, -30, 126, 199, 3), b(0, -48, 150, 201, 2), b(0, -67, 180, 205, .5f)},
                new float[][] {PLATE2, ARMOR},
                EMBER,
                false);
    }

    /** Only shows once the halves part: decks, torn beams and fire. */
    private void brokenEnd() {
        float cut = bow ? -.5f : .5f;
        for (int i = 0; i < 90; i++) {
            k.box(
                    (r.nextFloat() - .5f) * 74,
                    -12 + (r.nextFloat() - .5f) * 26,
                    cut * (1 + r.nextFloat() * 8),
                    .4f + r.nextFloat() * 3,
                    .3f + r.nextFloat() * 1.6f,
                    .5f + r.nextFloat() * 5,
                    i % 3 == 0 ? CUT : i % 3 == 1 ? DARK : PLATE2);
        }
        for (int i = -3; i <= 3; i++) {
            k.box(0, -13 + i * 4, cut * 2.5f, 34 - Math.max(0, -i) * 2.5f, .25f, 3, PLATE2);
        }
    }

    /** A stretch of the hull with a ball around it, so that what is out of view can be skipped. */
    static final class Slice {
        float[] faces;
        Gfx.Mesh mesh;
        float x, y, z, r;

        void draw() {
            if (mesh == null) {
                mesh = new Gfx.Mesh(faces, faces.length, android.opengl.GLES30.GL_TRIANGLES);
                faces = null;
            }
            mesh.draw();
        }
    }
}
