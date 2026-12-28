package io.github.lionblaze55.cobaltwing.render;

import java.util.Random;

import io.github.lionblaze55.cobaltwing.render.Ships.Kit;
import static io.github.lionblaze55.cobaltwing.render.Ships.b;
import static io.github.lionblaze55.cobaltwing.render.Ships.c;
import static io.github.lionblaze55.cobaltwing.render.Ships.h;
import static io.github.lionblaze55.cobaltwing.render.Ships.lit;

/**
 * The Hollow dreadnought, at full size in meters, in the same language as their fighters: dark plate, blood-red
 * armor, edges that glow. Two jaws reach out ahead of the bow, a trench runs down its back between armored ridges
 * to the reactor, a crowned tower stands over the stern, and bladed wings spread either side of the engines.
 *
 * Its solid parts follow World.CAP_BOXES, so what you see is what you can hit. It is built as two halves, which
 * come apart when the reactor goes. Engines, reactor and guns are separate meshes, so each can disappear when it is
 * shot off.
 */
final class Capital {
    private Capital() {}

    private static final float[] PLATE = c(.21f, .20f, .25f), PLATE2 = c(.145f, .14f, .18f), DECK = c(.10f, .10f, .125f), DARK = c(.05f, .05f, .065f);
    private static final float[] ARMOR = c(.38f, .13f, .16f), ARMOR2 = c(.25f, .09f, .12f);
    private static final float[] EMBER = {1.25f, .12f, .04f, .8f}, WINDOW = lit(1.25f, .5f, .14f), HOT = lit(1.6f, .75f, .3f), CUT = {1.1f, .4f, .1f, .7f};
    /** Outlines for Kit.shell: the hull (an armored belt over a sloped belly), a ridge, and a blade's edge. */
    private static final float[][] HULL = {{1, 1}, {1, 0}, {.7f, -1}}, RIDGE = {{.62f, 1}, {1, .2f}, {1, -1}}, TIER = {{.8f, 1}, {1, .6f}, {1, -1}}, EDGE = {{.25f, 1}, {1, .1f}, {1, -.3f}, {.3f, -1}};

    /** The part of a run of cross-sections that lies between z0 and z1, or null if none does. */
    private static float[][] clip(float[][] st, float z0, float z1) {
        float a = Math.max(z0, st[0][0]), e = Math.min(z1, st[st.length - 1][0]);
        if (e - a < .01f) return null;
        java.util.ArrayList<float[]> out = new java.util.ArrayList<>();
        out.add(at(st, a));
        for (float[] q : st) if (q[0] > a + .01f && q[0] < e - .01f) out.add(q);
        out.add(at(st, e));
        return out.toArray(new float[0][]);
    }
    private static float[] at(float[][] st, float z) {
        int i = 0; while (i + 2 < st.length && st[i + 1][0] < z) i++;
        float[] a = st[i], b = st[i + 1], q = new float[a.length]; float f = (z - a[0]) / (b[0] - a[0]);
        for (int k = 0; k < q.length; k++) q[k] = a[k] + (b[k] - a[k]) * f;
        q[0] = z;
        return q;
    }

    /** which: 0 the bow half, 1 the stern half. */
    static Gfx.Mesh half(int which) {
        final Kit k = new Kit();
        final Random r = new Random(40 + which);
        final float z0 = which == 0 ? -400 : 0, z1 = which == 0 ? 0 : 400;
        final boolean bow = which == 0;

        // ---- The hull: a deck, an armored belt down each side, and a belly that slopes in to the keel.
        float[][] hull = new float[17][];
        for (int i = 0; i <= 16; i++) { float z = -200 + i * 25; hull[i] = h(z, z < -190 ? 36 : z < -160 ? 39 : 40, 14, z < -190 ? 12 : z < -160 ? 15 : 18, -12); }
        float[][] st = clip(hull, z0, z1);
        k.frontCap = bow ? DARK : CUT; k.backCap = bow ? CUT : DARK;
        k.shell(0, HULL, st, (x, y, z) -> k.facet == 0 ? DECK : k.facet == 1 ? (((int) Math.floor((z + 200) / 25) & 1) == 0 ? PLATE : PLATE2) : k.facet == 2 ? PLATE2 : DARK);
        for (int i = 0; i < 16; i++) {
            float zc = -187.5f + i * 25;
            if (zc < z0 || zc > z1) continue;
            for (int e = -1; e <= 1; e += 2) {
                if (i % 2 == 1 && i != 5 && i != 11) { // Slabs of armor bolted over the belt, with heat showing under each.
                    k.box(e * 40.6f, -4.6f, zc, .8f, 5.6f, 10.6f, ARMOR); k.box(e * 40.9f, -4.6f, zc, .7f, 3.4f, 8.4f, ARMOR2);
                    k.box(e * 40.4f, -11.3f, zc, .5f, .4f, 10.6f, EMBER);
                } else if (i == 5 || i == 11) { // A hangar mouth.
                    k.box(e * 40.25f, -5.5f, zc, .3f, 4.6f, 10, DARK); k.box(e * 40.35f, -5.5f, zc, .3f, 2.6f, 8, WINDOW);
                    for (int b = -2; b <= 2; b++) k.box(e * 40.7f, -5.5f, zc + b * 3.6f, .35f, 3.4f, .5f, PLATE);
                    k.box(e * 40.6f, -1.2f, zc, .6f, .5f, 10.4f, ARMOR); k.box(e * 40.6f, -9.9f, zc, .6f, .5f, 10.4f, ARMOR);
                } else { // Rows of windows.
                    for (int row = 0; row < 2; row++) for (int w = -3; w <= 3; w++) if (r.nextInt(4) > 0) k.box(e * 40.1f, -3.2f - row * 4.2f, zc + w * 2.9f, .15f, .5f, .95f, WINDOW);
                    k.box(e * 40.3f, -11.3f, zc, .4f, .3f, 11, DARK);
                }
                k.box(e * 40.4f, -5, zc + 12.5f, .6f, 6.8f, .5f, DARK); // A rib between panels
                if (r.nextInt(3) == 0) k.box(e * (16 + r.nextFloat() * 8), -30.6f, zc, 3 + r.nextFloat() * 3, .8f, 5, PLATE2);
            }
        }
        // The keel, where the belly guns sit.
        float[][] keel = clip(new float[][]{h(-124, 1, 1, 2, -30), h(-104, 6, 1, 6, -30), h(150, 6, 1, 6, -30), h(172, 1, 1, 2, -30)}, z0, z1);
        k.frontCap = bow ? null : CUT; k.backCap = bow ? CUT : null;
        k.shell(0, HULL, keel, (x, y, z) -> k.facet == 1 ? ARMOR2 : k.facet == 2 ? PLATE2 : DARK);
        for (float z = -100; z < 150; z += 25) if (z > z0 && z < z1 - 1) for (int e = -1; e <= 1; e += 2) k.box(e * 6.2f, -31.5f, z + 12, .3f, .35f, 9, EMBER);

        // ---- The ridges either side of the trench. Guns stand on the tall stretches.
        float[][] ridge = {h(-178, 8, 1, 11, 13), h(-166, 9, 11, 11, 13), h(-120, 9, 11, 11, 13), h(-119, 9, 7.5f, 11, 13), h(-70, 9, 7.5f, 11, 13), h(-69, 9, 11, 11, 13), h(-30, 9, 11, 11, 13), h(-29, 9, 7.5f, 11, 13),
            h(29, 9, 7.5f, 11, 13), h(30, 9, 11, 11, 13), h(70, 9, 11, 11, 13), h(71, 9, 7.5f, 11, 13), h(109, 9, 7.5f, 11, 13), h(110, 9, 11, 11, 13), h(170, 9, 11, 11, 13)};
        float[][] rs = clip(ridge, z0, z1);
        for (int e = -1; e <= 1; e += 2) {
            k.frontCap = bow ? null : CUT; k.backCap = bow ? CUT : null;
            k.shell(e * 30, RIDGE, rs, (x, y, z) -> k.facet == 0 ? PLATE : k.facet == 1 ? (y > 21.5f ? ARMOR : ARMOR2) : PLATE2);
            for (float z = -162.5f; z < 165; z += 25) {
                if (z < z0 || z > z1) continue;
                k.box(e * 20.5f, 11, z + 12.5f, .7f, 9, 1, PLATE); k.box(e * 20.2f, 19.2f, z + 12.5f, .9f, 1, 1.3f, ARMOR); // Buttresses, each with a slit of light
                k.box(e * 19.7f, 10.5f, z + 12.5f, .12f, 5.5f, .3f, EMBER);
                k.box(e * 20.8f, 7, z, .25f, 1.6f, 8.5f, DARK); k.box(e * 20.7f, 7, z, .2f, .25f, 6, new float[]{.9f, .14f, .05f, .6f});
                k.box(e * 20.75f, 13.5f, z, .25f, .25f, 9.5f, DARK);
                k.box(e * 39.3f, 9, z + 12.5f, .5f, 6.5f, .8f, DARK);
                for (int w = -2; w <= 2; w++) if (r.nextInt(3) > 0) k.box(e * 39.1f, 9.5f, z + w * 3.6f, .15f, .5f, 1.1f, WINDOW);
                if (r.nextInt(3) == 0) k.box(e * (26 + r.nextFloat() * 8), 21.6f, z, 2 + r.nextFloat() * 1.5f, 1, 3 + r.nextFloat() * 2, PLATE2);
            }
            for (float z : new float[]{-140, -50, 50, 130}) if (z > z0 && z < z1) { // What each gun stands on
                k.box(e * 30, 24.6f, z, 6.4f, .8f, 6.4f, ARMOR2); k.box(e * 30, 25.6f, z, 4.6f, .6f, 4.6f, DARK);
                for (int q = -1; q <= 1; q += 2) k.box(e * 30 + q * 6.6f, 24.3f, z, .4f, .4f, 6.4f, EMBER);
            }
            for (float z : new float[]{-95, 0.01f, 90, 151}) if (z > z0 && z < z1) k.bar(new float[]{e * 33, 20, z}, new float[]{e * 34, 34 + r.nextFloat() * 8, z + 3}, .35f, DARK); // Aerials
        }

        // ---- The trench is the ship's open back: a spine of armored segments with heat showing between them, pipes
        // either side, and ribs arching over the top. Nothing in it is a marking.
        for (float z = -192; z < 128; z += 11) {
            float zc = z + 4.5f;
            if (zc - 4.5f < z0 || zc + 6.5f > z1) continue;
            k.box(0, 2.9f, zc, 3.2f, .9f, 4.5f, ARMOR2); k.box(0, 4, zc, 1.3f, .45f, 3.5f, ARMOR);
            for (int e = -1; e <= 1; e += 2) { k.box(e * 3.7f, 2.6f, zc, .8f, .6f, 2.2f, PLATE); k.bar(new float[]{e * 4.4f, 2.5f, zc}, new float[]{e * 8.6f, 2.5f, zc}, .3f, PLATE2); }
            k.box(0, 2.75f, zc + 5.5f, 2.3f, .7f, 1, EMBER);
        }
        for (float z = -175; z < 165; z += 25) if (z > z0 + 1 && z < z1) {
            float end = Math.min(z + 25, z1);
            for (int e = -1; e <= 1; e += 2) {
                k.box(e * 13, 2.25f, z, 8, .25f, .7f, PLATE2);                                                   // A frame across the floor
                k.bar(new float[]{e * 9.3f, 2.9f, z}, new float[]{e * 9.3f, 2.9f, end}, .75f, PLATE2);             // Pipes
                k.bar(new float[]{e * 11.2f, 2.6f, z}, new float[]{e * 11.2f, 2.6f, end}, .45f, DARK);
                k.bar(new float[]{e * 18.8f, 3, z}, new float[]{e * 18.8f, 3, end}, .6f, ARMOR2);
                k.box(e * 10.2f, 3.2f, z + 12.5f, 1.9f, .5f, .5f, PLATE);                                         // A clamp over them
                k.bar(new float[]{e * 12.4f, 2.15f, z + .8f}, new float[]{e * 17.8f, 2.15f, end - .8f}, .22f, PLATE2); // Bracing
                if (r.nextInt(3) == 0) { float vz = z + 8 + r.nextFloat() * 8; k.box(e * 15, 2.08f, vz, 2.2f, .06f, 3, new float[]{.9f, .14f, .05f, .6f}); k.vents(e * 15, 2.3f, vz - 3, vz + 3, 2.4f, 5, 1, DARK); } // A grille with heat under it
            }
        }
        for (float z : new float[]{-160, -95, -25, 25, 92}) if (z > z0 && z < z1) { // Ribs over the top. World.CAP_BOXES has one box for each.
            float[] prev = null;
            for (int i = 0; i <= 8; i++) {
                double a = Math.PI * i / 8;
                float[] q = {(float) Math.cos(a) * 30, 23 + (float) Math.sin(a) * 8.5f, z};
                if (prev != null) k.bar(prev, q, 1.5f, i == 4 || i == 5 ? ARMOR : ARMOR2);
                prev = q;
            }
            k.box(0, 30.2f, z, 6, .35f, 1.7f, EMBER); k.blade(new float[][]{b(0, 32, z - 2, z + 2, .5f), b(0, 40, z + 1.5f, z + 3.5f, .15f)}, new float[][]{ARMOR}, EMBER, false);
        }

        if (bow) {
            // ---- The jaws: two blades reaching out ahead of the bow, hot along their edges.
            for (int e = -1; e <= 1; e += 2) {
                k.shell(e * 28, EDGE, new float[][]{h(-266, .3f, .4f, .4f, -5), h(-242, 4.5f, 3.5f, 4.5f, -5.5f), h(-214, 9, 6.5f, 7, -6), h(-198, 10, 8, 7, -6), h(-160, 10, 9, 7, -5)},
                    (x, y, z) -> k.facet == 0 ? ARMOR : k.facet == 1 ? (z < -214 ? ARMOR2 : PLATE) : k.facet == 2 ? (z < -200 ? EMBER : DARK) : k.facet == 3 ? PLATE2 : DARK);
                k.blade(new float[][]{b(e * 37, -4, -222, -190, 1.6f), b(e * 52, -2, -206, -186, .5f)}, new float[][]{ARMOR2}, EMBER, false); // A barb on the outside of each
                k.blade(new float[][]{b(e * 20.5f, 2, -200, -192, 1), b(e * 19.5f, 15, -196, -193, .25f)}, new float[][]{ARMOR}, EMBER, false); // A tusk either side of the trench's mouth
            }
            // The mouth between them.
            k.box(0, -9, -200.3f, 15, 2.6f, .4f, HOT);
            for (int i = -4; i <= 4; i++) k.box(i * 3.4f, -9, -200.8f, .55f, 3.2f, .5f, DARK);
            k.box(0, -5.4f, -200.6f, 17, .8f, .8f, ARMOR); k.box(0, -12.6f, -200.6f, 17, .8f, .8f, ARMOR);
        } else {
            // ---- The tower, in three tiers, with the bridge in the top one.
            k.frontCap = PLATE2;
            k.shell(0, TIER, new float[][]{h(168, 28, 14, 14, 16), h(196, 28, 14, 14, 16)}, (x, y, z) -> k.facet == 0 ? PLATE : k.facet == 1 ? ARMOR : PLATE2);
            k.shell(0, TIER, new float[][]{h(171, 14, 8, 8, 38), h(177, 20, 8, 8, 38), h(196, 20, 8, 8, 38)}, (x, y, z) -> k.facet == 0 ? PLATE : k.facet == 1 ? ARMOR2 : PLATE);
            k.shell(0, TIER, new float[][]{h(176, 9, 6, 6, 52), h(181, 13, 6, 6, 52), h(195, 13, 6, 6, 52)}, (x, y, z) -> k.facet == 0 ? ARMOR : k.facet == 1 ? ARMOR2 : PLATE2);
            k.box(0, 53, 177.6f, 7.5f, 1, 1.6f, HOT); k.box(0, 55, 177.4f, 9, .7f, 2, ARMOR);       // The bridge windows, under a brow
            for (int e = -1; e <= 1; e += 2) {
                for (int row = 0; row < 3; row++) for (int w = 0; w < 5; w++) if (r.nextInt(4) > 0) k.box(e * 28.1f, 8 + row * 6, 172 + w * 5, .15f, .6f, 1.2f, WINDOW);
                for (int w = 0; w < 4; w++) k.box(e * 20.1f, 36, 180 + w * 4, .15f, .6f, 1.1f, WINDOW);
                for (int w = 0; w < 4; w++) if (r.nextInt(3) > 0) k.box(e * (6 + w * 5.5f), 9 + r.nextInt(3) * 6, 167.8f, 1.2f, .6f, .2f, WINDOW);
                k.box(e * 24, 30.8f, 182, 3, .8f, 9, PLATE2); k.box(e * 15, 46.6f, 186, 2.5f, .6f, 6, PLATE2);
                // Horns sweep up and out from the second tier.
                k.blade(new float[][]{b(e * 20, 38, 174, 195, 1.6f), b(e * 34, 52, 186, 200, 1), b(e * 45, 76, 198, 204, .3f)}, new float[][]{PLATE, ARMOR}, EMBER, false);
                k.blade(new float[][]{b(e * 8, 57, 183, 194, .9f), b(e * 12, 82, 196, 201, .25f)}, new float[][]{ARMOR2}, EMBER, false);
            }
            k.blade(new float[][]{b(0, 57, 181, 195, 1.1f), b(0, 80, 192, 201, .7f), b(0, 100, 200, 204, .25f)}, new float[][]{ARMOR, ARMOR2}, EMBER, false); // The crown
            // The ring the reactor sits in, braced to the walls.
            k.hoop(0, 17, 159, 169, 17.5f, 18.5f, 14, 18, ARMOR, new float[]{.8f, .16f, .06f, .5f}, PLATE2);
            k.tube(0, 17, 167.5f, 168.3f, 14, 14, 18, DARK);
            for (int e = -1; e <= 1; e += 2) { k.bar(new float[]{e * 15, 26, 163}, new float[]{e * 21, 23, 163}, 1.1f, PLATE2); k.bar(new float[]{e * 16, 8, 163}, new float[]{e * 21, 6, 163}, 1.1f, PLATE2); }
            for (int e = -1; e <= 1; e += 2) { k.bar(new float[]{e * 9.3f, 2.9f, 128}, new float[]{e * 7, 9, 152}, .75f, PLATE2); k.bar(new float[]{e * 18.8f, 3, 128}, new float[]{e * 15, 6, 160}, .6f, ARMOR2); } // The pipes run up into it
            k.box(0, 3.4f, 134, 4.2f, 1.4f, 6, ARMOR2); k.box(0, 5.2f, 136, 2, .5f, 4, ARMOR);
            // ---- The stern: three cowls, and a blade of a wing either side.
            for (int i = -1; i <= 1; i++) {
                k.hoop(i * 26, -14, 196.5f, 205, 15.4f, 14.2f, 12.5f, 18, ARMOR, DARK, PLATE2);
                k.tube(i * 26, -14, 200.1f, 200.6f, 12.5f, 12.5f, 18, DARK);
                for (int q = 0; q < 6; q++) { double a = q * 1.0472 + .52; k.box(i * 26 + (float) Math.cos(a) * 6, -14 + (float) Math.sin(a) * 6, 200.8f, .9f, .9f, .3f, CUT); } // What glows in the socket when the engine is gone
            }
            for (int e = -1; e <= 1; e += 2) {
                k.blade(new float[][]{b(e * 39, -6, 58, 197, 4), b(e * 62, -6, 113, 198, 2.6f), b(e * 86, -6, 170, 199, 1)}, new float[][]{PLATE, ARMOR}, EMBER, false);
                k.blade(new float[][]{b(e * 80, -5, 168, 199, 1), b(e * 90, 16, 188, 203, .3f)}, new float[][]{ARMOR2}, EMBER, false);
                k.blade(new float[][]{b(e * 80, -7, 170, 199, 1), b(e * 86, -22, 188, 202, .3f)}, new float[][]{ARMOR2}, EMBER, false);
                for (int w = 0; w < 3; w++) k.box(e * (46 + w * 6), -1.8f, 150 + w * 14, 2, .5f, 5, ARMOR2);
            }
            k.blade(new float[][]{b(0, -30, 126, 199, 3), b(0, -48, 150, 201, 2), b(0, -67, 180, 205, .5f)}, new float[][]{PLATE2, ARMOR}, EMBER, false); // A fin under the stern
        }
        // The broken end, which only shows once the halves part.
        float cut = bow ? -.5f : .5f;
        for (int i = 0; i < 30; i++) k.box((r.nextFloat() - .5f) * 74, -12 + (r.nextFloat() - .5f) * 26, cut * (1 + r.nextFloat() * 8), 1.5f + r.nextFloat() * 5, 1 + r.nextFloat() * 3, .5f + r.nextFloat() * 5, i % 3 == 0 ? CUT : DARK);
        return k.build();
    }

    /** An engine bell, one unit in radius. When it is shot off, the cowl around it is left with a dark socket. */
    static Gfx.Mesh engine() {
        Kit k = new Kit();
        float[] metal = c(.13f, .12f, .14f);
        k.nozzle(0, 0, .95f, .95f, metal, lit(1.5f, .5f, .18f));
        k.bands(0, 0, .05f, .62f, .99f, 3, c(.3f, .12f, .12f));
        for (int i = 0; i < 8; i++) { double a = i * .7854; float co = (float) Math.cos(a), si = (float) Math.sin(a); k.bar(new float[]{co * .78f, si * .78f, -.9f}, new float[]{co * 1.0f, si * 1.0f, .1f}, .05f, metal); }
        return k.build();
    }

    /** The reactor: a hot core in a cage. */
    static Gfx.Mesh reactor() {
        Kit k = new Kit();
        float[] rib = c(.36f, .13f, .15f), frame = c(.16f, .15f, .19f);
        k.tube(0, 0, -.62f, .62f, .62f, .62f, 16, lit(1.4f, .62f, .18f));
        for (int i = 0; i < 6; i++) {
            float a = i * 1.0472f, x = (float) Math.cos(a) * .8f, y = (float) Math.sin(a) * .8f;
            k.bar(new float[]{x, y, -.8f}, new float[]{x, y, .8f}, .09f, rib);
        }
        for (int e = -1; e <= 1; e += 2) k.hoop(0, 0, e * .8f - .1f, e * .8f + .1f, .96f, .96f, .74f, 12, frame, frame, frame);
        k.hoop(0, 0, -.06f, .06f, .9f, .9f, .78f, 12, rib, rib, rib);
        for (int i = 0; i < 6; i++) { float a = i * 1.0472f + .52f; k.box((float) Math.cos(a) * .33f, (float) Math.sin(a) * .33f, -.64f, .07f, .07f, .05f, lit(1.6f, 1.2f, .7f)); }
        return k.build();
    }
}
