package io.github.lionblaze55.cobaltwing.render;

import io.github.lionblaze55.cobaltwing.core.Dreadnought;
import io.github.lionblaze55.cobaltwing.core.Hulls;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.render.models.Capital;
import io.github.lionblaze55.cobaltwing.render.models.Fortress;
import io.github.lionblaze55.cobaltwing.render.models.Freighter;
import io.github.lionblaze55.cobaltwing.render.models.Frigate;
import io.github.lionblaze55.cobaltwing.render.models.Generator;
import io.github.lionblaze55.cobaltwing.render.models.Yard;

/**
 * Compares each big model with the solids you collide with: what looks solid must be, and what looks empty must not.
 */
public class HullTest {
    static boolean ok = true;

    static float[] mesh(Runnable r) {
        Gfx.keep = true;
        r.run();
        Gfx.keep = false;
        return Gfx.kept;
    }

    static void compare(String name, float[][] solids, float unit, float most, Runnable... parts) {
        double all = 0, out = 0;
        float far = 0;
        V3 worst = new V3();
        java.util.HashSet<Long> near = new java.util.HashSet<>();
        final float cell = 6;
        for (Runnable part : parts) {
            float[] d = mesh(part);
            for (int t = 0; t < d.length; t += 30) {
                V3 a = new V3(d[t], d[t + 1], d[t + 2]),
                        b = new V3(d[t + 10], d[t + 11], d[t + 12]),
                        c = new V3(d[t + 20], d[t + 21], d[t + 22]);
                int n = 1 + (int) (Math.max(a.dist(b), Math.max(b.dist(c), c.dist(a))) * unit / 5);
                double area = b.minus(a).cross(c.minus(a)).len() / (n * n);
                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < n - i; j++) {
                        V3 p = a.plus(b.minus(a).times((i + .33f) / n))
                                .plus(c.minus(a).times((j + .33f) / n));
                        all += area;
                        for (int x = -1; x <= 1; x++) {
                            for (int y = -1; y <= 1; y++) {
                                for (int z = -1; z <= 1; z++) {
                                    near.add(key(p.x * unit / cell + x, p.y * unit / cell + y, p.z * unit / cell + z));
                                }
                            }
                        }
                        // A ship's own size
                        if (Hulls.touch(solids, p.x, p.y, p.z, 6 / unit) != null) {
                            continue;
                        }
                        out += area;
                        float lo = 6, hi = 200;
                        while (hi - lo > .5f) {
                            float m = (lo + hi) / 2;
                            if (Hulls.touch(solids, p.x, p.y, p.z, m / unit) != null) {
                                hi = m;
                            } else {
                                lo = m;
                            }
                        }
                        if (hi > far) {
                            far = hi;
                            worst = p;
                        }
                    }
                }
            }
        }
        // The other way around: points just inside a solid, on its surface, with nothing drawn anywhere near.
        java.util.Random r = new java.util.Random(4);
        int surface = 0, air = 0;
        float reach = 0;
        for (float[] b : solids) {
            for (float f : b) {
                reach = Math.max(reach, Math.abs(f));
            }
        }
        reach *= 1.3f;
        for (int i = 0; i < 400000; i++) {
            V3 p = new V3(
                    (r.nextFloat() * 2 - 1) * reach, (r.nextFloat() * 2 - 1) * reach, (r.nextFloat() * 2 - 1) * reach);
            float[] t = Hulls.touch(solids, p.x, p.y, p.z, 0);
            if (t == null || t[3] * unit > 3) {
                continue;
            }
            surface++;
            if (!near.contains(key(p.x * unit / cell, p.y * unit / cell, p.z * unit / cell))) {
                air++;
            }
        }
        double pct = 100 * out / all, wall = 100.0 * air / Math.max(1, surface);
        boolean good = pct <= most && wall < 14;
        ok &= good;
        System.out.printf(
                "%s %s: %.1f%% of what you see can be flown through (furthest %.0f m, at %.0f %.0f %.0f); %.0f%% of"
                        + " the walls are in empty space%n",
                good ? "ok  " : "FAIL", name, pct, far, worst.x, worst.y, worst.z, wall);
    }

    static long key(float x, float y, float z) {
        return ((long) Math.floor(x) + 4096) << 40
                | ((long) Math.floor(y) + 4096) << 20
                | ((long) Math.floor(z) + 4096);
    }

    public static void main(String[] a) {
        android.opengl.GLES30.out = new java.io.PrintWriter(new java.io.StringWriter());
        android.opengl.GLES30.resourcesOnly = true;
        compare("Citadel", Hulls.CITADEL, 2.5f, 1.5f, () -> Fortress.build(68, true));
        compare("Ring fort", Hulls.FORT, 2.5f, 1.5f, () -> Fortress.build(22, false));
        compare("Freighter", Hulls.FREIGHTER, 2.5f, 1.5f, Freighter::build);
        compare("Frigate", Hulls.FRIGATE, 2.5f, 1.5f, Frigate::build);
        compare("Generator", Hulls.GENERATOR, 2.5f, 1.5f, Generator::build);
        String[] yard = {"Crane", "Half-built ship", "Habitat"};
        for (int i = 0; i < 3; i++) {
            final int w = i;
            compare(yard[i], Hulls.YARD[i], 29 * Hulls.YARD_SCALE, 1.5f, () -> Yard.build(w));
        }
        // Its aerials and dishes are not solid.
        compare("Dreadnought", Dreadnought.BOXES, Dreadnought.SCALE, 2, () -> Capital.half(0), () -> Capital.half(1));
        System.out.println(ok ? "ALL PASS" : "SOME FAILED");
        System.exit(ok ? 0 : 1);
    }
}
