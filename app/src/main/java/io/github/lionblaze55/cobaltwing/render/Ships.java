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
        {{0, .1f, 5.7f, .74f}},
        {},
        {{1.15f, .2f, 5.8f, .8f}, {-1.15f, .2f, 5.8f, .8f}},
        {{2, 0, 5.4f, .56f}, {-2, 0, 5.4f, .56f}},
        {},
        {{.9f, .1f, 5.7f, .62f}, {-.9f, .1f, 5.7f, .62f}},
        {},
        {},
        {{0, 0, 2.9f, .46f}},
        {{0, 0, 3.8f, .6f}},
        {{0, 0, 5.3f, .56f}}
    };

    static float[] c(float r, float g, float b) { return new float[]{r, g, b, 0}; }
    static float[] lit(float r, float g, float b) { return new float[]{r, g, b, 1}; }
    /** A cross-section of a body: z, half width, height above and below the center line, center height, squareness (2 is an ellipse). */
    static float[] s(float z, float w, float top, float bottom, float y, float square) { return new float[]{z, w, top, bottom, y, square}; }

    // ---- The parts kit ---------------------------------------------------------------------
    /** Right halves of hull outlines, top to bottom: {x, y} from -1 to 1. A hull's skin is stretched over these. */
    static final float[][] CHINE = {{.3f, 1}, {1, .12f}, {1, -.22f}, {.42f, -1}};   // A sharp-edged fuselage with a dark band at the widest point
    static final float[][] SLAB = {{.62f, 1}, {1, .5f}, {1, -.4f}, {.66f, -1}};     // Armor: a box with its corners cut
    static final float[][] BRICK = {{.74f, 1}, {1, .74f}, {1, -.74f}, {.74f, -1}};  // Machinery housings
    static final float[][] SPEAR = {{.22f, 1}, {1, 0}, {.3f, -1}};                  // The Hollow's knife-edged hulls
    static final float SEAM = .04f;

    static final class Kit {
        private float[] d = new float[7 * 3 * 512], cr = new float[3 * 512]; private int n;
        private float rx, ry, rz; private boolean inward;
        /** Colors for the next skin's end caps. Null uses its paint. Cleared after each skin. */
        float[] frontCap, backCap;
        /** The colors Capital.field uses. */
        float[][] pal;
        /** Which facet of the outline a skin is painting: 0 is the top, counting down the side to the bottom. */
        int facet;
        /** Faces that meet at a sharper angle than this stay an edge. It is the cosine: .64 smooths up to 50 degrees. */
        float crease = .64f;
        private float[] t; private boolean mirrored;

        /** Faces are turned to point away from this spot (or toward it, with inward set). */
        void ref(float x, float y, float z) { rx = x; ry = y; rz = z; }

        /**
         * Until reset(), everything is built in its own frame: its X, Y and Z axes point along ax, ay and az, and its
         * origin sits at (x, y, z).
         */
        void frame(float[] ax, float[] ay, float[] az, float x, float y, float z) {
            t = new float[]{ax[0], ay[0], az[0], x, ax[1], ay[1], az[1], y, ax[2], ay[2], az[2], z};
            float det = ax[0] * (ay[1] * az[2] - ay[2] * az[1]) - ay[0] * (ax[1] * az[2] - ax[2] * az[1]) + az[0] * (ax[1] * ay[2] - ax[2] * ay[1]);
            mirrored = det < 0;
        }
        /** Rolls what follows about the Z axis (degrees, counter-clockwise seen from behind) and moves it. */
        void roll(float deg, float x, float y, float z) {
            float c = (float) Math.cos(Math.toRadians(deg)), s = (float) Math.sin(Math.toRadians(deg));
            frame(new float[]{c, s, 0}, new float[]{-s, c, 0}, new float[]{0, 0, 1}, x, y, z);
        }
        void reset() { t = null; mirrored = false; }

        private void v(float[] p, float[] col) {
            if (n + 7 > d.length) { d = java.util.Arrays.copyOf(d, d.length * 2); cr = java.util.Arrays.copyOf(cr, cr.length * 2); }
            cr[n / 7] = crease;
            if (t == null) { d[n++] = p[0]; d[n++] = p[1]; d[n++] = p[2]; }
            else for (int r = 0; r < 12; r += 4) d[n++] = t[r] * p[0] + t[r + 1] * p[1] + t[r + 2] * p[2] + t[r + 3];
            d[n++] = col[0]; d[n++] = col[1]; d[n++] = col[2]; d[n++] = col[3];
        }

        void tri(float[] a, float[] b, float[] q, float[] col) {
            float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = q[0] - a[0], vy = q[1] - a[1], vz = q[2] - a[2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            if (nx * nx + ny * ny + nz * nz < 1e-12f) return;
            float mx = (a[0] + b[0] + q[0]) / 3 - rx, my = (a[1] + b[1] + q[1]) / 3 - ry, mz = (a[2] + b[2] + q[2]) / 3 - rz;
            boolean flip = (nx * mx + ny * my + nz * mz < 0) != inward;
            if (mirrored) flip = !flip;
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

        /** A solid, rounded skin through cross-sections along Z, centered on x = xo. */
        void body(float xo, float[][] st, int sides, Paint p) { body(xo, st, sides, p, true, true); }
        void body(float xo, float[][] st, int sides, Paint p, boolean capFront, boolean capBack) {
            float[][][] r = new float[st.length][sides][];
            for (int i = 0; i < st.length; i++) for (int k = 0; k < sides; k++) r[i][k] = ring(xo, st[i], k, sides);
            skin(xo, r, st, p, capFront, capBack, -1);
        }

        /**
         * A skin with edges: the same outline at every cross-section, stretched to fit. half is the right side of the
         * outline from top to bottom (see CHINE and the others); sections are {z, half width, height above, height below,
         * center y}. Its long edges stay sharp, and it is smooth along its length.
         */
        void shell(float xo, float[][] half, float[][] st, Paint p) { shell(xo, half, st, p, true, true); }
        void shell(float xo, float[][] half, float[][] st, Paint p, boolean capFront, boolean capBack) {
            int m = half.length, sides = m * 2;
            float[][][] r = new float[st.length][sides][];
            for (int i = 0; i < st.length; i++) for (int k = 0; k < sides; k++) {
                float[] h = half[k < m ? k : sides - 1 - k]; float[] q = st[i];
                r[i][k] = new float[]{xo + (k < m ? 1 : -1) * h[0] * q[1], q[4] + (h[1] > 0 ? q[2] : q[3]) * h[1], q[0]};
            }
            float keep = crease; crease = .93f;
            skin(xo, r, st, p, capFront, capBack, m);
            crease = keep;
        }

        private void skin(float xo, float[][][] r, float[][] st, Paint p, boolean capFront, boolean capBack, int m) {
            int sides = r[0].length;
            for (int i = 0; i + 1 < st.length; i++) {
                float[] a = st[i], b = st[i + 1];
                ref(xo, (a[4] + (a[2] - a[3]) / 2 + b[4] + (b[2] - b[3]) / 2) / 2, (a[0] + b[0]) / 2);
                for (int k = 0; k < sides; k++) {
                    int o = (k + 1) % sides;
                    facet = m < 0 ? k : k == sides - 1 ? 0 : k < m ? k + 1 : sides - 1 - k;
                    float[] q0 = r[i][k], q1 = r[i + 1][k], q2 = r[i + 1][o], q3 = r[i][o];
                    quad(q0, q1, q2, q3, p.at((q0[0] + q1[0] + q2[0] + q3[0]) / 4, (q0[1] + q1[1] + q2[1] + q3[1]) / 4, (q0[2] + q1[2] + q2[2] + q3[2]) / 4));
                }
            }
            float keep = crease; crease = .95f; // An end is always a flat face.
            for (int end = 0; end < 2; end++) {
                if (end == 0 ? !capFront : !capBack) continue;
                float[] e = st[end == 0 ? 0 : st.length - 1], mid = {xo, e[4] + (e[2] - e[3]) / 2, e[0]};
                float[] col = end == 0 ? frontCap : backCap;
                facet = -1;
                if (col == null) col = p.at(mid[0], mid[1], mid[2]);
                ref(xo, mid[1], e[0] + (end == 0 ? 1 : -1));
                float[][] q = r[end == 0 ? 0 : st.length - 1];
                for (int k = 0; k < sides; k++) tri(mid, q[k], q[(k + 1) % sides], col);
            }
            crease = keep;
            frontCap = backCap = null;
        }

        void tube(float x, float y, float z0, float z1, float r0, float r1, int sides, final float[] col) {
            body(x, new float[][]{s(z0, r0, r0, r0, y, 2), s(z1, r1, r1, r1, y, 2)}, sides, (px, py, pz) -> col);
        }

        /**
         * A ring around a line along Z through (x, y): an outer skin from radius a0 at z0 to a1 at z1, a hole of radius
         * hole through it, and a rim at each end.
         */
        void hoop(float x, float y, float z0, float z1, float a0, float a1, float hole, int sides, float[] outer, float[] inner, float[] rim) {
            for (int k = 0; k < sides; k++) {
                double t0 = k * 2 * Math.PI / sides, t1 = (k + 1) * 2 * Math.PI / sides;
                float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
                float[] of0 = {x + c0 * a0, y + s0 * a0, z0}, of1 = {x + c1 * a0, y + s1 * a0, z0}, ob0 = {x + c0 * a1, y + s0 * a1, z1}, ob1 = {x + c1 * a1, y + s1 * a1, z1};
                float[] if0 = {x + c0 * hole, y + s0 * hole, z0}, if1 = {x + c1 * hole, y + s1 * hole, z0}, ib0 = {x + c0 * hole, y + s0 * hole, z1}, ib1 = {x + c1 * hole, y + s1 * hole, z1};
                ref(x, y, (z0 + z1) / 2); quad(of0, of1, ob1, ob0, outer);
                inward = true; quad(if0, if1, ib1, ib0, inner); inward = false;
                float keep = crease; crease = .95f;
                ref(x, y, z0 + 9); quad(of0, of1, if1, if0, rim);
                ref(x, y, z1 - 9); quad(ob0, ob1, ib1, ib0, rim);
                crease = keep;
            }
        }

        /**
         * A wing, fin or claw through any number of sections from root to tip: {x, y, z of the leading edge, z of the
         * trailing edge, half thickness}. It has a rounded front and a sharp back edge, and can bend at each section.
         * cols colors each piece between two sections; lead, if not null, colors a strip along the front edge.
         */
        void blade(float[][] sec, float[][] cols, float[] lead, boolean mirror) {
            int m = sec.length;
            for (int side = 1; side >= (mirror ? -1 : 1); side -= 2) {
                float[][][] st = new float[m][8][];
                float pux = 0, puy = 0;
                for (int i = 0; i < m; i++) {
                    float[] a = sec[Math.max(0, i - 1)], b = sec[Math.min(m - 1, i + 1)], q = sec[i];
                    float sx = b[0] - a[0], sy = b[1] - a[1], sl = (float) Math.sqrt(sx * sx + sy * sy);
                    float ux = -sy / sl, uy = sx / sl, z0 = q[2], z1 = q[3], th = q[4], ch = z1 - z0; // Thickness is at right angles to the span.
                    if (i > 0 && ux * pux + uy * puy < 0) { ux = -ux; uy = -uy; } // A tip that curls back must not turn the blade inside out.
                    pux = ux; puy = uy;
                    float edge = Math.min(ch * .3f, .26f); // The lit strip is the same width from root to tip.
                    float[][] prof = {{z0, 0}, {z0 + edge, th * .5f}, {z0 + ch * .3f, th}, {z0 + ch * .64f, th * .8f}, {z1, 0}, {z0 + ch * .64f, -th * .8f}, {z0 + ch * .3f, -th}, {z0 + edge, -th * .5f}};
                    for (int k = 0; k < 8; k++) st[i][k] = new float[]{side * (q[0] + ux * prof[k][1]), q[1] + uy * prof[k][1], prof[k][0]};
                }
                for (int i = 0; i + 1 < m; i++) {
                    float[] mid = middle(st[i], st[i + 1]);
                    ref(mid[0], mid[1], mid[2]);
                    float[] main = cols[Math.min(i, cols.length - 1)];
                    for (int k = 0; k < 8; k++) {
                        int o = (k + 1) % 8;
                        quad(st[i][k], st[i][o], st[i + 1][o], st[i + 1][k], (k == 0 || k == 7) && lead != null ? lead : main);
                    }
                    if (i == 0) cap(st[0], main);
                    if (i == m - 2) cap(st[i + 1], main);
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
        /** Closes a blade's end. The reference spot is still the middle of the piece next to it. */
        private void cap(float[][] q, float[] col) {
            float[] m = middle(q, null);
            for (int k = 0; k < q.length; k++) tri(m, q[k], q[(k + 1) % q.length], col);
        }

        /**
         * A flat plate cut to an outline of {x, z} corners, lying between heights y0 and y1. Its top face is drawn in by
         * bevel, which slopes the sides. The outline can be any shape whose whole edge can be seen from its middle.
         */
        void plate(float[][] o, float y0, float y1, float bevel, float[] side, float[] top, float[] bottom) {
            float cx = 0, cz = 0, rad = 0;
            for (float[] q : o) { cx += q[0] / o.length; cz += q[1] / o.length; }
            for (float[] q : o) rad += (float) Math.sqrt((q[0] - cx) * (q[0] - cx) + (q[1] - cz) * (q[1] - cz)) / o.length;
            float f = 1 - bevel / rad, keep = crease; crease = .95f;
            float[] mb = {cx, y0, cz}, mt = {cx, y1, cz};
            for (int i = 0; i < o.length; i++) {
                float[] a = o[i], b = o[(i + 1) % o.length];
                float[] a0 = {a[0], y0, a[1]}, b0 = {b[0], y0, b[1]}, a1 = {cx + (a[0] - cx) * f, y1, cz + (a[1] - cz) * f}, b1 = {cx + (b[0] - cx) * f, y1, cz + (b[1] - cz) * f};
                ref(cx, (y0 + y1) / 2, cz); quad(a0, b0, b1, a1, side);
                ref(cx, y0 - 9, cz); tri(mt, a1, b1, top);
                ref(cx, y1 + 9, cz); tri(mb, a0, b0, bottom);
            }
            crease = keep;
        }

        void box(float cx, float cy, float cz, float hx, float hy, float hz, float[] col) {
            ref(cx, cy, cz);
            float[][] q = new float[8][];
            for (int i = 0; i < 8; i++) q[i] = new float[]{cx + ((i & 1) == 0 ? -hx : hx), cy + ((i & 2) == 0 ? -hy : hy), cz + ((i & 4) == 0 ? -hz : hz)};
            int[][] f = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
            for (int[] g : f) quad(q[g[0]], q[g[1]], q[g[2]], q[g[3]], col);
        }

        /** A block standing on a surface: no underside, and a top drawn in by bevel. */
        void block(float x0, float x1, float z0, float z1, float y0, float y1, float bevel, float[] col) {
            float b = Math.min(bevel, Math.min(x1 - x0, z1 - z0) * .4f), keep = crease; crease = .95f;
            float[][] lo = {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}}, hi = {{x0 + b, y1, z0 + b}, {x1 - b, y1, z0 + b}, {x1 - b, y1, z1 - b}, {x0 + b, y1, z1 - b}};
            ref((x0 + x1) / 2, y0, (z0 + z1) / 2);
            for (int i = 0; i < 4; i++) { int o = (i + 1) % 4; quad(lo[i], lo[o], hi[o], hi[i], col); }
            quad(hi[0], hi[1], hi[2], hi[3], col);
            crease = keep;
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

        /** A gun barrel along Z from its muzzle to its breech, with a brake at the muzzle, a sleeve at the breech and a lit bore. */
        void gun(float x, float y, float muzzle, float breech, float r, float[] metal, float[] sleeve, float[] glow) {
            float len = breech - muzzle;
            tube(x, y, muzzle + r * 2, breech, r, r * 1.15f, 8, metal);
            frontCap = glow;
            tube(x, y, muzzle, muzzle + r * 4.5f, r * 1.7f, r * 1.7f, 8, metal);
            tube(x, y, muzzle + r * 7, muzzle + r * 9, r * 1.5f, r * 1.5f, 8, metal);
            tube(x, y, breech - len * .36f, breech, r * 2.1f, r * 2.4f, 8, sleeve);
        }

        /** Raised bands around a round part, n of them between z0 and z1. */
        void bands(float x, float y, float z0, float z1, float r, int count, float[] col) {
            for (int i = 0; i < count; i++) { float z = count == 1 ? z0 : z0 + (z1 - z0) * i / (count - 1); tube(x, y, z - .05f, z + .05f, r, r, 14, col); }
        }

        /** Slats across X on a surface facing up (or down, with dir -1): count of them from z0 to z1. */
        void vents(float x, float y, float z0, float z1, float halfWidth, int count, int dir, float[] col) {
            for (int i = 0; i < count; i++) { float z = z0 + (z1 - z0) * (i + .5f) / count; box(x, y, z, halfWidth, .025f, (z1 - z0) / count * .28f, col); }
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
         * less than the crease angle it was built with; anything sharper stays an edge.
         */
        Gfx.Mesh build() { float[] out = faces(); return new Gfx.Mesh(out, out.length, GL_TRIANGLES); }
        /** The same, without handing it to the graphics driver, so it can be done on any thread. */
        float[] faces() {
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
                    if (unit[i * 3] * unit[j * 3] + unit[i * 3 + 1] * unit[j * 3 + 1] + unit[i * 3 + 2] * unit[j * 3 + 2] < Math.max(cr[i], cr[j])) continue;
                    nx += area[j * 3]; ny += area[j * 3 + 1]; nz += area[j * 3 + 2];
                }
                float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                int o = i * 10, s = i * 7;
                out[o] = d[s]; out[o + 1] = d[s + 1]; out[o + 2] = d[s + 2];
                out[o + 3] = nx / l; out[o + 4] = ny / l; out[o + 5] = nz / l;
                out[o + 6] = d[s + 3]; out[o + 7] = d[s + 4]; out[o + 8] = d[s + 5]; out[o + 9] = d[s + 6];
            }
            return out;
        }
    }

    /** Adds a thin band of cross-sections at each z, so a seam can be painted there. */
    static float[][] seams(float[][] st, float... at) {
        ArrayList<float[]> out = new ArrayList<>();
        for (float[] q : st) { boolean near = false; for (float z : at) near |= Math.abs(q[0] - z) < SEAM * 2; if (!near) out.add(q); }
        for (float z : at) for (int e = -1; e <= 1; e += 2) {
            float zz = z + e * SEAM;
            if (zz <= st[0][0] || zz >= st[st.length - 1][0]) continue;
            int i = 0; while (st[i + 1][0] < zz) i++;
            float[] a = st[i], b = st[i + 1], q = new float[a.length]; float f = (zz - a[0]) / (b[0] - a[0]);
            for (int k = 0; k < q.length; k++) q[k] = a[k] + (b[k] - a[k]) * f;
            out.add(q);
        }
        out.sort((a, b) -> Float.compare(a[0], b[0]));
        return out.toArray(new float[0][]);
    }
    static boolean on(float z, float... at) { for (float a : at) if (Math.abs(z - a) < SEAM) return true; return false; }
    /** A cross-section for shell(): z, half width, height above and below the center line, center height. */
    static float[] h(float z, float w, float top, float bottom, float y) { return new float[]{z, w, top, bottom, y}; }
    /** A section of a blade: x, y, z of the leading and trailing edge, half thickness. */
    static float[] b(float x, float y, float lead, float trail, float thick) { return new float[]{x, y, lead, trail, thick}; }

    // ---- The ships -------------------------------------------------------------------------
    /** The colors a ship is built from. */
    private static final class Pal {
        final float[] W, S, D, M, P, G, H, A, E, GLASS;
        Pal(boolean hollow, boolean red, Data.PaintJob job) {
            W = hollow ? c(.25f, .235f, .29f) : job.hull != null ? c(job.hull[0], job.hull[1], job.hull[2]) : c(.80f, .83f, .88f);  // Hull
            S = hollow ? c(.13f, .125f, .16f) : job.hull != null ? c(job.hull[0] * .5f, job.hull[1] * .5f, job.hull[2] * .52f) : c(.40f, .44f, .51f); // Shadowed panels and bellies
            D = hollow ? c(.05f, .05f, .065f) : c(.10f, .11f, .14f); // Machinery and seams
            M = hollow ? c(.34f, .13f, .16f) : c(.22f, .24f, .29f);  // Housings; on the Hollow, blood-red armor
            P = job.trim != null ? c(job.trim[0], job.trim[1], job.trim[2]) : red ? c(.80f, .10f, .08f) : c(.05f, .25f, .88f); // Paint
            G = red ? lit(1.5f, .20f, .07f) : lit(.30f, .85f, 1.5f); // Lamps and engine glow
            H = c(.34f, .25f, .2f);                                   // Metal that has been hot
            A = c(.92f, .56f, .1f);                                   // Warning marks
            E = new float[]{1.25f, .10f, .04f, .75f};                 // The Hollow's glowing edges
            GLASS = hollow ? lit(1.4f, .22f, .08f) : new float[]{.05f, .10f, .17f, .2f};
        }
    }

    /**
     * Cobalt Squadron's ships are sharp-edged pale armor over dark machinery, with team paint (blue, or red for the red
     * team), and engines, guns and intakes that are things of their own. The Hollow's are dark blades with glowing
     * edges. None of them is shaped like an airplane.
     */
    public static Gfx.Mesh build(int shape, int team, Data.PaintJob job) {
        Kit k = new Kit();
        Pal c = new Pal(shape >= 8, team == 1, job);
        switch (shape) {
            case 2: bulwark(k, c); break;
            case 3: talon(k, c); break;
            case 5: broadside(k, c); break;
            case 8: drone(k, c); break;
            case 9: raider(k, c); break;
            case 10: hunter(k, c); break;
            default: shape = 0; dart(k, c);
        }
        for (float[] e : NOZZLES[shape]) k.nozzle(e[0], e[1], e[2], e[3], c.D, c.G);
        return k.build();
    }

    /** A glazed canopy with frames across it at the given places and one along the top. */
    private static void canopy(Kit k, Pal c, float[][] st, float... frames) {
        final float[] glass = c.GLASS, frame = c.D;
        k.body(0, seams(st, frames), 12, (x, y, z) -> on(z, frames) || k.facet == 2 ? frame : glass);
    }

    /** A blade with a dark line across its first piece, part of the way along. */
    private static void lined(Kit k, float[][] sec, float[][] cols, float[] lead, boolean mirror, float at, float[] line) {
        float[] a = sec[0], b = sec[1];
        float len = (float) Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1])), e = .035f / len;
        float[][] out = new float[sec.length + 2][], oc = new float[cols.length + 2][];
        out[0] = a;
        for (int i = 0; i < 2; i++) { float f = at + (i == 0 ? -e : e); float[] q = new float[5]; for (int j = 0; j < 5; j++) q[j] = a[j] + (b[j] - a[j]) * f; out[1 + i] = q; }
        System.arraycopy(sec, 1, out, 3, sec.length - 1);
        oc[0] = cols[0]; oc[1] = line; oc[2] = cols[0];
        System.arraycopy(cols, 1, oc, 3, cols.length - 1);
        k.blade(out, oc, lead, mirror);
    }

    /** A missile on its rail, nose at z0. */
    private static void missile(Kit k, Pal c, float x, float y, final float z0, float rail) {
        final float[] P = c.P, W = c.W, D = c.D;
        k.body(x, new float[][]{s(z0, .03f, .03f, .03f, y, 2), s(z0 + .7f, .2f, .2f, .2f, y, 2), s(z0 + 1, .22f, .22f, .22f, y, 2), s(z0 + 2.6f, .22f, .22f, .22f, y, 2), s(z0 + 3.1f, .22f, .22f, .22f, y, 2), s(z0 + 3.3f, .13f, .13f, .13f, y, 2)},
            8, (px, py, pz) -> pz < z0 + 1 ? P : pz > z0 + 2.6f ? D : W);
        for (int i = 0; i < 4; i++) { k.roll(45 + i * 90, x, y, 0); k.blade(new float[][]{b(.2f, 0, z0 + 2.5f, z0 + 3.2f, .02f), b(.46f, 0, z0 + 2.9f, z0 + 3.25f, .01f)}, new float[][]{D}, null, false); }
        k.reset();
        if (rail != 0) k.box(x, y + rail * .3f, z0 + 1.7f, .05f, .12f, .7f, c.M);
    }

    /** DART: a needle of a cockpit in front of one great engine, with three fins. Shaped like the thing it is named for. */
    private static void dart(Kit k, Pal c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, P = c.P, G = c.G, H = c.H;
        k.shell(0, CHINE, seams(new float[][]{h(-9.4f, .03f, .025f, .025f, 0), h(-7.6f, .2f, .15f, .12f, 0), h(-6, .36f, .25f, .2f, 0), h(-4.2f, .56f, .37f, .3f, .02f), h(-2.4f, .7f, .47f, .38f, .05f), h(-1, .6f, .45f, .4f, .08f), h(.4f, .42f, .4f, .4f, .1f)}, -6, -2.3f),
            (x, y, z) -> on(z, -6, -2.3f) ? D : z < -7.6f ? P : k.facet == 2 ? (z > -5 && z < -2.3f ? G : D) : k.facet >= 3 ? S : z > -2.3f ? M : W);
        canopy(k, c, new float[][]{s(-5.4f, .05f, .04f, .04f, .26f, 2), s(-4.5f, .3f, .27f, .2f, .33f, 2), s(-3.3f, .41f, .42f, .25f, .43f, 2), s(-2.3f, .41f, .42f, .25f, .5f, 2), s(-1.4f, .27f, .22f, .2f, .54f, 2), s(-.9f, .05f, .04f, .04f, .52f, 2)}, -3.9f, -2.7f);
        // The engine: air goes in through a ring around the fuselage.
        k.hoop(0, .1f, -1.1f, .7f, 1.02f, 1.12f, .88f, 18, W, D, P);
        k.frontCap = D;
        k.body(0, seams(new float[][]{s(-.2f, .7f, .7f, .7f, .1f, 2), s(.7f, 1.1f, 1.1f, 1.1f, .1f, 2), s(2.6f, 1.1f, 1.1f, 1.1f, .1f, 2), s(3.4f, 1.04f, 1.04f, 1.04f, .1f, 2), s(4.3f, .9f, .9f, .9f, .1f, 2), s(5, .74f, .74f, .74f, .1f, 2)}, 1.5f, 3.4f),
            16, (x, y, z) -> on(z, 1.5f, 3.4f) ? D : z > 3.4f ? H : z > 2.5f && z < 3.1f ? P : y < -.25f ? S : W);
        k.bands(0, .1f, 3.8f, 4.4f, 1.0f, 1, D); k.bands(0, .1f, 4.45f, 4.45f, .9f, 1, D);
        for (int i = 0; i < 3; i++) { double a = Math.toRadians(90 + i * 120); float co = (float) Math.cos(a), si = (float) Math.sin(a); k.bar(new float[]{co * .3f, .1f + si * .3f, -.5f}, new float[]{co * .93f, .1f + si * .93f, -.5f}, .05f, D); }
        // A spine from the cockpit over the engine to the fin.
        k.shell(0, BRICK, new float[][]{h(-1.7f, .1f, .06f, .1f, .56f), h(-.9f, .2f, .16f, .3f, 1.02f), h(1.2f, .22f, .14f, .2f, 1.2f), h(2.6f, .14f, .08f, .1f, 1.16f)}, (x, y, z) -> k.facet == 0 ? W : M);
        k.vents(0, 1.35f, -.6f, .9f, .13f, 4, 1, D);
        // Three fins: one up, two down and out, with a gun on each.
        lined(k, new float[][]{b(0, 1.12f, 1.6f, 4.9f, .13f), b(0, 2.5f, 3.4f, 5.9f, .07f), b(0, 3.6f, 5, 6.6f, .03f)}, new float[][]{W, P}, null, false, .5f, D);
        lined(k, new float[][]{b(.9f, -.32f, .9f, 4.8f, .17f), b(3.5f, -1.45f, 3.3f, 5.8f, .09f), b(4.2f, -3, 5, 6.7f, .03f)}, new float[][]{W, P}, G, true, .45f, D);
        for (int e = -1; e <= 1; e += 2) {
            k.shell(e * 2.2f, BRICK, new float[][]{h(1.0f, .12f, .12f, .12f, -1.08f), h(1.6f, .25f, .22f, .22f, -1.1f), h(3.7f, .25f, .22f, .22f, -1.1f), h(4.3f, .13f, .1f, .1f, -1.1f)}, (x, y, z) -> k.facet == 0 ? M : D);
            k.gun(e * 2.2f, -1.1f, -3.6f, 1.5f, .075f, D, M, G);
        }
        k.body(0, new float[][]{s(-7.2f, .03f, .03f, .03f, -.2f, 2), s(-6.7f, .16f, .05f, .12f, -.16f, 2), s(-6, .03f, .03f, .03f, -.2f, 2)}, 8, (x, y, z) -> D); // A sensor under the nose
    }

    /** TALON: a cockpit pod set back between two long booms. Each boom has a missile launcher at the front and an engine at the back. The wings sweep forward. */
    private static void talon(Kit k, Pal c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, P = c.P, G = c.G, H = c.H;
        k.shell(0, CHINE, seams(new float[][]{h(-5.9f, .05f, .04f, .04f, 0), h(-4.9f, .28f, .2f, .16f, 0), h(-3.4f, .55f, .4f, .3f, .02f), h(-1.2f, .78f, .56f, .42f, .05f), h(1.2f, .8f, .58f, .46f, .06f), h(3, .6f, .44f, .38f, .06f), h(4.3f, .22f, .18f, .18f, .06f)}, -3.4f, 1.2f),
            (x, y, z) -> on(z, -3.4f, 1.2f) ? D : z < -4.9f ? P : k.facet == 2 ? (z > -3.4f && z < 1.2f ? G : D) : k.facet >= 3 ? S : z > 1.2f ? M : W);
        canopy(k, c, new float[][]{s(-4.5f, .05f, .04f, .04f, .3f, 2), s(-3.5f, .34f, .28f, .2f, .4f, 2), s(-2.2f, .44f, .42f, .25f, .52f, 2), s(-1, .44f, .4f, .25f, .58f, 2), s(-.1f, .28f, .2f, .2f, .6f, 2), s(.5f, .05f, .04f, .04f, .58f, 2)}, -2.9f, -1.6f);
        k.vents(0, .66f, 1.5f, 2.9f, .2f, 4, 1, D);
        k.bar(new float[]{0, .6f, 3.2f}, new float[]{0, 1.5f, 3.9f}, .03f, D); // Aerial
        // The plates that join the pod to the booms.
        float[][] shoulder = {{.5f, -1.5f}, {1.75f, -.9f}, {1.75f, 3.3f}, {.45f, 3.7f}};
        for (int e = -1; e <= 1; e += 2) { k.frame(new float[]{e, 0, 0}, new float[]{0, 1, 0}, new float[]{0, 0, 1}, 0, 0, 0); k.plate(shoulder, -.16f, .14f, .1f, M, W, S); }
        k.reset();
        for (int e = -1; e <= 1; e += 2) {
            final float bx = e * 2;
            // Launcher: four missiles look out of the front.
            k.frontCap = D;
            k.shell(bx, BRICK, seams(new float[][]{h(-6.7f, .42f, .42f, .42f, -.04f), h(-3.9f, .44f, .44f, .44f, -.04f), h(-3.3f, .26f, .28f, .28f, -.04f)}, -5.9f), (x, y, z) -> on(z, -5.9f) ? D : z < -5.9f ? P : k.facet == 0 ? W : k.facet == 4 ? S : M);
            for (int i = 0; i < 4; i++) k.tube(bx + (i % 2 == 0 ? -.19f : .19f), -.04f + (i < 2 ? .19f : -.19f), -6.95f, -6.68f, .02f, .13f, 8, P);
            k.tube(bx, -.04f, -3.4f, .4f, .2f, .24f, 8, D); // The beam
            k.box(bx, .2f, -1.6f, .09f, .06f, 1.5f, W);
            // Engine: an open intake, a painted band and a hot end.
            k.hoop(bx, 0, -.1f, .9f, .6f, .7f, .5f, 14, W, D, P);
            k.frontCap = D;
            k.body(bx, seams(new float[][]{s(.4f, .5f, .5f, .5f, 0, 2), s(1, .7f, .7f, .7f, 0, 2), s(3.3f, .7f, .7f, .7f, 0, 2), s(4.2f, .62f, .62f, .62f, 0, 2), s(4.8f, .56f, .56f, .56f, 0, 2)}, 3.3f),
                14, (x, y, z) -> on(z, 3.3f) ? D : z > 3.3f ? H : z > 2.2f && z < 2.8f ? P : y < -.2f ? S : W);
            k.bands(bx, 0, 3.75f, 4.3f, .68f, 1, D);
            k.vents(bx, .7f, 1.2f, 2, .16f, 3, 1, D);
        }
        // Wings sweep forward from the engines, tips turned down, with a missile on each tip and one underneath.
        lined(k, new float[][]{b(2.55f, 0, 1.1f, 4.5f, .16f), b(4.6f, -.12f, -.5f, 2.5f, .1f), b(6.3f, -.25f, -1.9f, .1f, .04f)}, new float[][]{W, P}, G, true, .5f, D);
        k.blade(new float[][]{b(6.3f, -.25f, -1.7f, .1f, .04f), b(6.7f, -1.4f, -.9f, .5f, .02f)}, new float[][]{P}, G, true);
        k.blade(new float[][]{b(2.2f, .58f, 2.5f, 4.8f, .09f), b(3.15f, 2.3f, 4.1f, 5.4f, .03f)}, new float[][]{P, W}, null, true);
        for (int e = -1; e <= 1; e += 2) { missile(k, c, e * 6.3f, .02f, -2.7f, 0); missile(k, c, e * 4, -.62f, -1, 1); k.gun(e * 1.3f, -.5f, -4.2f, -.4f, .075f, D, M, G); k.box(e * 1.3f, -.34f, .3f, .2f, .17f, .9f, M); }
    }

    /** BROADSIDE: a broad armored wedge under bent wings. Each wing carries two heavy cannons, one above the other, at the bend. */
    private static void broadside(Kit k, Pal c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, P = c.P, G = c.G, H = c.H, A = c.A;
        k.shell(0, SLAB, seams(new float[][]{h(-6.1f, .55f, .1f, .12f, 0), h(-5.3f, .85f, .3f, .26f, 0), h(-3.6f, 1.2f, .52f, .4f, .02f), h(-1, 1.6f, .74f, .52f, .06f), h(1.6f, 1.74f, .8f, .56f, .08f), h(3.7f, 1.6f, .76f, .56f, .08f), h(4.9f, 1.25f, .58f, .5f, .08f)}, -3.6f, -1, 1.6f),
            (x, y, z) -> on(z, -3.6f, -1, 1.6f) ? D : z < -5.3f ? P : k.facet == 2 ? D : k.facet >= 3 ? S : z > 1.6f && z < 2.4f ? P : W);
        canopy(k, c, new float[][]{s(-5, .1f, .04f, .04f, .24f, 3), s(-4.3f, .5f, .22f, .2f, .34f, 3), s(-3.2f, .62f, .32f, .2f, .5f, 3), s(-2.2f, .6f, .3f, .2f, .62f, 3), s(-1.6f, .3f, .1f, .1f, .7f, 3)}, -3.8f, -2.7f);
        // An armored spine with an intake at the front and slats along the top.
        k.frontCap = D;
        k.shell(0, BRICK, seams(new float[][]{h(-1.2f, .62f, .26f, .3f, .92f), h(3, .66f, .3f, .3f, .98f), h(4.4f, .36f, .12f, .2f, .86f)}, -.9f), (x, y, z) -> z < -.9f ? A : on(z, -.9f) ? D : k.facet == 0 ? W : M);
        k.vents(0, 1.3f, -.4f, 2.8f, .4f, 7, 1, D);
        k.bar(new float[]{.5f, 1.2f, 3.4f}, new float[]{.5f, 2.3f, 4.1f}, .03f, D);
        // Wings rise to a bend, then drop to the tips.
        lined(k, new float[][]{b(1.5f, .3f, -.9f, 3.9f, .2f), b(3.5f, 1.3f, -.3f, 3.7f, .17f), b(5.3f, .1f, 1, 3.8f, .09f), b(6.4f, -.75f, 2, 4, .04f)}, new float[][]{W, W, P}, G, true, .5f, D);
        for (int e = -1; e <= 1; e += 2) {
            final float gx = e * 3.5f, gy = 1.3f;
            k.frontCap = D;
            k.shell(gx, BRICK, seams(new float[][]{h(-1.8f, .34f, .56f, .56f, gy), h(-1.1f, .46f, .7f, .7f, gy), h(2.5f, .46f, .7f, .7f, gy), h(3.4f, .28f, .4f, .4f, gy)}, -.3f, 1.9f), (x, y, z) -> on(z, -.3f, 1.9f) ? D : z > -.3f && z < .5f ? P : k.facet == 0 || k.facet == 4 ? M : S);
            k.gun(gx, gy + .34f, -5.8f, -1.4f, .11f, D, M, G); k.gun(gx, gy - .34f, -5.8f, -1.4f, .11f, D, M, G);
            k.box(gx, gy, -3.2f, .05f, .34f, .12f, D); // A brace between the barrels
            k.backCap = G; k.tube(gx, gy, 3.3f, 3.5f, .2f, .2f, 8, D); // Spent heat glows out of the back
            // Engines sit in housings either side of the tail.
            k.shell(e * .9f, BRICK, new float[][]{h(2.6f, .5f, .5f, .5f, .1f), h(3.4f, .74f, .7f, .66f, .1f), h(5.1f, .72f, .68f, .64f, .1f)}, (x, y, z) -> k.facet == 0 ? M : z > 4.4f ? H : D);
        }
        k.blade(new float[][]{b(0, -.5f, 1.2f, 4.6f, .12f), b(0, -1.9f, 3.3f, 5.1f, .04f)}, new float[][]{P}, null, false); // Keel
        k.box(0, -.52f, -2.6f, .5f, .08f, .9f, D); // Sensor tray under the nose
    }

    /** BULWARK: three overlapping shells of armor, a slit to see through, and a shield emitter ring held out ahead on each side. */
    private static void bulwark(Kit k, Pal c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, P = c.P, G = c.G, H = c.H, A = c.A;
        final Paint armor = (x, y, z) -> k.facet == 2 ? M : k.facet >= 3 ? S : W;
        k.frontCap = M;
        k.shell(0, SLAB, seams(new float[][]{h(-5.9f, 1, .34f, .4f, 0), h(-5, 1.4f, .62f, .6f, .02f), h(-2.6f, 1.78f, .86f, .74f, .06f)}, -5), (x, y, z) -> on(z, -5) ? D : z < -5 ? P : armor.at(x, y, z));
        k.frontCap = D;
        k.shell(0, SLAB, seams(new float[][]{h(-2.9f, 1.95f, 1, .82f, .08f), h(1.8f, 2.2f, 1.14f, .92f, .12f)}, .7f, 1.4f), (x, y, z) -> on(z, .7f, 1.4f) ? D : z > .7f && z < 1.4f && k.facet < 2 ? P : armor.at(x, y, z));
        k.frontCap = D;
        k.shell(0, SLAB, new float[][]{h(1.5f, 2.36f, 1.26f, .98f, .14f), h(4, 2.36f, 1.24f, .98f, .14f), h(5.1f, 1.9f, .95f, .8f, .14f)}, (x, y, z) -> k.facet == 0 ? S : armor.at(x, y, z));
        // The slit: glass behind thick bars.
        k.body(0, new float[][]{s(-5.3f, .6f, .1f, .1f, .5f, 4), s(-4.7f, 1.02f, .2f, .15f, .66f, 4), s(-3.7f, 1.1f, .22f, .15f, .84f, 4), s(-3.2f, .7f, .08f, .1f, .92f, 4)}, 12, (x, y, z) -> c.GLASS);
        for (int i = -2; i <= 2; i++) k.bar(new float[]{i * .42f, .6f, -5.25f}, new float[]{i * .46f, 1.05f, -3.3f}, .055f, M);
        // A hatch, slats over the engines and an aerial.
        k.box(0, 1.24f, -1.2f, .5f, .05f, .5f, M); k.box(0, 1.3f, -1.2f, .32f, .04f, .32f, D);
        for (int e = -1; e <= 1; e += 2) k.vents(e * 1.1f, 1.42f, 2, 3.8f, .6f, 6, 1, D);
        k.bar(new float[]{-1.5f, 1.3f, .6f}, new float[]{-1.5f, 2.6f, 1.2f}, .035f, D);
        for (int e = -1; e <= 1; e += 2) { k.gun(e * .95f, -.52f, -6.7f, -3.6f, .1f, D, M, G); k.box(e * .95f, -.56f, -3.2f, .3f, .2f, .8f, M); } // Two cannons under the prow
        k.blade(new float[][]{b(2.1f, .05f, -.9f, 1.7f, .3f), b(3.75f, .05f, -.5f, 1.3f, .26f)}, new float[][]{W}, null, true);
        for (int e = -1; e <= 1; e += 2) {
            final float ax = e * 3.75f;
            // Skirt armor down each side.
            k.frame(new float[]{0, 1, 0}, new float[]{e, 0, 0}, new float[]{0, 0, 1}, e * 2.3f, 0, 0);
            k.plate(new float[][]{{-.95f, -2.2f}, {.5f, -2.6f}, {.5f, 3.9f}, {-.6f, 4.4f}}, 0, .16f, .08f, M, W, S);
            k.reset();
            for (int i = 0; i < 3; i++) k.box(e * 2.48f, -.6f, -1.4f + i * .42f, .02f, .2f, .1f, A);
            // The emitter arm: a stub out from the hull, a boom forward, and the ring.
            k.frontCap = D; k.backCap = G;
            k.shell(ax, BRICK, seams(new float[][]{h(-2.5f, .3f, .3f, .3f, .05f), h(-.6f, .36f, .36f, .36f, .05f), h(1.5f, .36f, .36f, .36f, .05f), h(2, .22f, .22f, .22f, .05f)}, -1.6f, -.9f), (x, y, z) -> on(z, -1.6f, -.9f) ? D : z > -1.6f && z < -.9f ? P : k.facet == 0 ? W : M);
            k.hoop(ax, .05f, -3.9f, -2.5f, .96f, 1.04f, .72f, 16, W, new float[]{G[0] * .6f, G[1] * .6f, G[2] * .6f, .7f}, P);
            k.bands(ax, .05f, -3.2f, -3.2f, 1.06f, 1, P);
            for (int i = 0; i < 4; i++) { double a = Math.toRadians(45 + i * 90); float co = (float) Math.cos(a), si = (float) Math.sin(a); k.bar(new float[]{ax + co * .2f, .05f + si * .2f, -2.7f}, new float[]{ax + co * .76f, .05f + si * .76f, -2.7f}, .04f, D); }
            k.light(ax, .05f, -2.9f, .2f, G);
            // Tail fins, up and down.
            k.blade(new float[][]{b(e * 2.25f, .6f, 2.3f, 4.9f, .14f), b(e * 3, 2.2f, 3.8f, 5.4f, .05f)}, new float[][]{P, W}, null, false);
            k.blade(new float[][]{b(e * 2.25f, -.4f, 2.7f, 4.9f, .12f), b(e * 2.8f, -1.6f, 4, 5.3f, .04f)}, new float[][]{M}, null, false);
            k.tube(e * 1.15f, .2f, 4.5f, 5.3f, .95f, .9f, 14, D); k.bands(e * 1.15f, .2f, 4.75f, 5.1f, .98f, 2, H);
        }
    }

    /** DRONE: an eye in a faceted shell, gripped by three curved claws that close in ahead of it. */
    private static void drone(Kit k, Pal c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, E = c.E;
        k.crease = .93f;
        k.frontCap = E;
        k.body(0, seams(new float[][]{s(-1.5f, .82f, .82f, .82f, 0, 2), s(-.9f, 1.3f, 1.3f, 1.3f, 0, 2), s(.2f, 1.5f, 1.5f, 1.5f, 0, 2), s(1.4f, 1.2f, 1.2f, 1.2f, 0, 2), s(2.3f, .66f, .66f, .66f, 0, 2)}, .2f), 8,
            (x, y, z) -> on(z, .2f) ? E : z < -.9f ? D : y < -.3f ? S : W);
        k.crease = .64f;
        k.hoop(0, 0, -1.78f, -1.45f, .9f, .96f, .52f, 12, D, D, D);
        k.light(0, 0, -1.62f, .2f, lit(1.6f, .7f, .35f));
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(90 + i * 120); float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.bar(new float[]{co * 1.2f, si * 1.2f, .5f}, new float[]{co * 2.2f, si * 2.2f, .5f}, .12f, D);
            k.frame(new float[]{0, 0, -1}, new float[]{co, si, 0}, new float[]{si, -co, 0}, 0, 0, 0); // Each claw is built lying down, pointing forward.
            k.blade(new float[][]{b(-2.4f, .8f, -.4f, .4f, .1f), b(-.6f, 2.2f, -1, .9f, .15f), b(1.6f, 2.5f, -.8f, .7f, .11f), b(3.5f, 2, -.42f, .32f, .07f), b(4.8f, 1.2f, -.07f, .05f, .03f)}, new float[][]{W, M, W, W}, E, false);
            k.reset();
        }
    }

    /** RAIDER: a flat wedge with two jaws that reach out ahead of its nose and curl in. */
    private static void raider(Kit k, Pal c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, E = c.E;
        k.shell(0, SPEAR, seams(new float[][]{h(-4.9f, .04f, .03f, .03f, 0), h(-3.2f, .55f, .34f, .28f, 0), h(-.4f, 1.3f, .62f, .5f, 0), h(2.2f, 1.15f, .6f, .5f, 0), h(3.9f, .64f, .5f, .48f, 0)}, -.4f, 2.2f),
            (x, y, z) -> on(z, -.4f, 2.2f) ? E : k.facet == 0 ? M : k.facet == 1 ? W : k.facet == 2 ? S : D);
        for (int e = -1; e <= 1; e += 2) {
            k.body(e * .38f, new float[][]{s(-3, .03f, .02f, .02f, .27f, 2), s(-2.4f, .15f, .08f, .04f, .33f, 2), s(-1.5f, .2f, .09f, .04f, .44f, 2), s(-1.2f, .03f, .02f, .02f, .47f, 2)}, 6, (x, y, z) -> c.GLASS); // Eyes
            k.body(e * 1.05f, new float[][]{s(-.8f, .05f, .05f, .05f, -.26f, 2), s(.2f, .3f, .24f, .24f, -.26f, 2), s(2.6f, .32f, .26f, .26f, -.26f, 2), s(3.4f, .16f, .14f, .14f, -.26f, 2)}, 6, (x, y, z) -> D);
            k.body(e * 1.2f, new float[][]{s(2, .2f, .15f, .15f, .08f, 2), s(4.4f, .12f, .1f, .1f, .08f, 2), s(6.6f, .02f, .02f, .02f, .08f, 2)}, 6, (x, y, z) -> z > 5.4f ? E : D); // Tail spikes
        }
        k.blade(new float[][]{b(1, 0, -1.7f, 2.4f, .22f), b(3.5f, -.3f, -3.7f, -.3f, .18f), b(4, -.42f, -5.7f, -3.3f, .11f), b(3.3f, -.5f, -7.6f, -6.3f, .03f)}, new float[][]{W, M, W}, E, true);
        k.blade(new float[][]{b(.5f, .42f, .6f, 3.2f, .1f), b(1.6f, 1.9f, 2.7f, 4.1f, .03f)}, new float[][]{W}, E, true);
    }

    /** HUNTER: a spear with a prong either side and four blades swept forward around it. Aces fly these. */
    private static void hunter(Kit k, Pal c) {
        final float[] W = c.W, S = c.S, D = c.D, M = c.M, E = c.E;
        final float[][] st = {h(-8.8f, .03f, .03f, .03f, 0), h(-6.6f, .22f, .18f, .16f, 0), h(-4.8f, .48f, .4f, .34f, 0), h(-2, .98f, .76f, .6f, 0), h(2, 1.3f, .94f, .74f, 0), h(4.3f, .9f, .66f, .58f, 0), h(5.3f, .54f, .46f, .44f, 0)};
        k.shell(0, SPEAR, seams(st, -2, 2), (x, y, z) -> z < -6.6f || on(z, -2, 2) ? E : k.facet == 0 ? M : k.facet == 1 ? W : k.facet == 2 ? S : D);
        k.body(0, new float[][]{s(-4.8f, .05f, .03f, .02f, .3f, 2), s(-4.1f, .34f, .16f, .05f, .36f, 2), s(-2.4f, .6f, .22f, .05f, .56f, 2), s(-1.8f, .05f, .03f, .02f, .64f, 2)}, 6, (x, y, z) -> c.GLASS);
        for (int i = 0; i < 6; i++) { // A backbone that glows between its plates.
            float z = -1.2f + i * .9f, f = z < 2 ? (z + 2) / 4 : 1 - (z - 2) / 2.3f * .3f, top = z < 2 ? .76f + .18f * f : .94f * f;
            k.box(0, top, z, .2f, .07f, .3f, D); k.box(0, top + .03f, z + .43f, .1f, .04f, .09f, E);
        }
        for (int e = -1; e <= 1; e += 2) {
            k.body(e * 1.55f, new float[][]{s(-7.4f, .03f, .03f, .03f, -.1f, 2), s(-5.6f, .1f, .08f, .08f, -.1f, 2), s(-1.5f, .2f, .16f, .16f, -.1f, 2), s(1.2f, .36f, .3f, .3f, -.1f, 2), s(3.9f, .38f, .32f, .32f, -.1f, 2), s(4.8f, .18f, .16f, .16f, -.1f, 2)}, 6, (x, y, z) -> z < -5.6f ? E : D);
            k.body(e * .95f, new float[][]{s(4, .2f, .16f, .16f, .1f, 2), s(5.6f, .12f, .1f, .1f, .1f, 2), s(7.4f, .02f, .02f, .02f, .1f, 2)}, 6, (x, y, z) -> z > 6.2f ? E : D);
        }
        for (int up = -1; up <= 1; up += 2) k.blade(new float[][]{b(.9f, up * .3f, -2.9f, 3.4f, .18f), b(2.6f, up * .84f, -4, .8f, .15f), b(3.9f, up * 1.25f, -4.9f, -1.1f, .13f), b(5.6f, up * 2.05f, -7.8f, -6.3f, .04f)}, new float[][]{M, W, W}, E, true);
        k.blade(new float[][]{b(0, .86f, 1.5f, 4.6f, .12f), b(0, 2.7f, 4.1f, 5.5f, .03f)}, new float[][]{W}, E, false);
        k.blade(new float[][]{b(0, -.7f, 2, 4.6f, .1f), b(0, -1.9f, 4, 5.2f, .03f)}, new float[][]{S}, E, false);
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
