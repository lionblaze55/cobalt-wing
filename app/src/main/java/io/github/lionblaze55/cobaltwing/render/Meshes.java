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

        /**
         * Smooth-shaded hull through cross-sections {z, halfWidth, halfHeight, yCenter}. pal[i] is the color
         * {r, g, b, glow} of the stretch after section i. sq below 1 squares the cross-section off.
         */
        void hull(float[][] st, int sides, float xOff, float[][] pal, float sq) {
            int n = st.length;
            float[][][] P = new float[n][sides][], N = new float[n][sides][];
            for (int i = 0; i < n; i++) {
                int a = Math.max(i - 1, 0), b2 = Math.min(i + 1, n - 1);
                float slope = ((st[b2][1] - st[a][1]) + (st[b2][2] - st[a][2])) * .5f / Math.max(.01f, st[b2][0] - st[a][0]);
                for (int k = 0; k < sides; k++) {
                    double t = (k + .5) * 2 * Math.PI / sides;
                    float cs = (float) Math.cos(t), sn = (float) Math.sin(t);
                    float sx = Math.signum(cs) * (float) Math.pow(Math.abs(cs), sq), sy = Math.signum(sn) * (float) Math.pow(Math.abs(sn), sq);
                    P[i][k] = new float[]{xOff + sx * st[i][1], st[i][3] + sy * st[i][2], st[i][0]};
                    float nx = cs * Math.max(.05f, st[i][2]), ny = sn * Math.max(.05f, st[i][1]);
                    float l = (float) Math.sqrt(nx * nx + ny * ny);
                    nx /= l; ny /= l;
                    float nz = -slope, l2 = (float) Math.sqrt(1 + nz * nz);
                    N[i][k] = new float[]{nx / l2, ny / l2, nz / l2};
                }
            }
            for (int i = 0; i + 1 < n; i++) {
                float[] c = pal[Math.min(i, pal.length - 1)];
                for (int k = 0; k < sides; k++) {
                    int m2 = (k + 1) % sides;
                    hv(P[i][k], N[i][k], c); hv(P[i + 1][k], N[i + 1][k], c); hv(P[i + 1][m2], N[i + 1][m2], c);
                    hv(P[i][k], N[i][k], c); hv(P[i + 1][m2], N[i + 1][m2], c); hv(P[i][m2], N[i][m2], c);
                }
            }
            float keepR = r, keepG = g, keepB = b, keepE = e;
            float[] c0 = pal[0], c1 = pal[Math.min(n - 2, pal.length - 1)];
            float[] front = {xOff, st[0][3], st[0][0]}, back = {xOff, st[n - 1][3], st[n - 1][0]};
            for (int k = 0; k < sides; k++) {
                int m2 = (k + 1) % sides;
                r = c0[0]; g = c0[1]; b = c0[2]; e = c0[3]; tri(front, P[0][k], P[0][m2]);
                r = c1[0]; g = c1[1]; b = c1[2]; e = c1[3]; tri(back, P[n - 1][m2], P[n - 1][k]);
            }
            r = keepR; g = keepG; b = keepB; e = keepE;
        }
        /** Hull vertex. Undersides are darkened a little so the shape reads without real shadows. */
        private void hv(float[] p, float[] nrm, float[] c) {
            float ao = c[3] > 0 ? 1 : .72f + .28f * (nrm[1] * .5f + .5f);
            v(p[0], p[1], p[2], nrm[0], nrm[1], nrm[2], c[0] * ao, c[1] * ao, c[2] * ao, c[3]);
        }
        /** Round tube along Z in one color. */
        void tube(float x, float y, float z0, float z1, float r0, float r1, float[] c) {
            hull(new float[][]{{z0, r0, r0, y}, {z1, r1, r1, y}}, 8, x, new float[][]{c}, 1);
        }
        /** Thin glowing strip from p to q, widened along (wx, wy, wz). Drawn on both faces. */
        void strip(float[] p, float[] q, float wx, float wy, float wz) {
            float[] c = {q[0] + wx, q[1] + wy, q[2] + wz}, d = {p[0] + wx, p[1] + wy, p[2] + wz};
            tri(p, q, c); tri(p, c, d); tri(p, c, q); tri(p, d, c);
        }
        /** The same strip on both sides of the ship. */
        void strips(float x0, float y0, float z0, float x1, float y1, float z1, float wx, float wy, float wz) {
            strip(new float[]{x0, y0, z0}, new float[]{x1, y1, z1}, wx, wy, wz);
            strip(new float[]{-x0, y0, z0}, new float[]{-x1, y1, z1}, -wx, wy, wz);
        }
        /** Engine bell with a lit throat and a hot core. */
        void nozzle(float x, float y, float z, float rad, float[] glowCol) {
            float[] dark = {.10f, .11f, .14f, 0};
            hull(new float[][]{{z - rad * 2.2f, rad * .72f, rad * .72f, y}, {z - rad * .7f, rad, rad, y}, {z, rad * .9f, rad * .9f, y}}, 10, x, new float[][]{dark}, 1);
            hull(new float[][]{{z - rad * .3f, rad * .8f, rad * .8f, y}, {z + .02f, rad * .74f, rad * .74f, y}}, 10, x, new float[][]{glowCol}, 1);
            hull(new float[][]{{z + .03f, rad * .42f, rad * .42f, y}, {z + .06f, rad * .36f, rad * .36f, y}}, 8, x, new float[][]{{1.4f, 1.4f, 1.5f, 1}}, 1);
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

    // ---- Ships ----------------------------------------------------------------------------
    /** Forward is -Z. Dark hulls with lit trim: cyan for team 0, red for team 1 and the Hollow. Roughly 12 units long. */
    public static Gfx.Mesh ship(int shape, int team) {
        B m = new B();
        boolean hollow = shape >= 8;
        float[] D = hollow ? new float[]{.10f, .06f, .09f, 0} : new float[]{.17f, .18f, .21f, 0};   // Dark plating
        float[] M = hollow ? new float[]{.30f, .13f, .16f, 0} : new float[]{.50f, .52f, .57f, 0};   // Mid plating
        float[] L = hollow ? new float[]{.50f, .20f, .22f, 0} : new float[]{.84f, .86f, .90f, 0};   // Light plating
        float[] P = team == 0 && !hollow ? new float[]{.07f, .30f, .95f, 0} : new float[]{.85f, .10f, .10f, 0}; // Paint
        float[] G = team == 0 && !hollow ? new float[]{.22f, .78f, 1.3f, 1} : new float[]{1.35f, .26f, .10f, 1}; // Lit trim
        float[] glass = {.04f, .10f, .18f, .3f};
        switch (shape) {
            case 2: { // RESILIENT: broad armored hull with a shield pod on each wingtip
                m.hull(new float[][]{{-6.4f, .45f, .36f, 0}, {-4.6f, 1.5f, .9f, .1f}, {-1.4f, 2.15f, 1.2f, .2f}, {3, 2.35f, 1.3f, .2f}, {5.2f, 1.95f, 1.1f, .2f}}, 12, 0, new float[][]{P, M, D, M}, .62f);
                m.hull(new float[][]{{-4.6f, .2f, .12f, .86f}, {-3.3f, .7f, .36f, 1.15f}, {-1.4f, .7f, .36f, 1.3f}, {.2f, .3f, .15f, 1.3f}}, 8, 0, new float[][]{glass}, .8f);
                m.col(M[0], M[1], M[2]); m.wing(2.1f, -.1f, -.8f, 4.4f, 5.3f, -.1f, 1.2f, 4.4f, .26f);
                m.col(D[0], D[1], D[2]); m.wing(.12f, 1.2f, .4f, 4.6f, .12f, 2.5f, 2.9f, 4.9f, .1f);
                for (int sx = -1; sx <= 1; sx += 2) {
                    m.hull(new float[][]{{-.2f, .2f, .2f, -.1f}, {.8f, .72f, .72f, -.1f}, {3.8f, .72f, .72f, -.1f}, {4.8f, .3f, .3f, -.1f}}, 10, sx * 5.6f, new float[][]{P, D, D}, 1);
                    m.hull(new float[][]{{1.9f, .78f, .78f, -.1f}, {2.25f, .78f, .78f, -.1f}}, 10, sx * 5.6f, new float[][]{G}, 1);
                    m.hull(new float[][]{{3, .78f, .78f, -.1f}, {3.2f, .78f, .78f, -.1f}}, 10, sx * 5.6f, new float[][]{G}, 1);
                }
                m.glow(G[0], G[1], G[2]);
                m.strips(1.9f, .95f, -2.6f, 2.2f, 1.02f, 3.4f, .09f, 0, 0);
                m.strips(2.2f, .19f, -.6f, 5, .19f, 1.3f, 0, 0, .16f);
                m.nozzle(1.15f, .3f, 5.5f, .8f, G); m.nozzle(-1.15f, .3f, 5.5f, .8f, G);
                break;
            }
            case 3: { // AVENGER: delta wing carrying four missile pods
                m.hull(new float[][]{{-7.4f, .06f, .06f, 0}, {-5.2f, .46f, .36f, 0}, {-2.2f, 1, .68f, .1f}, {2, 1.28f, .84f, .15f}, {4.4f, 1.12f, .74f, .15f}, {5.3f, .86f, .58f, .1f}}, 12, 0, new float[][]{L, P, M, D, D}, .85f);
                m.hull(new float[][]{{-4, .12f, .08f, .5f}, {-2.8f, .46f, .3f, .7f}, {-1, .46f, .3f, .82f}, {.4f, .2f, .12f, .86f}}, 8, 0, new float[][]{glass}, .8f);
                m.col(M[0], M[1], M[2]); m.wing(1.1f, -.05f, -2.6f, 4.8f, 6.1f, -.45f, 3, 5.2f, .13f);
                m.col(P[0], P[1], P[2]); m.wing(.42f, .7f, 2.3f, 5, .95f, 2.6f, 4.1f, 5.5f, .08f);
                for (int sx = -1; sx <= 1; sx += 2) for (int k = 0; k < 2; k++) {
                    float px = sx * (2.3f + k * 1.5f), pz = .6f + k * 1.1f;
                    m.hull(new float[][]{{pz - 1, .05f, .05f, -.55f}, {pz - .3f, .27f, .27f, -.55f}, {pz + 2.4f, .27f, .27f, -.55f}}, 8, px, new float[][]{P, D}, 1);
                    m.hull(new float[][]{{pz + 2.4f, .2f, .2f, -.55f}, {pz + 2.45f, .16f, .16f, -.55f}}, 8, px, new float[][]{G}, 1);
                }
                m.glow(G[0], G[1], G[2]);
                m.strips(1.15f, .09f, -2.5f, 6, -.3f, 3.1f, 0, 0, .17f);
                m.strips(1.03f, .3f, -1.8f, 1.3f, .4f, 3.6f, 0, .08f, 0);
                m.nozzle(.62f, .12f, 5.6f, .56f, G); m.nozzle(-.62f, .12f, 5.6f, .56f, G);
                break;
            }
            case 5: { // BATTLESTAR: four wings, a long cannon on each
                m.hull(new float[][]{{-6.3f, .18f, .16f, 0}, {-4.6f, .72f, .54f, 0}, {-1.6f, 1.28f, .9f, .1f}, {3, 1.42f, 1, .1f}, {5, 1.08f, .78f, .1f}}, 12, 0, new float[][]{P, L, M, D}, .8f);
                m.hull(new float[][]{{-3.6f, .12f, .08f, .62f}, {-2.5f, .48f, .3f, .86f}, {-.8f, .48f, .3f, .98f}, {.6f, .2f, .12f, 1}}, 8, 0, new float[][]{glass}, .8f);
                m.col(M[0], M[1], M[2]);
                m.wing(1.15f, .35f, -.8f, 4, 5, 1.9f, 1, 3.6f, .12f);
                m.wing(1.15f, -.35f, -.8f, 4, 5, -1.9f, 1, 3.6f, .12f);
                for (int sx = -1; sx <= 1; sx += 2) for (int sy = -1; sy <= 1; sy += 2) {
                    m.hull(new float[][]{{-4.6f, .1f, .1f, sy * 1.9f}, {-4.4f, .17f, .17f, sy * 1.9f}, {-.6f, .2f, .2f, sy * 1.9f}, {.2f, .36f, .36f, sy * 1.9f}, {3.4f, .36f, .36f, sy * 1.9f}, {3.9f, .2f, .2f, sy * 1.9f}}, 8, sx * 5, new float[][]{G, D, M, P, D}, 1);
                }
                m.glow(G[0], G[1], G[2]);
                m.strips(1.2f, .5f, -.6f, 4.9f, 2.02f, 1.1f, 0, 0, .15f);
                m.strips(1.2f, -.5f, -.6f, 4.9f, -2.02f, 1.1f, 0, 0, .15f);
                m.nozzle(.7f, .1f, 5.3f, .62f, G); m.nozzle(-.7f, .1f, 5.3f, .62f, G);
                break;
            }
            case 8: { // DRONE: an eye in a shell
                m.hull(new float[][]{{-2.7f, .28f, .28f, 0}, {-1.9f, 1.45f, 1.45f, 0}, {-.15f, 1.95f, 1.95f, 0}, {.15f, 1.95f, 1.95f, 0}, {1.7f, 1.45f, 1.45f, 0}, {2.7f, .5f, .5f, 0}}, 12, 0, new float[][]{D, M, G, M, D}, 1);
                m.hull(new float[][]{{-2.9f, .04f, .04f, 0}, {-2.68f, .46f, .46f, 0}}, 10, 0, new float[][]{G}, 1);
                m.col(L[0], L[1], L[2]);
                m.wing(1.7f, 0, -.9f, 1.6f, 4.8f, 0, 1.2f, 2.6f, .1f);
                m.wing(.1f, 1.7f, -.9f, 1.6f, .1f, 4.8f, 1.2f, 2.6f, .1f);
                m.wing(.1f, -1.7f, -.9f, 1.6f, .1f, -4.8f, 1.2f, 2.6f, .1f);
                m.nozzle(0, 0, 2.9f, .46f, G);
                break;
            }
            case 9: { // RAIDER: forward-swept claws
                m.hull(new float[][]{{-5.9f, .06f, .06f, 0}, {-3.6f, .68f, .44f, 0}, {-.6f, 1.14f, .7f, 0}, {2.2f, 1, .6f, 0}, {3.5f, .58f, .4f, 0}}, 10, 0, new float[][]{L, M, D, D}, .8f);
                m.hull(new float[][]{{-3.3f, .5f, .1f, .44f}, {-1.8f, .8f, .12f, .64f}}, 6, 0, new float[][]{G}, .7f);
                m.col(M[0], M[1], M[2]); m.wing(.95f, 0, -1.8f, 2.2f, 6.1f, -.6f, -5.7f, -3.5f, .15f);
                m.glow(G[0], G[1], G[2]);
                m.strips(1, .17f, -1.7f, 6, -.42f, -5.6f, 0, 0, .2f);
                m.nozzle(0, 0, 3.7f, .6f, G);
                break;
            }
            case 10: { // HUNTER: four blades around a needle
                m.hull(new float[][]{{-8, .04f, .04f, 0}, {-5, .48f, .4f, 0}, {-2, 1, .8f, 0}, {2, 1.32f, 1, 0}, {4.2f, .9f, .7f, 0}, {5.1f, .5f, .42f, 0}}, 10, 0, new float[][]{G, L, M, D, D}, .85f);
                m.col(M[0], M[1], M[2]);
                m.wing(.9f, .3f, -3.2f, 3.4f, 6.2f, 1.7f, -6.3f, -4.3f, .12f);
                m.wing(.9f, -.3f, -3.2f, 3.4f, 6.2f, -1.7f, -6.3f, -4.3f, .12f);
                m.glow(G[0], G[1], G[2]);
                m.strips(.95f, .44f, -3.1f, 6.1f, 1.84f, -6.2f, 0, 0, .18f);
                m.strips(.95f, -.44f, -3.1f, 6.1f, -1.84f, -6.2f, 0, 0, .18f);
                m.nozzle(0, 0, 5.3f, .56f, G);
                break;
            }
            default: { // SCOUT: a slim dart with one big engine
                m.hull(new float[][]{{-8.8f, .05f, .05f, 0}, {-6, .32f, .26f, 0}, {-3, .72f, .55f, .05f}, {0, .95f, .72f, .1f}, {3, .9f, .7f, .1f}, {5, .64f, .54f, .05f}}, 12, 0, new float[][]{P, L, M, D, D}, .85f);
                m.hull(new float[][]{{-4.2f, .1f, .07f, .42f}, {-3, .4f, .28f, .62f}, {-1.2f, .4f, .28f, .76f}, {.2f, .18f, .1f, .78f}}, 8, 0, new float[][]{glass}, .8f);
                m.col(M[0], M[1], M[2]); m.wing(.8f, 0, -.6f, 4.2f, 4.8f, -.18f, 2.9f, 4.7f, .1f);
                m.col(P[0], P[1], P[2]); m.wing(.34f, .55f, 2.5f, 4.9f, 1.6f, 2.2f, 4.1f, 5.3f, .07f);
                m.wing(.5f, 0, -4.4f, -3, 1.7f, 0, -3.4f, -2.9f, .05f);
                m.glow(G[0], G[1], G[2]);
                m.strips(.85f, .12f, -.5f, 4.7f, -.06f, 3, 0, 0, .15f);
                m.strips(.78f, .2f, -2.4f, .98f, .28f, 3, 0, .07f, 0);
                m.nozzle(0, .05f, 5.5f, .66f, G);
            }
        }
        return m.build();
    }

    /**
     * The inside of the ship, seen from the pilot's eye at the origin, looking down -Z. Interceptors have a
     * wide open canopy. Fighters have a tighter one with a center spine.
     */
    public static Gfx.Mesh cockpit(boolean fighter, int team) {
        B m = new B();
        float tr = team == 0 ? .16f : .55f, tg = team == 0 ? .32f : .14f, tb = team == 0 ? .70f : .14f;
        float frame = .13f, dashY = fighter ? -.40f : -.43f, sill = fighter ? .78f : .92f, topX = fighter ? .42f : .58f, topY = fighter ? .46f : .52f;
        // Canopy frame
        m.col(frame, frame * 1.05f, frame * 1.2f);
        float[] dl = {-sill, dashY, -1.02f}, dr = {sill, dashY, -1.02f}, tl = {-topX, topY, -1.12f}, tr2 = {topX, topY, -1.12f};
        m.strut(dl, tl, .022f); m.strut(dr, tr2, .022f); m.strut(tl, tr2, .022f);
        // Rails run back past the pilot's shoulders so the frame has depth.
        m.strut(tl, new float[]{-topX * 1.3f, topY + .05f, .35f}, .02f);
        m.strut(tr2, new float[]{topX * 1.3f, topY + .05f, .35f}, .02f);
        m.strut(dl, new float[]{-sill * 1.2f, dashY - .02f, .35f}, .03f);
        m.strut(dr, new float[]{sill * 1.2f, dashY - .02f, .35f}, .03f);
        if (fighter) { // Short fins at the top of the windshield. Nothing crosses the aiming point.
            m.strut(new float[]{-topX * .55f, topY, -1.12f}, new float[]{-topX * .38f, topY - .13f, -1.14f}, .012f);
            m.strut(new float[]{topX * .55f, topY, -1.12f}, new float[]{topX * .38f, topY - .13f, -1.14f}, .012f);
        }
        // Nose ahead of the windshield: two painted facets meeting at a ridge, kept low and clear of the crosshair.
        float[] nl = {-.24f, dashY - .02f, -1.06f}, nr = {.24f, dashY - .02f, -1.06f}, ridge = {0, dashY + .035f, -1.06f}, tip = {0, dashY - .025f, -1.75f};
        m.col(tr * .8f, tg * .8f, tb * .8f); m.tri(nl, ridge, tip);
        m.col(tr * .55f, tg * .55f, tb * .55f); m.tri(ridge, nr, tip);
        // Dash: sloped panel, then a deck running toward the pilot
        m.col(.075f, .08f, .10f);
        float[] a = {-sill, dashY, -1.02f}, b = {sill, dashY, -1.02f}, c = {sill, dashY - .24f, -.70f}, d = {-sill, dashY - .24f, -.70f};
        m.quad(a, d, c, b);
        m.col(.05f, .053f, .066f);
        float[] e = {sill * 1.2f, dashY - .30f, .1f}, f = {-sill * 1.2f, dashY - .30f, .1f};
        m.quad(d, f, e, c);
        // Instruments. They glow, so the dash reads even with the sun behind you.
        float y0 = dashY - .06f, z0 = -.945f;
        m.glow(.05f, .15f, .34f); m.box(-.40f, y0, z0, .085f, .022f, .004f);
        m.glow(.36f, .20f, .04f); m.box(.40f, y0, z0, .085f, .022f, .004f);
        m.glow(.05f, .32f, .18f);
        for (int i = 0; i < 5; i++) m.box(-.096f + i * .048f, y0, z0, .011f, .011f, .004f);
        m.glow(.36f, .05f, .03f); m.box(-.66f, y0, z0, .018f, .011f, .004f); m.box(.66f, y0, z0, .018f, .011f, .004f);
        return m.build();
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
