package io.github.lionblaze55.cobaltwing.render.models;

import static android.opengl.GLES30.GL_POINTS;
import static android.opengl.GLES30.GL_TRIANGLES;

import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.render.Gfx;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Random;

/** Every model in the game is generated here. There are no asset files. */
public final class Meshes {
    private Meshes() {}

    // ---- Rocks ----

    /** A ball pushed in and out by noise. */
    public static Gfx.Mesh rock(long seed, float cr, float cg, float cb) {
        Ico.make(2);
        Random r = new Random(seed);
        Noise n = new Noise(seed);
        float[][] v = new float[Ico.verts.length][];
        float stretchX = .8f + r.nextFloat() * .5f, stretchY = .7f + r.nextFloat() * .4f;
        for (int i = 0; i < v.length; i++) {
            float[] p = Ico.verts[i];
            float d = .78f + .35f * n.fbm(p[0] * 1.6f, p[1] * 1.6f, p[2] * 1.6f, 3);
            v[i] = new float[] {p[0] * d * stretchX, p[1] * d * stretchY, p[2] * d};
        }
        B m = new B();
        for (int[] t : Ico.tris) {
            float shade = .75f + r.nextFloat() * .4f;
            m.col(cr * shade, cg * shade, cb * shade);
            m.tri(v[t[0]], v[t[2]], v[t[1]]);
        }
        return m.build();
    }

    /** A ball made of triangles of about the same size. */
    static final class Ico {
        static float[][] verts;
        static int[][] tris;

        static void make(int sub) {
            float t = (1 + (float) Math.sqrt(5)) / 2;
            float[][] v = {
                {-1, t, 0},
                {1, t, 0},
                {-1, -t, 0},
                {1, -t, 0},
                {0, -1, t},
                {0, 1, t},
                {0, -1, -t},
                {0, 1, -t},
                {t, 0, -1},
                {t, 0, 1},
                {-t, 0, -1},
                {-t, 0, 1}
            };
            int[][] f = {
                {0, 11, 5},
                {0, 5, 1},
                {0, 1, 7},
                {0, 7, 10},
                {0, 10, 11},
                {1, 5, 9},
                {5, 11, 4},
                {11, 10, 2},
                {10, 7, 6},
                {7, 1, 8},
                {3, 9, 4},
                {3, 4, 2},
                {3, 2, 6},
                {3, 6, 8},
                {3, 8, 9},
                {4, 9, 5},
                {2, 4, 11},
                {6, 2, 10},
                {8, 6, 7},
                {9, 8, 1}
            };
            ArrayList<float[]> vv = new ArrayList<>();
            for (float[] p : v) {
                float l = (float) Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
                vv.add(new float[] {p[0] / l, p[1] / l, p[2] / l});
            }
            for (int s = 0; s < sub; s++) {
                HashMap<Long, Integer> mid = new HashMap<>();
                int[][] nf = new int[f.length * 4][];
                int k = 0;
                for (int[] tr : f) {
                    int a = midpoint(tr[0], tr[1], vv, mid),
                            b = midpoint(tr[1], tr[2], vv, mid),
                            c = midpoint(tr[2], tr[0], vv, mid);
                    nf[k++] = new int[] {tr[0], a, c};
                    nf[k++] = new int[] {tr[1], b, a};
                    nf[k++] = new int[] {tr[2], c, b};
                    nf[k++] = new int[] {a, b, c};
                }
                f = nf;
            }
            verts = vv.toArray(new float[0][]);
            tris = f;
        }

        private static int midpoint(int a, int b, ArrayList<float[]> v, HashMap<Long, Integer> m) {
            long key = a < b ? ((long) a << 32) | b : ((long) b << 32) | a;
            Integer got = m.get(key);
            if (got != null) {
                return got;
            }
            float[] p = v.get(a), q = v.get(b);
            float x = p[0] + q[0], y = p[1] + q[1], z = p[2] + q[2], l = (float) Math.sqrt(x * x + y * y + z * z);
            v.add(new float[] {x / l, y / l, z / l});
            m.put(key, v.size() - 1);
            return v.size() - 1;
        }
    }

    // ---- The sky ----

    /** Nebula backdrop baked into vertex colors at load time. It costs almost nothing per frame. */
    public static Gfx.Mesh sky(Env e, long seed) {
        Noise n = new Noise(seed);
        int w = 72, h = 40;
        float[][] col = new float[(w + 1) * (h + 1)][];
        float[][] pos = new float[(w + 1) * (h + 1)][];
        boolean bright = e.ground;
        for (int j = 0; j <= h; j++) {
            for (int i = 0; i <= w; i++) {
                double th = i * 2 * Math.PI / w, ph = j * Math.PI / h;
                float x = (float) (Math.sin(ph) * Math.cos(th)),
                        y = (float) Math.cos(ph),
                        z = (float) (Math.sin(ph) * Math.sin(th));
                pos[j * (w + 1) + i] = new float[] {x, y, z};
                float[] c;
                if (bright) {
                    float t = (float) Math.pow(Math.max(0, y), .55f);
                    float haze = n.fbm(x * 3, y * 6, z * 3, 3) * .18f;
                    c = new float[] {
                        mix(e.skyB[0], e.skyA[0], t) + haze,
                        mix(e.skyB[1], e.skyA[1], t) + haze * .7f,
                        mix(e.skyB[2], e.skyA[2], t) + haze * .4f
                    };
                } else {
                    float a = n.fbm(x * 1.6f + 3, y * 1.6f, z * 1.6f, 5);
                    float b = n.fbm(x * 2.4f, y * 2.4f + 5, z * 2.4f, 4);
                    float d = smooth(.42f, .72f, a), f = smooth(.45f, .78f, b);
                    float dark = .10f + .9f * smooth(.34f, .62f, n.fbm(x * 3 + 9, y * 3, z * 3, 3));
                    c = new float[] {
                        (e.skyA[0] * d + e.skyB[0] * f) * dark + .004f,
                        (e.skyA[1] * d + e.skyB[1] * f) * dark + .006f,
                        (e.skyA[2] * d + e.skyB[2] * f) * dark + .012f
                    };
                }
                col[j * (w + 1) + i] = c;
            }
        }
        B m = new B();
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int a = j * (w + 1) + i, b = a + 1, c2 = a + w + 1, d = c2 + 1;
                emit(m, pos[a], col[a]);
                emit(m, pos[b], col[b]);
                emit(m, pos[c2], col[c2]);
                emit(m, pos[b], col[b]);
                emit(m, pos[d], col[d]);
                emit(m, pos[c2], col[c2]);
            }
        }
        return m.build();
    }

    /** Points all around, few of them bright. */
    public static Gfx.Mesh stars(long seed, int count) {
        Random r = new Random(seed);
        B m = new B();
        for (int i = 0; i < count; i++) {
            V3 d = new V3(r.nextFloat() * 2 - 1, r.nextFloat() * 2 - 1, r.nextFloat() * 2 - 1).norm();
            float b = r.nextFloat();
            b = .25f + b * b * b * 1.0f;
            float tint = r.nextFloat();
            float sz = b > .75f ? 2.6f : b > .45f ? 1.8f : 1.2f;
            vtx(
                    m,
                    d.x * 49,
                    d.y * 49,
                    d.z * 49,
                    sz,
                    0,
                    0,
                    b * (tint < .3f ? 1 : tint < .6f ? .8f : 1),
                    b * .9f,
                    b * (tint < .3f ? .75f : 1),
                    1);
        }
        return new Gfx.Mesh(m.d, m.n, GL_POINTS);
    }

    private static void emit(B m, float[] p, float[] c) {
        m.v(p[0] * 50, p[1] * 50, p[2] * 50, 0, 0, 0, c[0], c[1], c[2], 1);
    }

    private static void vtx(
            B m, float x, float y, float z, float nx, float ny, float nz, float r, float g, float b, float a) {
        m.v(x, y, z, nx, ny, nz, r, g, b, a);
    }

    private static float smooth(float a, float b, float x) {
        float t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    // ---- The ground on Titan ----

    /** Titan's ridges. The heights are the ones World.height gives. */
    public static Gfx.Mesh terrain(World w) {
        int cells = 110;
        float span = w.env.arena * 1.6f, step = span * 2 / cells;
        Random r = new Random(4);
        B m = new B();
        for (int j = 0; j < cells; j++) {
            for (int i = 0; i < cells; i++) {
                float x0 = -span + i * step, z0 = -span + j * step, x1 = x0 + step, z1 = z0 + step;
                float[] a = tp(w, x0, z0), b = tp(w, x1, z0), c = tp(w, x1, z1), d = tp(w, x0, z1);
                float s = .9f + r.nextFloat() * .16f;
                float hgt = (a[1] + 140) / 120f;
                float t = Math.max(0, Math.min(1, hgt * .5f + .5f));
                m.col(mix(.42f, .78f, t) * s, mix(.24f, .52f, t) * s, mix(.13f, .28f, t) * s);
                m.tri(a, d, c);
                s = .9f + r.nextFloat() * .16f;
                m.col(mix(.42f, .78f, t) * s, mix(.24f, .52f, t) * s, mix(.13f, .28f, t) * s);
                m.tri(a, c, b);
            }
        }
        return m.build();
    }

    private static float[] tp(World w, float x, float z) {
        return new float[] {x, w.height(x, z), z};
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    // ---- Tools ----

    /** Unit-radius ball with faceted panels, used for the Citadel hull. */
    static final class Noise {
        final float[] t = new float[512];

        Noise(long seed) {
            Random r = new Random(seed);
            for (int i = 0; i < t.length; i++) {
                t[i] = r.nextFloat();
            }
        }

        float val(float x, float y, float z) {
            int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
            float fx = x - ix, fy = y - iy, fz = z - iz;
            fx = fx * fx * (3 - 2 * fx);
            fy = fy * fy * (3 - 2 * fy);
            fz = fz * fz * (3 - 2 * fz);
            float a = lerp(
                    lerp(h(ix, iy, iz), h(ix + 1, iy, iz), fx), lerp(h(ix, iy + 1, iz), h(ix + 1, iy + 1, iz), fx), fy);
            float b = lerp(
                    lerp(h(ix, iy, iz + 1), h(ix + 1, iy, iz + 1), fx),
                    lerp(h(ix, iy + 1, iz + 1), h(ix + 1, iy + 1, iz + 1), fx),
                    fy);
            return lerp(a, b, fz);
        }

        float h(int x, int y, int z) {
            return t[(x * 73 + y * 179 + z * 283 + 40960) & 511];
        }

        float fbm(float x, float y, float z, int oct) {
            float s = 0, a = .5f;
            for (int i = 0; i < oct; i++) {
                s += val(x, y, z) * a;
                x = x * 2.03f + 7;
                y = y * 2.03f + 3;
                z = z * 2.03f + 11;
                a *= .5f;
            }
            return s;
        }

        static float lerp(float a, float b, float t) {
            return a + (b - a) * t;
        }
    }

    /** Collects flat-shaded triangles. */
    static final class B {
        float[] d = new float[4096];
        int n;
        float r, g, b;

        void col(float r, float g, float b) {
            this.r = r;
            this.g = g;
            this.b = b;
        }

        void v(float x, float y, float z, float nx, float ny, float nz, float cr, float cg, float cb, float ca) {
            if (n + 10 > d.length) {
                d = Arrays.copyOf(d, d.length * 2);
            }
            d[n++] = x;
            d[n++] = y;
            d[n++] = z;
            d[n++] = nx;
            d[n++] = ny;
            d[n++] = nz;
            d[n++] = cr;
            d[n++] = cg;
            d[n++] = cb;
            d[n++] = ca;
        }

        void tri(float[] a, float[] p, float[] q) {
            float ux = p[0] - a[0],
                    uy = p[1] - a[1],
                    uz = p[2] - a[2],
                    vx = q[0] - a[0],
                    vy = q[1] - a[1],
                    vz = q[2] - a[2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (l < 1e-6f) {
                return;
            }
            nx /= l;
            ny /= l;
            nz /= l;
            v(a[0], a[1], a[2], nx, ny, nz, r, g, b, 0);
            v(p[0], p[1], p[2], nx, ny, nz, r, g, b, 0);
            v(q[0], q[1], q[2], nx, ny, nz, r, g, b, 0);
        }

        Gfx.Mesh build() {
            return new Gfx.Mesh(d, n, GL_TRIANGLES);
        }
    }
}
