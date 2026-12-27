package io.github.lionblaze55.cobaltwing.render;

import static android.opengl.GLES30.GL_POINTS;
import static android.opengl.GLES30.GL_TRIANGLES;

import java.util.Random;

import io.github.lionblaze55.cobaltwing.core.Data;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;

/** Every model in the game is generated here. There are no asset files. */
public final class Meshes {
    private Meshes() {}

    /** Collects flat-shaded triangles. */
    static final class B {
        float[] d = new float[4096]; int n;
        float r = .7f, g = .7f, b = .75f, e = 0;
        B col(float r, float g, float b) { this.r = r; this.g = g; this.b = b; e = 0; return this; }
        B glow(float r, float g, float b) { this.r = r; this.g = g; this.b = b; e = 1; return this; }
        void v(float x, float y, float z, float nx, float ny, float nz, float cr, float cg, float cb, float ca) {
            if (n + 10 > d.length) d = java.util.Arrays.copyOf(d, d.length * 2);
            d[n++] = x; d[n++] = y; d[n++] = z; d[n++] = nx; d[n++] = ny; d[n++] = nz; d[n++] = cr; d[n++] = cg; d[n++] = cb; d[n++] = ca;
        }
        void tri(float[] a, float[] p, float[] q) {
            float ux = p[0] - a[0], uy = p[1] - a[1], uz = p[2] - a[2], vx = q[0] - a[0], vy = q[1] - a[1], vz = q[2] - a[2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (l < 1e-6f) return;
            nx /= l; ny /= l; nz /= l;
            v(a[0], a[1], a[2], nx, ny, nz, r, g, b, e); v(p[0], p[1], p[2], nx, ny, nz, r, g, b, e); v(q[0], q[1], q[2], nx, ny, nz, r, g, b, e);
        }
        void quad(float[] a, float[] p, float[] q, float[] s) { tri(a, p, q); tri(a, q, s); }
        Gfx.Mesh build() { return new Gfx.Mesh(d, n, GL_TRIANGLES); }

        /** Loft through cross-sections along Z: {z, halfWidth, halfHeight, yCenter}. Sides=6 reads as machined. */
        void loft(float[][] st, int sides, float xOff) {
            float[][][] rings = new float[st.length][sides][];
            for (int i = 0; i < st.length; i++) for (int k = 0; k < sides; k++) {
                double t = (k + .5) * 2 * Math.PI / sides;
                rings[i][k] = new float[]{xOff + (float) Math.cos(t) * st[i][1], st[i][3] + (float) Math.sin(t) * st[i][2], st[i][0]};
            }
            for (int i = 0; i + 1 < st.length; i++) for (int k = 0; k < sides; k++) {
                int m = (k + 1) % sides;
                quad(rings[i][k], rings[i + 1][k], rings[i + 1][m], rings[i][m]);
            }
            float[] front = {xOff, st[0][3], st[0][0]}, back = {xOff, st[st.length - 1][3], st[st.length - 1][0]};
            for (int k = 0; k < sides; k++) {
                int m = (k + 1) % sides;
                tri(front, rings[0][k], rings[0][m]);
                tri(back, rings[st.length - 1][m], rings[st.length - 1][k]);
            }
        }

        /** Tapered wing plate, mirrored across X. z1/z2 root chord, z3/z4 tip chord. */
        void wing(float rootX, float y, float z1, float z2, float tipX, float tipY, float z3, float z4, float th) {
            for (int s = -1; s <= 1; s += 2) {
                float[] a = {s * rootX, y + th, z1}, b2 = {s * rootX, y + th, z2}, c = {s * tipX, tipY + th * .4f, z4}, d2 = {s * tipX, tipY + th * .4f, z3};
                float[] e2 = {s * rootX, y - th, z1}, f = {s * rootX, y - th, z2}, g2 = {s * tipX, tipY - th * .4f, z4}, h = {s * tipX, tipY - th * .4f, z3};
                if (s > 0) { quad(a, d2, c, b2); quad(e2, f, g2, h); quad(a, e2, h, d2); quad(b2, c, g2, f); quad(d2, h, g2, c); }
                else { quad(a, b2, c, d2); quad(e2, h, g2, f); quad(a, d2, h, e2); quad(b2, f, g2, c); quad(d2, c, g2, h); }
            }
        }

        void box(float cx, float cy, float cz, float hx, float hy, float hz) {
            float[][] p = new float[8][];
            for (int i = 0; i < 8; i++) p[i] = new float[]{cx + ((i & 1) == 0 ? -hx : hx), cy + ((i & 2) == 0 ? -hy : hy), cz + ((i & 4) == 0 ? -hz : hz)};
            quad(p[4], p[5], p[7], p[6]); quad(p[1], p[0], p[2], p[3]); quad(p[0], p[4], p[6], p[2]);
            quad(p[5], p[1], p[3], p[7]); quad(p[2], p[6], p[7], p[3]); quad(p[0], p[1], p[5], p[4]);
        }

        /** Square bar between two points. */
        void strut(float[] p, float[] q, float w) {
            V3 d = new V3(q[0] - p[0], q[1] - p[1], q[2] - p[2]).norm();
            V3 ref = Math.abs(d.y) > .9f ? new V3(1, 0, 0) : new V3(0, 1, 0);
            V3 a = d.cross(ref).norm().times(w), c = d.cross(a).norm().times(w);
            float[][] r0 = new float[4][], r1 = new float[4][];
            float[][] sign = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
            for (int i = 0; i < 4; i++) {
                float ox = a.x * sign[i][0] + c.x * sign[i][1], oy = a.y * sign[i][0] + c.y * sign[i][1], oz = a.z * sign[i][0] + c.z * sign[i][1];
                r0[i] = new float[]{p[0] + ox, p[1] + oy, p[2] + oz};
                r1[i] = new float[]{q[0] + ox, q[1] + oy, q[2] + oz};
            }
            for (int i = 0; i < 4; i++) { int k = (i + 1) % 4; quad(r0[i], r1[i], r1[k], r0[k]); }
        }

        void engine(float x, float y, float z, float rad) {
            float keepR = r, keepG = g, keepB = b;
            col(.22f, .23f, .27f);
            loft(new float[][]{{z - rad * 2.2f, rad * .8f, rad * .8f, y}, {z, rad, rad, y}}, 8, x);
            glow(.55f, .85f, 1.3f);
            loft(new float[][]{{z + .01f, rad * .78f, rad * .78f, y}, {z + .05f, rad * .1f, rad * .1f, y}}, 8, x);
            col(keepR, keepG, keepB);
        }
    }

    // ---- World objects --------------------------------------------------------------------
    static final class Ico {
        static float[][] verts; static int[][] tris;
        static void make(int sub) {
            float t = (1 + (float) Math.sqrt(5)) / 2;
            float[][] v = {{-1, t, 0}, {1, t, 0}, {-1, -t, 0}, {1, -t, 0}, {0, -1, t}, {0, 1, t}, {0, -1, -t}, {0, 1, -t}, {t, 0, -1}, {t, 0, 1}, {-t, 0, -1}, {-t, 0, 1}};
            int[][] f = {{0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8}, {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9}, {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}};
            java.util.ArrayList<float[]> vv = new java.util.ArrayList<>();
            for (float[] p : v) { float l = (float) Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]); vv.add(new float[]{p[0] / l, p[1] / l, p[2] / l}); }
            for (int s = 0; s < sub; s++) {
                java.util.HashMap<Long, Integer> mid = new java.util.HashMap<>();
                int[][] nf = new int[f.length * 4][];
                int k = 0;
                for (int[] tr : f) {
                    int a = midpoint(tr[0], tr[1], vv, mid), b = midpoint(tr[1], tr[2], vv, mid), c = midpoint(tr[2], tr[0], vv, mid);
                    nf[k++] = new int[]{tr[0], a, c}; nf[k++] = new int[]{tr[1], b, a}; nf[k++] = new int[]{tr[2], c, b}; nf[k++] = new int[]{a, b, c};
                }
                f = nf;
            }
            verts = vv.toArray(new float[0][]); tris = f;
        }
        private static int midpoint(int a, int b, java.util.ArrayList<float[]> v, java.util.HashMap<Long, Integer> m) {
            long key = a < b ? ((long) a << 32) | b : ((long) b << 32) | a;
            Integer got = m.get(key);
            if (got != null) return got;
            float[] p = v.get(a), q = v.get(b);
            float x = p[0] + q[0], y = p[1] + q[1], z = p[2] + q[2], l = (float) Math.sqrt(x * x + y * y + z * z);
            v.add(new float[]{x / l, y / l, z / l});
            m.put(key, v.size() - 1);
            return v.size() - 1;
        }
    }

    public static Gfx.Mesh rock(long seed, float cr, float cg, float cb) {
        Ico.make(2);
        Random r = new Random(seed);
        Noise n = new Noise(seed);
        float[][] v = new float[Ico.verts.length][];
        float stretchX = .8f + r.nextFloat() * .5f, stretchY = .7f + r.nextFloat() * .4f;
        for (int i = 0; i < v.length; i++) {
            float[] p = Ico.verts[i];
            float d = .78f + .35f * n.fbm(p[0] * 1.6f, p[1] * 1.6f, p[2] * 1.6f, 3);
            v[i] = new float[]{p[0] * d * stretchX, p[1] * d * stretchY, p[2] * d};
        }
        B m = new B();
        for (int[] t : Ico.tris) {
            float shade = .75f + r.nextFloat() * .4f;
            m.col(cr * shade, cg * shade, cb * shade);
            m.tri(v[t[0]], v[t[2]], v[t[1]]);
        }
        return m.build();
    }

    /** Unit-radius ball with faceted panels, used for the Citadel hull. */
    public static Gfx.Mesh hull() {
        Ico.make(2);
        Random r = new Random(9);
        B m = new B();
        for (int[] t : Ico.tris) {
            float k = r.nextFloat();
            if (k < .06f) m.glow(1.1f, .22f, .1f);
            else { float s = .20f + r.nextFloat() * .22f; m.col(s * 1.2f, s * .9f, s); }
            float[] a = Ico.verts[t[0]], b = Ico.verts[t[2]], c = Ico.verts[t[1]];
            m.tri(a, b, c);
        }
        return m.build();
    }

    public static Gfx.Mesh girder(int variant) {
        B m = new B();
        m.col(.5f, .48f, .42f);
        float len = variant == 0 ? 1f : variant == 1 ? .8f : .62f, w = .10f;
        for (int sx = -1; sx <= 1; sx += 2) for (int sy = -1; sy <= 1; sy += 2) m.box(sx * w, sy * w, 0, .022f, .022f, len);
        m.col(.66f, .42f, .16f);
        for (float z = -len; z <= len + .001f; z += .25f) { m.box(0, w, z, w, .016f, .016f); m.box(0, -w, z, w, .016f, .016f); m.box(w, 0, z, .016f, w, .016f); m.box(-w, 0, z, .016f, w, .016f); }
        if (variant == 2) { m.col(.34f, .36f, .42f); m.box(0, 0, 0, .34f, .26f, .34f); }
        return m.build();
    }

    public static Gfx.Mesh body(int kind) {
        B m = new B();
        switch (kind) {
            case World.B_GENERATOR:
                m.col(.32f, .22f, .28f);
                m.loft(new float[][]{{-1, .25f, .25f, 0}, {-.5f, .85f, .85f, 0}, {.5f, .85f, .85f, 0}, {1, .25f, .25f, 0}}, 8, 0);
                m.glow(1.2f, .35f, .9f);
                m.loft(new float[][]{{-.14f, .92f, .92f, 0}, {.14f, .92f, .92f, 0}}, 8, 0);
                break;
            case World.B_TURRET:
                m.col(.30f, .18f, .2f);
                m.loft(new float[][]{{-.8f, .9f, .9f, -.2f}, {.8f, .9f, .9f, -.2f}}, 6, 0);
                m.col(.15f, .1f, .12f);
                m.box(0, .75f, -.4f, .18f, .18f, 1.2f);
                m.glow(1.2f, .2f, .1f); m.box(0, .75f, -1.62f, .12f, .12f, .03f);
                break;
            case World.B_CORE:
                m.glow(1.3f, .5f, .15f);
                Ico.make(1);
                for (int[] t : Ico.tris) m.tri(Ico.verts[t[0]], Ico.verts[t[2]], Ico.verts[t[1]]);
                break;
            case World.B_TRANSPORT:
                m.col(.70f, .66f, .56f);
                m.loft(new float[][]{{-1, .12f, .1f, 0}, {-.72f, .26f, .22f, 0}, {.8f, .3f, .24f, 0}, {1, .22f, .18f, 0}}, 6, 0);
                m.col(.75f, .45f, .12f);
                for (int i = 0; i < 4; i++) { float z = -.45f + i * .32f; m.box(.33f, 0, z, .05f, .17f, .13f); m.box(-.33f, 0, z, .05f, .17f, .13f); }
                m.engine(0, 0, 1, .16f);
                break;
            case World.B_FRIGATE:
                m.col(.26f, .11f, .14f);
                m.loft(new float[][]{{-1.3f, .05f, .05f, 0}, {-.7f, .32f, .22f, 0}, {.5f, .42f, .3f, .02f}, {1.1f, .24f, .24f, 0}}, 6, 0);
                m.col(.5f, .12f, .15f);
                m.wing(.34f, 0, -.3f, .7f, 1.1f, -.14f, -.9f, -.35f, .03f);
                m.glow(1.2f, .25f, .1f);
                for (int i = 0; i < 5; i++) m.box(0, .3f, -.5f + i * .28f, .10f, .025f, .045f);
                m.loft(new float[][]{{1.1f, .2f, .2f, 0}, {1.12f, .05f, .05f, 0}}, 6, 0);
                break;
            default:
                return hull();
        }
        // Models are near unit radius; the draw call scales them by the body's radius.
        return m.build();
    }

    // ---- Sky, planets, terrain ------------------------------------------------------------
    static final class Noise {
        final float[] t = new float[512];
        Noise(long seed) { Random r = new Random(seed); for (int i = 0; i < t.length; i++) t[i] = r.nextFloat(); }
        float val(float x, float y, float z) {
            int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
            float fx = x - ix, fy = y - iy, fz = z - iz;
            fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy); fz = fz * fz * (3 - 2 * fz);
            float a = lerp(lerp(h(ix, iy, iz), h(ix + 1, iy, iz), fx), lerp(h(ix, iy + 1, iz), h(ix + 1, iy + 1, iz), fx), fy);
            float b = lerp(lerp(h(ix, iy, iz + 1), h(ix + 1, iy, iz + 1), fx), lerp(h(ix, iy + 1, iz + 1), h(ix + 1, iy + 1, iz + 1), fx), fy);
            return lerp(a, b, fz);
        }
        float h(int x, int y, int z) { return t[(x * 73 + y * 179 + z * 283 + 40960) & 511]; }
        float fbm(float x, float y, float z, int oct) {
            float s = 0, a = .5f;
            for (int i = 0; i < oct; i++) { s += val(x, y, z) * a; x = x * 2.03f + 7; y = y * 2.03f + 3; z = z * 2.03f + 11; a *= .5f; }
            return s;
        }
        static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    }

    private static void vtx(B m, float x, float y, float z, float nx, float ny, float nz, float r, float g, float b, float a) { m.v(x, y, z, nx, ny, nz, r, g, b, a); }

    /** Nebula backdrop baked into vertex colors at load time. It costs almost nothing per frame. */
    public static Gfx.Mesh sky(Data.Env e, long seed) {
        Noise n = new Noise(seed);
        int w = 72, h = 40;
        float[][] col = new float[(w + 1) * (h + 1)][];
        float[][] pos = new float[(w + 1) * (h + 1)][];
        boolean bright = e.ground;
        for (int j = 0; j <= h; j++) for (int i = 0; i <= w; i++) {
            double th = i * 2 * Math.PI / w, ph = j * Math.PI / h;
            float x = (float) (Math.sin(ph) * Math.cos(th)), y = (float) Math.cos(ph), z = (float) (Math.sin(ph) * Math.sin(th));
            pos[j * (w + 1) + i] = new float[]{x, y, z};
            float[] c;
            if (bright) {
                float t = (float) Math.pow(Math.max(0, y), .55f);
                float haze = n.fbm(x * 3, y * 6, z * 3, 3) * .18f;
                c = new float[]{mix(e.skyB[0], e.skyA[0], t) + haze, mix(e.skyB[1], e.skyA[1], t) + haze * .7f, mix(e.skyB[2], e.skyA[2], t) + haze * .4f};
            } else {
                float a = n.fbm(x * 1.6f + 3, y * 1.6f, z * 1.6f, 5);
                float b = n.fbm(x * 2.4f, y * 2.4f + 5, z * 2.4f, 4);
                float d = smooth(.42f, .72f, a), f = smooth(.45f, .78f, b);
                float dark = .10f + .9f * smooth(.34f, .62f, n.fbm(x * 3 + 9, y * 3, z * 3, 3));
                c = new float[]{(e.skyA[0] * d + e.skyB[0] * f) * dark + .004f, (e.skyA[1] * d + e.skyB[1] * f) * dark + .006f, (e.skyA[2] * d + e.skyB[2] * f) * dark + .012f};
            }
            col[j * (w + 1) + i] = c;
        }
        B m = new B();
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
            int a = j * (w + 1) + i, b = a + 1, c2 = a + w + 1, d = c2 + 1;
            emit(m, pos[a], col[a]); emit(m, pos[b], col[b]); emit(m, pos[c2], col[c2]);
            emit(m, pos[b], col[b]); emit(m, pos[d], col[d]); emit(m, pos[c2], col[c2]);
        }
        return m.build();
    }
    private static void emit(B m, float[] p, float[] c) { m.v(p[0] * 50, p[1] * 50, p[2] * 50, 0, 0, 0, c[0], c[1], c[2], 1); }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    private static float smooth(float a, float b, float x) { float t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); }

    public static Gfx.Mesh stars(long seed, int count) {
        Random r = new Random(seed);
        B m = new B();
        for (int i = 0; i < count; i++) {
            V3 d = new V3(r.nextFloat() * 2 - 1, r.nextFloat() * 2 - 1, r.nextFloat() * 2 - 1).norm();
            float b = r.nextFloat(); b = .25f + b * b * b * 1.0f;
            float tint = r.nextFloat();
            float sz = b > .75f ? 2.6f : b > .45f ? 1.8f : 1.2f;
            vtx(m, d.x * 49, d.y * 49, d.z * 49, sz, 0, 0, b * (tint < .3f ? 1 : tint < .6f ? .8f : 1), b * .9f, b * (tint < .3f ? .75f : 1), 1);
        }
        return new Gfx.Mesh(m.d, m.n, GL_POINTS);
    }

    /** Planet with lighting baked in, drawn at infinity. kind: 1 earth, 2 banded gas giant, 3 rust moon. */
    public static Gfx.Mesh planet(int kind, float[] sunDir, long seed) {
        Noise n = new Noise(seed);
        int w = 96, h = 64;
        V3 sun = new V3(sunDir[0], sunDir[1], sunDir[2]).norm();
        float[][] pos = new float[(w + 1) * (h + 1)][], col = new float[(w + 1) * (h + 1)][];
        for (int j = 0; j <= h; j++) for (int i = 0; i <= w; i++) {
            double th = i * 2 * Math.PI / w, ph = j * Math.PI / h;
            float x = (float) (Math.sin(ph) * Math.cos(th)), y = (float) Math.cos(ph), z = (float) (Math.sin(ph) * Math.sin(th));
            pos[j * (w + 1) + i] = new float[]{x, y, z};
            float r, g, b;
            if (kind == 1) {
                float land = n.fbm(x * 2.2f + 4, y * 2.2f, z * 2.2f, 5);
                float cloud = smooth(.5f, .72f, n.fbm(x * 3.5f, y * 7f, z * 3.5f, 4));
                if (land > .5f) { float t = smooth(.5f, .7f, land); r = mix(.18f, .42f, t); g = mix(.34f, .34f, t); b = mix(.14f, .2f, t); }
                else { r = .03f; g = .13f; b = .34f; }
                r = mix(r, .95f, cloud); g = mix(g, .95f, cloud); b = mix(b, .97f, cloud);
            } else if (kind == 2) {
                float band = (float) Math.sin(y * 19 + 2 * n.fbm(x * 2, y * 8, z * 2, 3)) * .5f + .5f;
                r = mix(.78f, .55f, band); g = mix(.64f, .42f, band); b = mix(.42f, .26f, band);
            } else {
                float t = n.fbm(x * 4, y * 4, z * 4, 5);
                float crater = smooth(.3f, .62f, t);
                r = mix(.25f, .55f, crater); g = mix(.24f, .50f, crater); b = mix(.25f, .46f, crater);
            }
            float d = Math.max(0, x * sun.x + y * sun.y + z * sun.z);
            float light = .015f + 1.05f * (float) Math.pow(d, .8f);
            col[j * (w + 1) + i] = new float[]{r * light, g * light, b * light};
        }
        B m = new B();
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
            int a = j * (w + 1) + i, b = a + 1, c = a + w + 1, d = c + 1;
            m.v(pos[a][0], pos[a][1], pos[a][2], 0, 0, 0, col[a][0], col[a][1], col[a][2], 1);
            m.v(pos[b][0], pos[b][1], pos[b][2], 0, 0, 0, col[b][0], col[b][1], col[b][2], 1);
            m.v(pos[c][0], pos[c][1], pos[c][2], 0, 0, 0, col[c][0], col[c][1], col[c][2], 1);
            m.v(pos[b][0], pos[b][1], pos[b][2], 0, 0, 0, col[b][0], col[b][1], col[b][2], 1);
            m.v(pos[d][0], pos[d][1], pos[d][2], 0, 0, 0, col[d][0], col[d][1], col[d][2], 1);
            m.v(pos[c][0], pos[c][1], pos[c][2], 0, 0, 0, col[c][0], col[c][1], col[c][2], 1);
        }
        return m.build();
    }

    /** Flat ring around the planet, with translucent bands. Unit is one planet radius. */
    public static Gfx.Mesh rings(long seed) {
        Noise n = new Noise(seed);
        B m = new B();
        int seg = 96, bands = 28;
        for (int b = 0; b < bands; b++) {
            float r0 = 1.28f + b * .045f, r1 = r0 + .045f;
            float a = .15f + .62f * n.fbm(b * .55f, 1, 2, 3) * 1.4f;
            if (b % 9 == 7) a *= .12f;
            float s = .72f + n.val(b * .9f, 4, 0) * .25f;
            for (int i = 0; i < seg; i++) {
                double t0 = i * 2 * Math.PI / seg, t1 = (i + 1) * 2 * Math.PI / seg;
                float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
                float cr = s, cg = s * .9f, cb = s * .74f;
                m.v(c0 * r0, 0, s0 * r0, 0, 0, 0, cr, cg, cb, a); m.v(c1 * r0, 0, s1 * r0, 0, 0, 0, cr, cg, cb, a); m.v(c0 * r1, 0, s0 * r1, 0, 0, 0, cr, cg, cb, a);
                m.v(c1 * r0, 0, s1 * r0, 0, 0, 0, cr, cg, cb, a); m.v(c1 * r1, 0, s1 * r1, 0, 0, 0, cr, cg, cb, a); m.v(c0 * r1, 0, s0 * r1, 0, 0, 0, cr, cg, cb, a);
            }
        }
        return m.build();
    }

    public static Gfx.Mesh terrain(World w) {
        int cells = 110;
        float span = w.env.arena * 1.6f, step = span * 2 / cells;
        Random r = new Random(4);
        B m = new B();
        for (int j = 0; j < cells; j++) for (int i = 0; i < cells; i++) {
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
        return m.build();
    }
    private static float[] tp(World w, float x, float z) { return new float[]{x, w.height(x, z), z}; }
}
