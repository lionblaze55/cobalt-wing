package io.github.lionblaze55.cobaltwing.render;

import io.github.lionblaze55.cobaltwing.core.Data;
import static android.opengl.GLES30.GL_TRIANGLES;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * The seven ship models. Each one is assembled from a few kinds of solid part: bodies, wings, tubes and
 * engine bells. Colors are set per face, so paint has crisp edges, and normals are worked out at the end,
 * so curved parts shade smoothly while real edges stay sharp.
 *
 * Forward is -Z, up is +Y, and a ship is about 11 units long.
 */
public final class Ships {
    private Ships() {}

    /** Picks the color {r, g, b, glow} of a face from where its middle is. */
    interface Paint { float[] at(float x, float y, float z); }

    /** Where each ship's engines end, by shape: x, y, z and radius. The exhaust rings start there too. */
    static final float[][][] NOZZLES = {
        {{0, .06f, 5.5f, .66f}},
        {},
        {{1.15f, .2f, 5.6f, .8f}, {-1.15f, .2f, 5.6f, .8f}},
        {{1.5f, .1f, 5.6f, .56f}, {-1.5f, .1f, 5.6f, .56f}},
        {},
        {{.7f, .12f, 5.4f, .62f}, {-.7f, .12f, 5.4f, .62f}},
        {},
        {},
        {{0, 0, 2.9f, .46f}},
        {{0, 0, 3.8f, .6f}},
        {{0, 0, 5.3f, .56f}}
    };

    private static float[] c(float r, float g, float b) { return new float[]{r, g, b, 0}; }
    private static float[] lit(float r, float g, float b) { return new float[]{r, g, b, 1}; }
    /** A cross-section of a body: z, half width, height above and below the center line, center height, squareness (2 is an ellipse). */
    private static float[] s(float z, float w, float top, float bottom, float y, float square) { return new float[]{z, w, top, bottom, y, square}; }
    /** One end of a wing: x, y, z of the leading and trailing edge, and half thickness. */
    private static float[] w(float x, float y, float lead, float trail, float thick) { return new float[]{x, y, lead, trail, thick}; }

    // ---- The parts kit ---------------------------------------------------------------------
    static final class Kit {
        private float[] d = new float[7 * 3 * 512]; private int n;
        private float rx, ry, rz; private boolean inward;
        /** Colors for the next body's end caps. Null uses its paint. Cleared after each body. */
        float[] frontCap, backCap;

        /** Faces are turned to point away from this spot (or toward it, with inward set). */
        void ref(float x, float y, float z) { rx = x; ry = y; rz = z; }

        private void v(float[] p, float[] col) {
            if (n + 7 > d.length) d = java.util.Arrays.copyOf(d, d.length * 2);
            d[n++] = p[0]; d[n++] = p[1]; d[n++] = p[2]; d[n++] = col[0]; d[n++] = col[1]; d[n++] = col[2]; d[n++] = col[3];
        }

        void tri(float[] a, float[] b, float[] q, float[] col) {
            float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = q[0] - a[0], vy = q[1] - a[1], vz = q[2] - a[2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            if (nx * nx + ny * ny + nz * nz < 1e-12f) return;
            float mx = (a[0] + b[0] + q[0]) / 3 - rx, my = (a[1] + b[1] + q[1]) / 3 - ry, mz = (a[2] + b[2] + q[2]) / 3 - rz;
            boolean flip = (nx * mx + ny * my + nz * mz < 0) != inward;
            v(a, col);
            if (flip) { v(q, col); v(b, col); } else { v(b, col); v(q, col); }
        }
        void quad(float[] a, float[] b, float[] q, float[] e, float[] col) { tri(a, b, q, col); tri(a, q, e, col); }

        private static float[] ring(float xo, float[] st, int k, int sides) {
            double t = (k + .5) * 2 * Math.PI / sides;
            float co = (float) Math.cos(t), si = (float) Math.sin(t), e = 2 / st[5];
            float cx = Math.signum(co) * (float) Math.pow(Math.abs(co), e), cy = Math.signum(si) * (float) Math.pow(Math.abs(si), e);
            return new float[]{xo + st[1] * cx, st[4] + (cy > 0 ? st[2] : st[3]) * cy, st[0]};
        }

        /** A solid skin through cross-sections along Z, centered on x = xo. */
        void body(float xo, float[][] st, int sides, Paint p) { body(xo, st, sides, p, true, true); }
        void body(float xo, float[][] st, int sides, Paint p, boolean capFront, boolean capBack) {
            float[][][] r = new float[st.length][sides][];
            for (int i = 0; i < st.length; i++) for (int k = 0; k < sides; k++) r[i][k] = ring(xo, st[i], k, sides);
            for (int i = 0; i + 1 < st.length; i++) {
                float[] a = st[i], b = st[i + 1];
                ref(xo, (a[4] + (a[2] - a[3]) / 2 + b[4] + (b[2] - b[3]) / 2) / 2, (a[0] + b[0]) / 2);
                for (int k = 0; k < sides; k++) {
                    int m = (k + 1) % sides;
                    float[] q0 = r[i][k], q1 = r[i + 1][k], q2 = r[i + 1][m], q3 = r[i][m];
                    quad(q0, q1, q2, q3, p.at((q0[0] + q1[0] + q2[0] + q3[0]) / 4, (q0[1] + q1[1] + q2[1] + q3[1]) / 4, (q0[2] + q1[2] + q2[2] + q3[2]) / 4));
                }
            }
            for (int end = 0; end < 2; end++) {
                if (end == 0 ? !capFront : !capBack) continue;
                float[] e = st[end == 0 ? 0 : st.length - 1], mid = {xo, e[4] + (e[2] - e[3]) / 2, e[0]};
                float[] col = end == 0 ? frontCap : backCap;
                if (col == null) col = p.at(mid[0], mid[1], mid[2]);
                ref(xo, mid[1], e[0] + (end == 0 ? 1 : -1));
                float[][] q = r[end == 0 ? 0 : st.length - 1];
                for (int k = 0; k < sides; k++) tri(mid, q[k], q[(k + 1) % sides], col);
            }
            frontCap = backCap = null;
        }

        void tube(float x, float y, float z0, float z1, float r0, float r1, int sides, final float[] col) {
            body(x, new float[][]{s(z0, r0, r0, r0, y, 2), s(z1, r1, r1, r1, y, 2)}, sides, (px, py, pz) -> col);
        }

        /**
         * A solid wing or fin from root to tip, with a rounded front and a sharp back edge. It is as happy standing
         * up as lying flat. lead colors a thin strip along the front edge, and tip the part beyond tipFrom (0 to 1 along the span);
         * either can be null. mirror builds the other side too.
         */
        void wing(float[] root, float[] tip, float[] main, float[] lead, float[] tipCol, float tipFrom, boolean mirror) {
            float sx = tip[0] - root[0], sy = tip[1] - root[1], sl = (float) Math.sqrt(sx * sx + sy * sy);
            float ux = -sy / sl, uy = sx / sl; // Thickness is at right angles to the span.
            float[] cut = tipCol != null && tipFrom > 0 && tipFrom < 1 ? new float[]{0, tipFrom, 1} : new float[]{0, 1};
            for (int side = 1; side >= (mirror ? -1 : 1); side -= 2) {
                float[][][] st = new float[cut.length][][];
                for (int i = 0; i < cut.length; i++) {
                    float f = cut[i], x = root[0] + sx * f, y = root[1] + sy * f, z0 = root[2] + (tip[2] - root[2]) * f, z1 = root[3] + (tip[3] - root[3]) * f, t = root[4] + (tip[4] - root[4]) * f, ch = z1 - z0;
                    float edge = Math.min(ch * .3f, .26f); // The lit strip is the same width from root to tip.
                    float[][] prof = {{z0, 0}, {z0 + edge, t * .5f}, {z0 + ch * .3f, t}, {z0 + ch * .64f, t * .8f}, {z1, 0}, {z0 + ch * .64f, -t * .8f}, {z0 + ch * .3f, -t}, {z0 + edge, -t * .5f}};
                    st[i] = new float[8][];
                    for (int k = 0; k < 8; k++) st[i][k] = new float[]{side * (x + ux * prof[k][1]), y + uy * prof[k][1], prof[k][0]};
                }
                for (int i = 0; i + 1 < cut.length; i++) {
                    float[] mid = middle(st[i], st[i + 1]);
                    ref(mid[0], mid[1], mid[2]);
                    boolean outer = tipCol != null && (cut.length == 2 ? tipFrom <= 0 : i == 1);
                    for (int k = 0; k < 8; k++) {
                        int m = (k + 1) % 8;
                        float[] col = (k == 0 || k == 7) && lead != null ? lead : outer ? tipCol : main;
                        quad(st[i][k], st[i][m], st[i + 1][m], st[i + 1][k], col);
                    }
                    if (i == 0) cap(st[0], outer ? tipCol : main);
                    if (i == cut.length - 2) cap(st[i + 1], outer ? tipCol : main);
                }
            }
        }
        private static float[] middle(float[][] a, float[][] b) {
            float[] m = new float[3];
            for (float[] q : a) { m[0] += q[0]; m[1] += q[1]; m[2] += q[2]; }
            if (b != null) for (float[] q : b) { m[0] += q[0]; m[1] += q[1]; m[2] += q[2]; }
            int count = a.length + (b == null ? 0 : b.length);
            m[0] /= count; m[1] /= count; m[2] /= count;
            return m;
        }
        /** Closes a wing's end. The reference spot is still the middle of the wing piece next to it. */
        private void cap(float[][] q, float[] col) {
            float[] m = middle(q, null);
            for (int k = 0; k < q.length; k++) tri(m, q[k], q[(k + 1) % q.length], col);
        }

        void box(float cx, float cy, float cz, float hx, float hy, float hz, float[] col) {
            ref(cx, cy, cz);
            float[][] q = new float[8][];
            for (int i = 0; i < 8; i++) q[i] = new float[]{cx + ((i & 1) == 0 ? -hx : hx), cy + ((i & 2) == 0 ? -hy : hy), cz + ((i & 4) == 0 ? -hz : hz)};
            int[][] f = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
            for (int[] g : f) quad(q[g[0]], q[g[1]], q[g[2]], q[g[3]], col);
        }

        /** A square beam between any two points. */
        void bar(float[] p, float[] q, float r, float[] col) {
            float dx = q[0] - p[0], dy = q[1] - p[1], dz = q[2] - p[2], len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            boolean steep = Math.abs(dy) > .9f * len;
            float ax = steep ? 1 : 0, ay = steep ? 0 : 1; // Any direction that is not along the beam.
            float ux = dy * 0 - dz * ay, uy = dz * ax - dx * 0, uz = dx * ay - dy * ax, ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
            ux *= r / ul; uy *= r / ul; uz *= r / ul;
            float vx = dy * uz - dz * uy, vy = dz * ux - dx * uz, vz = dx * uy - dy * ux, vl = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
            vx *= r / vl; vy *= r / vl; vz *= r / vl;
            float[][] a = new float[4][], b = new float[4][];
            for (int i = 0; i < 4; i++) {
                float su = i == 0 || i == 3 ? 1 : -1, sv = i < 2 ? 1 : -1;
                a[i] = new float[]{p[0] + ux * su + vx * sv, p[1] + uy * su + vy * sv, p[2] + uz * su + vz * sv};
                b[i] = new float[]{q[0] + ux * su + vx * sv, q[1] + uy * su + vy * sv, q[2] + uz * su + vz * sv};
            }
            ref((p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2);
            for (int i = 0; i < 4; i++) quad(a[i], a[(i + 1) % 4], b[(i + 1) % 4], b[i], col);
            quad(a[0], a[1], a[2], a[3], col); quad(b[0], b[1], b[2], b[3], col);
        }

        /** A small lamp. */
        void light(float x, float y, float z, float r, float[] col) {
            ref(x, y, z);
            float[][] q = {{x + r, y, z}, {x, y + r, z}, {x - r, y, z}, {x, y - r, z}};
            float[] front = {x, y, z - r * 1.6f}, back = {x, y, z + r * 1.6f};
            for (int k = 0; k < 4; k++) { tri(front, q[k], q[(k + 1) % 4], col); tri(back, q[k], q[(k + 1) % 4], col); }
        }

        /** An engine bell that ends at z, open at the back, with a lit throat. */
        void nozzle(float x, float y, float z, float r, final float[] dark, float[] glow) {
            int sides = 14;
            body(x, new float[][]{s(z - r * 2.2f, r * .72f, r * .72f, r * .72f, y, 2), s(z - r * .8f, r, r, r, y, 2), s(z, r * .9f, r * .9f, r * .9f, y, 2)}, sides, (px, py, pz) -> dark, true, false);
            float[] rim = s(z, r * .9f, r * .9f, r * .9f, y, 2), throat = s(z - r * .5f, r * .68f, r * .68f, r * .68f, y, 2), core = s(z - r * .5f, r * .34f, r * .34f, r * .34f, y, 2);
            float[] dim = {glow[0] * .45f, glow[1] * .45f, glow[2] * .45f, .7f}, hot = {1.5f, 1.5f, 1.55f, 1}, mid = {x, y, z - r * .5f};
            for (int k = 0; k < sides; k++) {
                int m = (k + 1) % sides;
                inward = true; ref(x, y, z - r * .25f);
                quad(ring(x, rim, k, sides), ring(x, rim, m, sides), ring(x, throat, m, sides), ring(x, throat, k, sides), dim);
                inward = false; ref(x, y, z - 20);
                quad(ring(x, throat, k, sides), ring(x, throat, m, sides), ring(x, core, m, sides), ring(x, core, k, sides), glow);
                tri(mid, ring(x, core, k, sides), ring(x, core, m, sides), hot);
            }
        }

        /**
         * Turns the faces into a mesh. A corner is shaded smoothly with the neighbouring faces that meet it at
         * less than 50 degrees; anything sharper stays an edge.
         */
        Gfx.Mesh build() {
            int count = n / 7;
            float[] area = new float[count * 3], unit = new float[count * 3];
            HashMap<Long, ArrayList<Integer>> at = new HashMap<>();
            for (int t = 0; t + 2 < count; t += 3) {
                int a = t * 7, b = a + 7, q = a + 14;
                float ux = d[b] - d[a], uy = d[b + 1] - d[a + 1], uz = d[b + 2] - d[a + 2], vx = d[q] - d[a], vy = d[q + 1] - d[a + 1], vz = d[q + 2] - d[a + 2];
                float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                for (int i = t; i < t + 3; i++) {
                    area[i * 3] = nx; area[i * 3 + 1] = ny; area[i * 3 + 2] = nz;
                    unit[i * 3] = nx / l; unit[i * 3 + 1] = ny / l; unit[i * 3 + 2] = nz / l;
                    long key = Math.round(d[i * 7] * 400) * 73856093L ^ Math.round(d[i * 7 + 1] * 400) * 19349663L ^ Math.round(d[i * 7 + 2] * 400) * 83492791L;
                    ArrayList<Integer> list = at.get(key);
                    if (list == null) { list = new ArrayList<>(); at.put(key, list); }
                    list.add(i);
                }
            }
            float[] out = new float[count * 10];
            for (ArrayList<Integer> list : at.values()) for (int i : list) {
                float nx = 0, ny = 0, nz = 0;
                for (int j : list) {
                    if (unit[i * 3] * unit[j * 3] + unit[i * 3 + 1] * unit[j * 3 + 1] + unit[i * 3 + 2] * unit[j * 3 + 2] < .64f) continue;
                    nx += area[j * 3]; ny += area[j * 3 + 1]; nz += area[j * 3 + 2];
                }
                float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                int o = i * 10, s = i * 7;
                out[o] = d[s]; out[o + 1] = d[s + 1]; out[o + 2] = d[s + 2];
                out[o + 3] = nx / l; out[o + 4] = ny / l; out[o + 5] = nz / l;
                out[o + 6] = d[s + 3]; out[o + 7] = d[s + 4]; out[o + 8] = d[s + 5]; out[o + 9] = d[s + 6];
            }
            return new Gfx.Mesh(out, out.length, GL_TRIANGLES);
        }
    }

    // ---- The ships -------------------------------------------------------------------------
    /**
     * Cobalt Squadron ships are pale with dark machinery, team paint (blue, or red for the red team) and lit
     * trim along the hull and the front of the wings. The Hollow's are dark, with glowing edges.
     */
    public static Gfx.Mesh build(int shape, int team, Data.PaintJob job) {
        Kit k = new Kit();
        boolean hollow = shape >= 8, red = team == 1;
        final float[] W = hollow ? c(.23f, .22f, .27f) : job.hull != null ? c(job.hull[0], job.hull[1], job.hull[2]) : c(.80f, .83f, .88f);  // Hull
        final float[] S = hollow ? c(.13f, .125f, .16f) : job.hull != null ? c(job.hull[0] * .5f, job.hull[1] * .5f, job.hull[2] * .52f) : c(.40f, .44f, .51f); // Shadowed panels and bellies
        final float[] D = hollow ? c(.05f, .05f, .065f) : c(.10f, .11f, .14f); // Machinery
        final float[] P = job.trim != null ? c(job.trim[0], job.trim[1], job.trim[2]) : red ? c(.80f, .10f, .08f) : c(.05f, .25f, .88f); // Paint
        final float[] G = red ? lit(1.5f, .20f, .07f) : lit(.30f, .85f, 1.5f); // Lamps and engine glow
        final float[] E = {1.25f, .10f, .04f, .75f};                              // The Hollow's glowing edges
        final float[] GLASS = hollow ? lit(1.4f, .22f, .08f) : new float[]{.05f, .10f, .17f, .2f};
        // On the hulls, the faces just above the widest point are lit: that draws a line of light down each side.
        final Paint shadow = (x, y, z) -> S, dark = (x, y, z) -> D, glass = (x, y, z) -> GLASS, plain = (x, y, z) -> y < -.04f ? S : W;
        switch (shape) {
            case 2: { // BULWARK: a broad armored block with a shield emitter on each wingtip.
                k.body(0, new float[][]{s(-6.4f, .42f, .3f, .3f, 0, 3), s(-5.6f, .9f, .52f, .48f, .04f, 3.6f), s(-4.6f, 1.4f, .8f, .7f, .08f, 3.8f), s(-1.4f, 2.05f, 1.1f, .9f, .15f, 4), s(1, 2.16f, 1.16f, .93f, .15f, 4), s(2, 2.2f, 1.18f, .94f, .15f, 4), s(3, 2.25f, 1.2f, .95f, .15f, 4), s(5.2f, 1.9f, 1, .85f, .15f, 3.6f)},
                    16, (x, y, z) -> z < -5.6f ? P : y < -.2f ? S : z > 1 && z < 2 ? P : y > .2f && y < .62f && Math.abs(x) > 1 ? G : W);
                k.body(0, new float[][]{s(-4.8f, .05f, .04f, 0, .68f, 2), s(-3.5f, .66f, .34f, 0, .84f, 2), s(-1.6f, .72f, .4f, 0, 1.06f, 2), s(-.2f, .5f, .26f, 0, 1.12f, 2), s(.8f, .05f, .04f, 0, 1.14f, 2)}, 10, glass);
                k.body(0, new float[][]{s(.6f, .6f, .2f, 0, 1.2f, 4), s(1.4f, 1.2f, .3f, 0, 1.24f, 4), s(3.6f, 1.3f, .3f, 0, 1.26f, 4), s(4.8f, .9f, .16f, 0, 1.1f, 4)}, 10, shadow); // Armor over the engines
                k.wing(w(2, -.1f, -.8f, 4.4f, .3f), w(5.3f, -.1f, 1.2f, 4.4f, .16f), W, G, null, 1, true);
                k.wing(w(0, 1.4f, .4f, 4.6f, .14f), w(0, 2.7f, 2.9f, 4.9f, .05f), P, null, W, .72f, false);
                for (int e = -1; e <= 1; e += 2) {
                    k.body(e * 5.6f, new float[][]{s(-.2f, .2f, .2f, .2f, -.1f, 2), s(.8f, .72f, .72f, .72f, -.1f, 2.4f), s(1.9f, .76f, .76f, .76f, -.1f, 2.4f), s(2.25f, .76f, .76f, .76f, -.1f, 2.4f), s(3, .76f, .76f, .76f, -.1f, 2.4f), s(3.3f, .76f, .76f, .76f, -.1f, 2.4f), s(3.8f, .72f, .72f, .72f, -.1f, 2.4f), s(4.8f, .3f, .3f, .3f, -.1f, 2)},
                        12, (x, y, z) -> z < .8f ? P : z > 1.9f && z < 2.25f || z > 3 && z < 3.3f ? G : D);
                    k.tube(e * 1.2f, -.5f, -6.6f, -4.2f, .09f, .12f, 8, D);
                    k.frontCap = D;
                    k.body(e * 1.55f, new float[][]{s(-3.6f, .4f, .05f, .3f, -.5f, 4), s(-1, .5f, .05f, .34f, -.62f, 4), s(2.4f, .5f, .05f, .2f, -.7f, 4)}, 8, shadow); // Intakes under the nose
                }
                break;
            }
            case 3: { // TALON: a needle-nosed cockpit pod between two engine booms, on a sharp delta. Four missiles underneath.
                k.body(0, new float[][]{s(-7.4f, .05f, .05f, .05f, 0, 2), s(-6.2f, .24f, .2f, .16f, 0, 2.2f), s(-5, .42f, .34f, .26f, 0, 2.4f), s(-2.6f, .7f, .52f, .38f, .04f, 2.8f), s(0, .78f, .56f, .42f, .06f, 2.8f), s(2.2f, .6f, .44f, .36f, .06f, 2.6f), s(3.9f, .2f, .16f, .14f, .06f, 2.2f)},
                    16, (x, y, z) -> z < -6.2f ? P : y < -.1f ? S : y > .1f && y < .3f && Math.abs(x) > .25f && z > -5 && z < 2.2f ? G : W);
                k.body(0, new float[][]{s(-4.4f, .05f, .04f, 0, .3f, 2), s(-3.2f, .36f, .3f, 0, .42f, 2), s(-1.6f, .42f, .38f, 0, .5f, 2), s(-.2f, .3f, .26f, 0, .54f, 2), s(.8f, .05f, .04f, 0, .5f, 2)}, 10, glass);
                for (int e = -1; e <= 1; e += 2) { // The booms: a gun prong at the front, an engine at the back.
                    k.body(e * 1.5f, new float[][]{s(-4.8f, .04f, .04f, .04f, 0, 2), s(-3.4f, .1f, .1f, .1f, 0, 2), s(-1.8f, .14f, .14f, .14f, .02f, 2), s(-1.4f, .34f, .32f, .28f, .03f, 2.6f), s(0, .5f, .46f, .38f, .06f, 3), s(2.4f, .6f, .52f, .42f, .1f, 3), s(3.2f, .6f, .52f, .42f, .1f, 3), s(4.6f, .58f, .5f, .42f, .1f, 2.6f)},
                        12, (x, y, z) -> z < -1.4f ? D : z > 2.4f && z < 3.2f ? P : y < -.08f ? S : W);
                    k.light(e * 1.5f, 0, -4.86f, .06f, G);
                }
                k.wing(w(.5f, .02f, -1.2f, 3.5f, .17f), w(1.3f, .04f, -.7f, 3.7f, .17f), S, null, null, 1, true);
                k.wing(w(1.9f, 0, -1.4f, 4.8f, .18f), w(6.1f, -.45f, 3, 5.2f, .05f), W, G, P, .86f, true);
                k.wing(w(1.5f, .5f, 2.3f, 5, .1f), w(2.05f, 2.5f, 4.1f, 5.5f, .035f), P, null, W, .76f, true);
                for (int e = -1; e <= 1; e += 2) for (int i = 0; i < 2; i++) {
                    final float px = 2.9f + i * 1.3f, z0 = 1 + i, py = -.56f - i * .1f;
                    k.body(e * px, new float[][]{s(z0 - .7f, .03f, .03f, .03f, py, 2), s(z0, .24f, .24f, .24f, py, 2), s(z0 + 2, .24f, .24f, .24f, py, 2), s(z0 + 2.5f, .24f, .24f, .24f, py, 2), s(z0 + 2.7f, .15f, .15f, .15f, py, 2)}, 8, (x, y, z) -> z < z0 ? P : z > z0 + 2 ? D : W);
                    k.box(e * px, py + .3f, z0 + 1.2f, .05f, .12f, .6f, S);
                }
                break;
            }
            case 5: { // BROADSIDE: four wings in a cross, with a long cannon on the end of each.
                k.body(0, new float[][]{s(-6.3f, .16f, .14f, .14f, 0, 2.2f), s(-5.4f, .44f, .34f, .3f, 0, 2.4f), s(-4.6f, .66f, .5f, .42f, 0, 2.6f), s(-1.6f, 1.2f, .84f, .66f, .08f, 3), s(1.6f, 1.3f, .9f, .69f, .1f, 3.2f), s(2.4f, 1.32f, .91f, .7f, .1f, 3.2f), s(3, 1.34f, .92f, .7f, .1f, 3.2f), s(5, 1.04f, .74f, .6f, .1f, 2.8f)},
                    16, (x, y, z) -> z < -5.4f ? P : y < -.16f ? S : z > 1.6f && z < 2.4f ? P : y > .14f && y < .46f && Math.abs(x) > .4f && z > -4.4f ? G : W);
                k.body(0, new float[][]{s(-3.8f, .05f, .04f, 0, .44f, 2), s(-2.6f, .46f, .3f, 0, .62f, 2), s(-.8f, .5f, .36f, 0, .8f, 2), s(.4f, .34f, .24f, 0, .86f, 2), s(1.4f, .05f, .04f, 0, .88f, 2)}, 10, glass);
                for (int up = -1; up <= 1; up += 2) {
                    k.wing(w(1.1f, .1f + up * .3f, -.8f, 4, .17f), w(5, up * 1.9f, 1, 3.6f, .08f), W, G, P, .84f, true);
                    for (int e = -1; e <= 1; e += 2) {
                        float px = e * 5, py = up * 1.9f;
                        k.body(px, new float[][]{s(-.6f, .17f, .17f, .17f, py, 2), s(.2f, .36f, .36f, .36f, py, 2.4f), s(1.2f, .38f, .38f, .38f, py, 2.4f), s(1.6f, .38f, .38f, .38f, py, 2.4f), s(3.4f, .36f, .36f, .36f, py, 2.4f), s(3.9f, .2f, .2f, .2f, py, 2)}, 10, (x, y, z) -> z > 1.2f && z < 1.6f ? P : z < .2f ? D : S);
                        k.tube(px, py, -4.4f, -.6f, .1f, .17f, 8, D);
                        k.tube(px, py, -4.7f, -4.4f, .16f, .16f, 8, D);
                        k.light(px, py, -4.72f, .09f, G);
                    }
                }
                break;
            }
            case 8: { // DRONE: an eye in a round shell, with four fins.
                k.frontCap = E;
                k.body(0, new float[][]{s(-2.7f, .5f, .5f, .5f, 0, 2), s(-1.9f, 1.45f, 1.45f, 1.45f, 0, 2), s(-.15f, 1.95f, 1.95f, 1.95f, 0, 2), s(.15f, 1.95f, 1.95f, 1.95f, 0, 2), s(1.7f, 1.45f, 1.45f, 1.45f, 0, 2), s(2.7f, .5f, .5f, .5f, 0, 2)}, 14, (x, y, z) -> Math.abs(z) < .15f ? E : z < -1.9f ? D : W);
                k.wing(w(1.7f, 0, -.9f, 1.6f, .14f), w(4.8f, 0, 1.2f, 2.6f, .04f), W, E, null, 1, true);
                k.wing(w(0, 1.7f, -.9f, 1.6f, .14f), w(0, 4.8f, 1.2f, 2.6f, .04f), W, E, null, 1, false);
                k.wing(w(0, -1.7f, -.9f, 1.6f, .14f), w(0, -4.8f, 1.2f, 2.6f, .04f), W, E, null, 1, false);
                break;
            }
            case 9: { // RAIDER: a wedge with two long claws swept forward past its nose.
                k.body(0, new float[][]{s(-5.9f, .05f, .05f, .05f, 0, 2), s(-3.6f, .64f, .42f, .36f, 0, 2), s(-.6f, 1.1f, .68f, .56f, 0, 2), s(2.2f, .98f, .6f, .5f, 0, 2), s(3.6f, .6f, .42f, .4f, 0, 2)}, 6, plain);
                k.body(0, new float[][]{s(-3.6f, .05f, .03f, 0, .2f, 2), s(-3.2f, .4f, .16f, 0, .22f, 2), s(-1.8f, .66f, .2f, 0, .34f, 2), s(-1.4f, .05f, .03f, 0, .4f, 2)}, 6, glass);
                k.wing(w(.95f, 0, -1.8f, 2.2f, .2f), w(6.1f, -.6f, -5.7f, -3.5f, .05f), W, E, null, 1, true);
                k.wing(w(.5f, .4f, 1, 3.2f, .1f), w(1.7f, 1.6f, 2.6f, 3.9f, .03f), S, E, null, 1, true);
                for (int e = -1; e <= 1; e += 2) k.body(e * 1.05f, new float[][]{s(-.8f, .05f, .05f, .05f, -.2f, 2), s(.2f, .3f, .24f, .24f, -.2f, 2), s(2.6f, .32f, .26f, .26f, -.2f, 2), s(3.4f, .16f, .14f, .14f, -.2f, 2)}, 6, dark);
                break;
            }
            case 10: { // HUNTER: a trident of spikes with four blades swept forward around it.
                k.body(0, new float[][]{s(-8, .04f, .04f, .04f, 0, 2), s(-6.6f, .22f, .18f, .16f, 0, 2), s(-5, .46f, .38f, .34f, 0, 2), s(-2, .95f, .74f, .6f, 0, 2), s(2, 1.25f, .92f, .74f, 0, 2), s(4.2f, .88f, .66f, .58f, 0, 2), s(5.1f, .5f, .4f, .38f, 0, 2)}, 6, (x, y, z) -> z < -6.6f ? E : y < -.04f ? S : W);
                k.body(0, new float[][]{s(-4.6f, .05f, .03f, 0, .24f, 2), s(-4, .34f, .16f, 0, .3f, 2), s(-2.2f, .6f, .22f, 0, .46f, 2), s(-1.6f, .05f, .03f, 0, .54f, 2)}, 6, glass);
                for (int up = -1; up <= 1; up += 2) k.wing(w(.9f, up * .3f, -3.2f, 3.4f, .17f), w(6.2f, up * 1.7f, -6.3f, -4.3f, .04f), W, E, null, 1, true);
                k.wing(w(0, .8f, 1.4f, 4.4f, .12f), w(0, 2.2f, 3.8f, 5, .03f), S, E, null, 1, false);
                for (int e = -1; e <= 1; e += 2) k.body(e * 1.3f, new float[][]{s(-6.6f, .03f, .03f, .03f, -.1f, 2), s(-5.4f, .1f, .08f, .08f, -.1f, 2), s(-1.5f, .2f, .16f, .16f, -.1f, 2), s(1.2f, .34f, .28f, .28f, -.1f, 2), s(3.8f, .36f, .3f, .3f, -.1f, 2), s(4.7f, .18f, .16f, .16f, -.1f, 2)}, 6, (x, y, z) -> z < -5.4f ? E : D);
                break;
            }
            default: { // DART: a needle-nosed dart with canards, gun prongs, one big engine and angled tails.
                k.body(0, new float[][]{s(-8.8f, .05f, .05f, .05f, 0, 2), s(-7.2f, .2f, .16f, .14f, 0, 2.1f), s(-6, .3f, .24f, .2f, 0, 2.2f), s(-3, .66f, .5f, .4f, .03f, 2.6f), s(0, .9f, .66f, .5f, .08f, 2.8f), s(2.2f, .9f, .66f, .5f, .08f, 2.8f), s(3, .86f, .64f, .5f, .08f, 2.7f), s(5, .64f, .52f, .46f, .05f, 2.4f)},
                    16, (x, y, z) -> z < -7.2f || z > 2.2f && z < 3 ? P : y < -.1f ? S : y > .1f && y < .32f && Math.abs(x) > .3f && z > -5.6f ? G : W);
                k.body(0, new float[][]{s(-4.6f, .05f, .04f, 0, .28f, 2), s(-3.3f, .36f, .3f, 0, .4f, 2), s(-1.5f, .42f, .4f, 0, .54f, 2), s(-.2f, .3f, .24f, 0, .62f, 2), s(.7f, .05f, .04f, 0, .64f, 2)}, 10, glass);
                for (int e = -1; e <= 1; e += 2) {
                    k.frontCap = D;
                    k.body(e * .86f, new float[][]{s(-1.9f, .2f, .22f, .22f, -.04f, 3.5f), s(-1.6f, .3f, .3f, .3f, -.04f, 3.5f), s(2.4f, .34f, .3f, .3f, 0, 3.5f), s(4.4f, .18f, .2f, .2f, .02f, 2.5f)}, 10, shadow);
                    k.tube(e * 1.25f, -.1f, -4.2f, .6f, .035f, .1f, 6, D); // Gun prongs
                    k.light(e * 1.25f, -.1f, -4.26f, .05f, G);
                }
                k.wing(w(.8f, 0, -.6f, 4.2f, .16f), w(4.8f, -.18f, 2.9f, 4.7f, .05f), W, G, P, .82f, true);
                k.wing(w(.34f, .55f, 2.5f, 4.9f, .09f), w(1.6f, 2.2f, 4.1f, 5.3f, .03f), P, null, W, .78f, true);
                k.wing(w(.4f, 0, -4.5f, -3, .06f), w(1.7f, 0, -3.4f, -2.9f, .02f), W, G, null, 1, true);
                k.wing(w(4.8f, -.18f, 3, 4.7f, .05f), w(5.5f, -1, 4, 4.9f, .02f), P, G, null, 1, true); // Wingtips turned down
            }
        }
        for (float[] e : NOZZLES[NOZZLES[shape].length == 0 ? 0 : shape]) k.nozzle(e[0], e[1], e[2], e[3], D, G);
        return k.build();
    }

    // ---- The cockpit -----------------------------------------------------------------------
    /**
     * The inside of the ship, seen from the pilot's eye at the origin looking down -Z: a slim canopy frame, the
     * nose ahead, and a dash with three lit screens. Nothing rises above the dash near the middle, so the view
     * and the reticle stay clear. Fighters get a tighter canopy than interceptors.
     */
    public static Gfx.Mesh cockpit(boolean fighter, int team, Data.PaintJob job) {
        Kit k = new Kit();
        boolean red = team == 1;
        final float[] frame = c(.075f, .08f, .10f), deck = c(.045f, .048f, .06f), bezel = c(.11f, .12f, .15f), hull = job.hull != null ? c(job.hull[0] * .4f, job.hull[1] * .4f, job.hull[2] * .42f) : c(.3f, .32f, .37f);
        final float[] paint = job.trim != null ? c(job.trim[0] * .7f, job.trim[1] * .7f, job.trim[2] * .7f) : red ? c(.62f, .09f, .07f) : c(.05f, .2f, .68f);
        final float[] trim = red ? new float[]{.9f, .2f, .08f, .8f} : new float[]{.12f, .5f, 1, .8f};
        final float[] glass = {.02f, .06f, .12f, .6f}, cyan = {.15f, .7f, 1, .9f}, amber = {1, .62f, .16f, .9f}, green = {.25f, 1, .55f, .9f};
        final float dashY = fighter ? -.34f : -.36f, sill = fighter ? .78f : .92f, topX = fighter ? .42f : .58f, topY = fighter ? .46f : .52f;

        // The nose, ahead of the windshield and below the line of sight.
        k.body(0, new float[][]{s(-2.7f, .02f, .015f, .02f, dashY - .14f, 2), s(-2.2f, .1f, .04f, .04f, dashY - .13f, 2.3f), s(-1.6f, .2f, .06f, .06f, dashY - .11f, 2.6f), s(-1.03f, .28f, .07f, .08f, dashY - .09f, 2.8f)},
            12, (x, y, z) -> z < -2.2f ? paint : hull, true, false);

        // Canopy: two pillars, a bow across the top, and rails running back past the pilot's shoulders.
        float[] dl = {-sill, dashY, -1.02f}, dr = {sill, dashY, -1.02f}, tl = {-topX, topY, -1.12f}, tr = {topX, topY, -1.12f};
        k.bar(dl, tl, .014f, frame); k.bar(dr, tr, .014f, frame); k.bar(tl, tr, .012f, frame);
        k.bar(tl, new float[]{-topX * 1.35f, topY + .06f, .4f}, .012f, frame); k.bar(tr, new float[]{topX * 1.35f, topY + .06f, .4f}, .012f, frame);
        for (int e = -1; e <= 1; e += 2) {
            k.bar(new float[]{e * sill, dashY, -1.02f}, new float[]{e * sill * 1.22f, dashY - .02f, .4f}, .024f, frame);
            // A line of light along each sill.
            k.bar(new float[]{e * sill * .985f, dashY + .026f, -1}, new float[]{e * sill * 1.2f, dashY + .006f, .38f}, .004f, trim);
        }

        // Dash: a hood along the top edge, a sloped panel facing the pilot, and a deck running back.
        final float y1 = dashY - .2f, z0 = -1.02f, z1 = -.95f; // The panel stands almost upright, where the pilot can see it.
        k.bar(dl, dr, .02f, frame);
        k.ref(0, dashY - 2, -3); // Everything below faces up and back, toward the pilot.
        k.quad(new float[]{-sill, dashY, z0}, new float[]{sill, dashY, z0}, new float[]{sill, y1, z1}, new float[]{-sill, y1, z1}, frame);
        k.quad(new float[]{-sill, y1, z1}, new float[]{sill, y1, z1}, new float[]{sill * 1.22f, y1 - .05f, .2f}, new float[]{-sill * 1.22f, y1 - .05f, .2f}, deck);
        // Screens sit a hair above the panel. u runs across it from -1 to 1, v down it from 0 to 1.
        Panel on = new Panel(k, sill, dashY, y1, z0, z1);
        on.box(-.27f, .12f, .27f, .92f, .001f, bezel); on.box(-.25f, .17f, .25f, .87f, .002f, glass); // Center: the scope.
        on.frame(-.17f, .28f, .17f, .76f, cyan); on.frame(-.085f, .4f, .085f, .64f, cyan);
        on.box(-.004f, .22f, .004f, .82f, .003f, cyan); on.box(-.22f, .505f, .22f, .535f, .003f, cyan);
        for (int e = -1; e <= 1; e += 2) {
            float u0 = e < 0 ? -.84f : .36f, u1 = u0 + .48f;
            on.box(u0, .16f, u1, .84f, .001f, bezel); on.box(u0 + .02f, .2f, u1 - .02f, .8f, .002f, glass);
            float[] col = e < 0 ? cyan : amber;
            float[] len = e < 0 ? new float[]{.34f, .24f, .4f, .16f, .3f} : new float[]{.2f, .38f, .28f, .4f, .12f};
            for (int i = 0; i < 5; i++) on.box(u0 + .05f, .27f + i * .1f, u0 + .05f + len[i], .31f + i * .1f, .003f, col); // Status bars
            on.box(e * .31f - .012f, .44f, e * .31f + .012f, .56f, .003f, green); // A ready lamp either side of the scope
        }
        return k.build();
    }

    /** Places flat pieces on the sloped dash panel. */
    private static final class Panel {
        final Kit k; final float sill, y0, y1, z0, z1;
        Panel(Kit k, float sill, float y0, float y1, float z0, float z1) { this.k = k; this.sill = sill; this.y0 = y0; this.y1 = y1; this.z0 = z0; this.z1 = z1; }
        private float[] at(float u, float v, float lift) {
            // The panel leans back, so "above it" is up and toward the pilot.
            return new float[]{u * sill, y0 + (y1 - y0) * v + lift * .3f, z0 + (z1 - z0) * v + lift};
        }
        void box(float u0, float v0, float u1, float v1, float lift, float[] col) { k.quad(at(u0, v0, lift), at(u1, v0, lift), at(u1, v1, lift), at(u0, v1, lift), col); }
        void frame(float u0, float v0, float u1, float v1, float[] col) {
            float t = .006f, tv = .035f;
            box(u0, v0, u1, v0 + tv, .003f, col); box(u0, v1 - tv, u1, v1, .003f, col); box(u0, v0, u0 + t, v1, .003f, col); box(u1 - t, v0, u1, v1, .003f, col);
        }
    }
}
