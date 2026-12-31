package io.github.lionblaze55.cobaltwing.render.models;

import android.opengl.GLES30;
import io.github.lionblaze55.cobaltwing.render.Gfx;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

/**
 * The parts everything built in code is made of: skins with sharp edges (shell) or rounded ones (body), wings and claws
 * (blade), plates, rings, tubes, guns and engine bells. Call the parts, then build() or faces().
 */
public final class Kit {
    /** Everything bigger than a fighter is drawn this many times as big as it is built here. */
    public static final float UNIT = 2.5f;

    // Outlines for shell(): the right half of a hull seen from the front, top to bottom, as {x, y} from -1 to 1.
    /** A sharp-edged fuselage with a dark band at the widest point. */
    static final float[][] CHINE = {{.3f, 1}, {1, .12f}, {1, -.22f}, {.42f, -1}};
    /** Armor: a box with its corners cut. */
    static final float[][] SLAB = {{.62f, 1}, {1, .5f}, {1, -.4f}, {.66f, -1}};
    /** Machinery housings. */
    static final float[][] BRICK = {{.74f, 1}, {1, .74f}, {1, -.74f}, {.74f, -1}};
    /** The Hollow's knife-edged hulls. */
    static final float[][] SPEAR = {{.22f, 1}, {1, 0}, {.3f, -1}};

    /** Half the width of a painted seam. */
    static final float SEAM = .04f;

    /** The corners so far, seven numbers each (place, color and glow), how many numbers, and the crease of each corner. */
    private float[] d = new float[7 * 3 * 512], cr = new float[3 * 512];

    private int n;
    /** The point that triangles face away from, or toward if inward is set. */
    private float rx, ry, rz;

    private boolean inward;

    /** Colors for the next skin's end caps. Null uses its paint. Cleared after each skin. */
    float[] frontCap, backCap;

    /** The colors Machinery.field uses. */
    float[][] pal;

    /** Which facet of the outline a skin is painting: 0 is the top, counting down the side to the bottom. */
    int facet;

    /** Faces that meet at a sharper angle than this stay an edge. It is the cosine: .64 smooths up to 50 degrees. */
    float crease = .64f;

    /** What frame() set, or null, and whether it turns things inside out. */
    private float[] t;

    private boolean mirrored;

    // ---- Colors ----

    /** A plain color: red, green and blue from 0 to 1. The fourth number is how much it glows. */
    static float[] c(float r, float g, float b) {
        return new float[] {r, g, b, 0};
    }

    /** A color that glows, also in the dark. It may go over 1. */
    static float[] lit(float r, float g, float b) {
        return new float[] {r, g, b, 1};
    }

    /**
     * Paints each facet of a shell in one color, from the top down. The last color is for all that are left, and for the
     * ends.
     */
    Paint stripes(float[]... colors) {
        int rest = colors.length - 1;
        return (x, y, z) -> colors[facet < 0 || facet > rest ? rest : facet];
    }

    // ---- Cross-sections ----

    /**
     * A cross-section of a body: z, half width, height above and below the center line, center height, squareness (2 is
     * an ellipse).
     */
    static float[] s(float z, float w, float top, float bottom, float y, float square) {
        return new float[] {z, w, top, bottom, y, square};
    }

    /** A cross-section for shell(): z, half width, height above and below the center line, center height. */
    static float[] h(float z, float w, float top, float bottom, float y) {
        return new float[] {z, w, top, bottom, y};
    }

    /** A section of a blade: x, y, z of the leading and trailing edge, half thickness. */
    static float[] b(float x, float y, float lead, float trail, float thick) {
        return new float[] {x, y, lead, trail, thick};
    }

    /** Adds a thin band of cross-sections at each z, so a seam can be painted there. */
    static float[][] seams(float[][] st, float... at) {
        ArrayList<float[]> out = new ArrayList<>();
        for (float[] q : st) {
            boolean near = false;
            for (float z : at) {
                near |= Math.abs(q[0] - z) < SEAM * 2;
            }
            if (!near) {
                out.add(q);
            }
        }
        for (float z : at) {
            for (int e = -1; e <= 1; e += 2) {
                float zz = z + e * SEAM;
                if (zz <= st[0][0] || zz >= st[st.length - 1][0]) {
                    continue;
                }
                int i = 0;
                while (st[i + 1][0] < zz) {
                    i++;
                }
                float[] a = st[i], b = st[i + 1], q = new float[a.length];
                float f = (zz - a[0]) / (b[0] - a[0]);
                for (int k = 0; k < q.length; k++) {
                    q[k] = a[k] + (b[k] - a[k]) * f;
                }
                out.add(q);
            }
        }
        out.sort((a, b) -> Float.compare(a[0], b[0]));
        return out.toArray(new float[0][]);
    }

    /** Whether z is on one of the seams. */
    static boolean on(float z, float... at) {
        for (float a : at) {
            if (Math.abs(z - a) < SEAM) {
                return true;
            }
        }
        return false;
    }

    // ---- Turning and moving what follows ----

    /**
     * Until reset(), everything is built in its own frame: its X, Y and Z axes point along ax, ay and az, and its
     * origin sits at (x, y, z).
     */
    void frame(float[] ax, float[] ay, float[] az, float x, float y, float z) {
        t = new float[] {ax[0], ay[0], az[0], x, ax[1], ay[1], az[1], y, ax[2], ay[2], az[2], z};
        float det = ax[0] * (ay[1] * az[2] - ay[2] * az[1])
                - ay[0] * (ax[1] * az[2] - ax[2] * az[1])
                + az[0] * (ax[1] * ay[2] - ax[2] * ay[1]);
        mirrored = det < 0;
    }

    /** Rolls what follows about the Z axis (degrees, counter-clockwise seen from behind) and moves it. */
    void roll(float deg, float x, float y, float z) {
        float c = (float) Math.cos(Math.toRadians(deg)), s = (float) Math.sin(Math.toRadians(deg));
        frame(new float[] {c, s, 0}, new float[] {-s, c, 0}, new float[] {0, 0, 1}, x, y, z);
    }

    /** Stands the kit up: what is built along Z from here on rises along Y. */
    void upright() {
        frame(new float[] {1, 0, 0}, new float[] {0, 0, -1}, new float[] {0, 1, 0}, 0, 0, 0);
    }

    /** Turns the kit to face outward from the axis at an angle: X runs around, Y points out and Z runs down. */
    void facing(double a, float out, float y) {
        float co = (float) Math.cos(a), si = (float) Math.sin(a);
        frame(new float[] {-si, 0, co}, new float[] {co, 0, si}, new float[] {0, -1, 0}, co * out, y, si * out);
    }

    /** Back to building straight ahead, after any of the above. */
    void reset() {
        t = null;
        mirrored = false;
    }

    /** Faces are turned to point away from this spot (or toward it, with inward set). */
    void ref(float x, float y, float z) {
        rx = x;
        ry = y;
        rz = z;
    }

    // ---- Hulls ----

    /** A solid, rounded skin through cross-sections along Z, centered on x = xo. */
    void body(float xo, float[][] st, int sides, Paint p) {
        body(xo, st, sides, p, true, true);
    }

    /** The same, choosing which ends are closed. */
    void body(float xo, float[][] st, int sides, Paint p, boolean capFront, boolean capBack) {
        float[][][] r = new float[st.length][sides][];
        for (int i = 0; i < st.length; i++) {
            for (int k = 0; k < sides; k++) {
                r[i][k] = ring(xo, st[i], k, sides);
            }
        }
        skin(xo, r, st, p, capFront, capBack, -1);
    }

    /**
     * A skin with edges: the same outline at every cross-section, stretched to fit. half is the right side of the
     * outline from top to bottom (see CHINE and the others); sections are {z, half width, height above, height below,
     * center y}. Its long edges stay sharp, and it is smooth along its length.
     */
    void shell(float xo, float[][] half, float[][] st, Paint p) {
        shell(xo, half, st, p, true, true);
    }

    /** The same, choosing which ends are closed. */
    void shell(float xo, float[][] half, float[][] st, Paint p, boolean capFront, boolean capBack) {
        int m = half.length, sides = m * 2;
        float[][][] r = new float[st.length][sides][];
        for (int i = 0; i < st.length; i++) {
            for (int k = 0; k < sides; k++) {
                float[] h = half[k < m ? k : sides - 1 - k];
                float[] q = st[i];
                r[i][k] =
                        new float[] {xo + (k < m ? 1 : -1) * h[0] * q[1], q[4] + (h[1] > 0 ? q[2] : q[3]) * h[1], q[0]};
            }
        }
        float keep = crease;
        crease = .93f;
        skin(xo, r, st, p, capFront, capBack, m);
        crease = keep;
    }

    /** Stretches a skin over rows of points, and closes the ends. m is half the sides of a shell, or -1. */
    private void skin(float xo, float[][][] r, float[][] st, Paint p, boolean capFront, boolean capBack, int m) {
        int sides = r[0].length;
        for (int i = 0; i + 1 < st.length; i++) {
            float[] a = st[i], b = st[i + 1];
            ref(xo, (a[4] + (a[2] - a[3]) / 2 + b[4] + (b[2] - b[3]) / 2) / 2, (a[0] + b[0]) / 2);
            for (int k = 0; k < sides; k++) {
                int o = (k + 1) % sides;
                facet = m < 0 ? k : k == sides - 1 ? 0 : k < m ? k + 1 : sides - 1 - k;
                float[] q0 = r[i][k], q1 = r[i + 1][k], q2 = r[i + 1][o], q3 = r[i][o];
                quad(
                        q0,
                        q1,
                        q2,
                        q3,
                        p.at(
                                (q0[0] + q1[0] + q2[0] + q3[0]) / 4,
                                (q0[1] + q1[1] + q2[1] + q3[1]) / 4,
                                (q0[2] + q1[2] + q2[2] + q3[2]) / 4));
            }
        }
        // An end is always a flat face.
        float keep = crease;
        crease = .95f;
        for (int end = 0; end < 2; end++) {
            if (end == 0 ? !capFront : !capBack) {
                continue;
            }
            float[] e = st[end == 0 ? 0 : st.length - 1], mid = {xo, e[4] + (e[2] - e[3]) / 2, e[0]};
            float[] col = end == 0 ? frontCap : backCap;
            facet = -1;
            if (col == null) {
                col = p.at(mid[0], mid[1], mid[2]);
            }
            ref(xo, mid[1], e[0] + (end == 0 ? 1 : -1));
            float[][] q = r[end == 0 ? 0 : st.length - 1];
            for (int k = 0; k < sides; k++) {
                tri(mid, q[k], q[(k + 1) % sides], col);
            }
        }
        crease = keep;
        frontCap = backCap = null;
    }

    private static float[] ring(float xo, float[] st, int k, int sides) {
        double t = (k + .5) * 2 * Math.PI / sides;
        float co = (float) Math.cos(t), si = (float) Math.sin(t), e = 2 / st[5];
        float cx = Math.signum(co) * (float) Math.pow(Math.abs(co), e),
                cy = Math.signum(si) * (float) Math.pow(Math.abs(si), e);
        return new float[] {xo + st[1] * cx, st[4] + (cy > 0 ? st[2] : st[3]) * cy, st[0]};
    }

    // ---- Wings and plates ----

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
                // Thickness is at right angles to the span.
                float ux = -sy / sl, uy = sx / sl, z0 = q[2], z1 = q[3], th = q[4], ch = z1 - z0;
                // A tip that curls back must not turn the blade inside out.
                if (i > 0 && ux * pux + uy * puy < 0) {
                    ux = -ux;
                    uy = -uy;
                }
                pux = ux;
                puy = uy;
                // The lit strip is the same width from root to tip.
                float edge = Math.min(ch * .3f, .26f);
                float[][] prof = {
                    {z0, 0},
                    {z0 + edge, th * .5f},
                    {z0 + ch * .3f, th},
                    {z0 + ch * .64f, th * .8f},
                    {z1, 0},
                    {z0 + ch * .64f, -th * .8f},
                    {z0 + ch * .3f, -th},
                    {z0 + edge, -th * .5f}
                };
                for (int k = 0; k < 8; k++) {
                    st[i][k] = new float[] {side * (q[0] + ux * prof[k][1]), q[1] + uy * prof[k][1], prof[k][0]};
                }
            }
            for (int i = 0; i + 1 < m; i++) {
                float[] mid = middle(st[i], st[i + 1]);
                ref(mid[0], mid[1], mid[2]);
                float[] main = cols[Math.min(i, cols.length - 1)];
                for (int k = 0; k < 8; k++) {
                    int o = (k + 1) % 8;
                    quad(
                            st[i][k],
                            st[i][o],
                            st[i + 1][o],
                            st[i + 1][k],
                            (k == 0 || k == 7) && lead != null ? lead : main);
                }
                if (i == 0) {
                    cap(st[0], main);
                }
                if (i == m - 2) {
                    cap(st[i + 1], main);
                }
            }
        }
    }

    /** The middle of one or two rows of points. */
    private static float[] middle(float[][] a, float[][] b) {
        float[] m = new float[3];
        for (float[] q : a) {
            m[0] += q[0];
            m[1] += q[1];
            m[2] += q[2];
        }
        if (b != null) {
            for (float[] q : b) {
                m[0] += q[0];
                m[1] += q[1];
                m[2] += q[2];
            }
        }
        int count = a.length + (b == null ? 0 : b.length);
        m[0] /= count;
        m[1] /= count;
        m[2] /= count;
        return m;
    }

    /**
     * A flat plate cut to an outline of {x, z} corners, lying between heights y0 and y1. Its top face is drawn in by
     * bevel, which slopes the sides. The outline can be any shape whose whole edge can be seen from its middle.
     */
    void plate(float[][] o, float y0, float y1, float bevel, float[] side, float[] top, float[] bottom) {
        float cx = 0, cz = 0, rad = 0;
        for (float[] q : o) {
            cx += q[0] / o.length;
            cz += q[1] / o.length;
        }
        for (float[] q : o) {
            rad += (float) Math.sqrt((q[0] - cx) * (q[0] - cx) + (q[1] - cz) * (q[1] - cz)) / o.length;
        }
        float f = 1 - bevel / rad, keep = crease;
        crease = .95f;
        float[] mb = {cx, y0, cz}, mt = {cx, y1, cz};
        for (int i = 0; i < o.length; i++) {
            float[] a = o[i], b = o[(i + 1) % o.length];
            float[] a0 = {a[0], y0, a[1]},
                    b0 = {b[0], y0, b[1]},
                    a1 = {cx + (a[0] - cx) * f, y1, cz + (a[1] - cz) * f},
                    b1 = {cx + (b[0] - cx) * f, y1, cz + (b[1] - cz) * f};
            ref(cx, (y0 + y1) / 2, cz);
            quad(a0, b0, b1, a1, side);
            ref(cx, y0 - 9, cz);
            tri(mt, a1, b1, top);
            ref(cx, y1 + 9, cz);
            tri(mb, a0, b0, bottom);
        }
        crease = keep;
    }

    /** Closes a blade's end. The reference spot is still the middle of the piece next to it. */
    private void cap(float[][] q, float[] col) {
        float[] m = middle(q, null);
        for (int k = 0; k < q.length; k++) {
            tri(m, q[k], q[(k + 1) % q.length], col);
        }
    }

    // ---- Simple shapes ----

    /** A plain box: its middle and half its size. */
    void box(float cx, float cy, float cz, float hx, float hy, float hz, float[] col) {
        ref(cx, cy, cz);
        float[][] q = new float[8][];
        for (int i = 0; i < 8; i++) {
            q[i] = new float[] {
                cx + ((i & 1) == 0 ? -hx : hx), cy + ((i & 2) == 0 ? -hy : hy), cz + ((i & 4) == 0 ? -hz : hz)
            };
        }
        int[][] f = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        for (int[] g : f) {
            quad(q[g[0]], q[g[1]], q[g[2]], q[g[3]], col);
        }
    }

    /** A block standing on a surface: no underside, and a top drawn in by bevel. */
    void block(float x0, float x1, float z0, float z1, float y0, float y1, float bevel, float[] col) {
        float b = Math.min(bevel, Math.min(x1 - x0, z1 - z0) * .4f), keep = crease;
        crease = .95f;
        float[][] lo = {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}},
                hi = {{x0 + b, y1, z0 + b}, {x1 - b, y1, z0 + b}, {x1 - b, y1, z1 - b}, {x0 + b, y1, z1 - b}};
        ref((x0 + x1) / 2, y0, (z0 + z1) / 2);
        for (int i = 0; i < 4; i++) {
            int o = (i + 1) % 4;
            quad(lo[i], lo[o], hi[o], hi[i], col);
        }
        quad(hi[0], hi[1], hi[2], hi[3], col);
        crease = keep;
    }

    /** A square beam between any two points. */
    void bar(float[] p, float[] q, float r, float[] col) {
        float dx = q[0] - p[0],
                dy = q[1] - p[1],
                dz = q[2] - p[2],
                len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        boolean steep = Math.abs(dy) > .9f * len;
        // Any direction that is not along the beam.
        float ax = steep ? 1 : 0, ay = steep ? 0 : 1;
        float ux = dy * 0 - dz * ay,
                uy = dz * ax - dx * 0,
                uz = dx * ay - dy * ax,
                ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        ux *= r / ul;
        uy *= r / ul;
        uz *= r / ul;
        float vx = dy * uz - dz * uy,
                vy = dz * ux - dx * uz,
                vz = dx * uy - dy * ux,
                vl = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        vx *= r / vl;
        vy *= r / vl;
        vz *= r / vl;
        float[][] a = new float[4][], b = new float[4][];
        for (int i = 0; i < 4; i++) {
            float su = i == 0 || i == 3 ? 1 : -1, sv = i < 2 ? 1 : -1;
            a[i] = new float[] {p[0] + ux * su + vx * sv, p[1] + uy * su + vy * sv, p[2] + uz * su + vz * sv};
            b[i] = new float[] {q[0] + ux * su + vx * sv, q[1] + uy * su + vy * sv, q[2] + uz * su + vz * sv};
        }
        ref((p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2);
        for (int i = 0; i < 4; i++) {
            quad(a[i], a[(i + 1) % 4], b[(i + 1) % 4], b[i], col);
        }
        quad(a[0], a[1], a[2], a[3], col);
        quad(b[0], b[1], b[2], b[3], col);
    }

    void tube(float x, float y, float z0, float z1, float r0, float r1, int sides, final float[] col) {
        body(x, new float[][] {s(z0, r0, r0, r0, y, 2), s(z1, r1, r1, r1, y, 2)}, sides, (px, py, pz) -> col);
    }

    /**
     * A ring around a line along Z through (x, y): an outer skin from radius a0 at z0 to a1 at z1, a hole of radius
     * hole through it, and a rim at each end.
     */
    void hoop(
            float x,
            float y,
            float z0,
            float z1,
            float a0,
            float a1,
            float hole,
            int sides,
            float[] outer,
            float[] inner,
            float[] rim) {
        for (int k = 0; k < sides; k++) {
            double t0 = k * 2 * Math.PI / sides, t1 = (k + 1) * 2 * Math.PI / sides;
            float c0 = (float) Math.cos(t0),
                    s0 = (float) Math.sin(t0),
                    c1 = (float) Math.cos(t1),
                    s1 = (float) Math.sin(t1);
            float[] of0 = {x + c0 * a0, y + s0 * a0, z0},
                    of1 = {x + c1 * a0, y + s1 * a0, z0},
                    ob0 = {x + c0 * a1, y + s0 * a1, z1},
                    ob1 = {x + c1 * a1, y + s1 * a1, z1};
            float[] if0 = {x + c0 * hole, y + s0 * hole, z0},
                    if1 = {x + c1 * hole, y + s1 * hole, z0},
                    ib0 = {x + c0 * hole, y + s0 * hole, z1},
                    ib1 = {x + c1 * hole, y + s1 * hole, z1};
            ref(x, y, (z0 + z1) / 2);
            quad(of0, of1, ob1, ob0, outer);
            inward = true;
            quad(if0, if1, ib1, ib0, inner);
            inward = false;
            float keep = crease;
            crease = .95f;
            ref(x, y, z0 + 9);
            quad(of0, of1, if1, if0, rim);
            ref(x, y, z1 - 9);
            quad(ob0, ob1, ib1, ib0, rim);
            crease = keep;
        }
    }

    // ---- Details ----

    /** A small lamp. */
    void light(float x, float y, float z, float r, float[] col) {
        ref(x, y, z);
        float[][] q = {{x + r, y, z}, {x, y + r, z}, {x - r, y, z}, {x, y - r, z}};
        float[] front = {x, y, z - r * 1.6f}, back = {x, y, z + r * 1.6f};
        for (int k = 0; k < 4; k++) {
            tri(front, q[k], q[(k + 1) % 4], col);
            tri(back, q[k], q[(k + 1) % 4], col);
        }
    }

    /**
     * A gun barrel along Z from its muzzle to its breech, with a brake at the muzzle, a sleeve at the breech and a lit
     * bore.
     */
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
        for (int i = 0; i < count; i++) {
            float z = count == 1 ? z0 : z0 + (z1 - z0) * i / (count - 1);
            tube(x, y, z - .05f, z + .05f, r, r, 14, col);
        }
    }

    /** Slats across X on a surface facing up (or down, with dir -1): count of them from z0 to z1. */
    void vents(float x, float y, float z0, float z1, float halfWidth, int count, int dir, float[] col) {
        for (int i = 0; i < count; i++) {
            float z = z0 + (z1 - z0) * (i + .5f) / count;
            box(x, y, z, halfWidth, .025f, (z1 - z0) / count * .28f, col);
        }
    }

    /** An engine bell that ends at z, open at the back, with a lit throat. */
    void nozzle(float x, float y, float z, float r, final float[] dark, float[] glow) {
        int sides = 14;
        body(
                x,
                new float[][] {
                    s(z - r * 2.2f, r * .72f, r * .72f, r * .72f, y, 2),
                    s(z - r * .8f, r, r, r, y, 2),
                    s(z, r * .9f, r * .9f, r * .9f, y, 2)
                },
                sides,
                (px, py, pz) -> dark,
                true,
                false);
        float[] rim = s(z, r * .9f, r * .9f, r * .9f, y, 2),
                throat = s(z - r * .5f, r * .68f, r * .68f, r * .68f, y, 2),
                core = s(z - r * .5f, r * .34f, r * .34f, r * .34f, y, 2);
        float[] dim = {glow[0] * .45f, glow[1] * .45f, glow[2] * .45f, .7f},
                hot = {1.5f, 1.5f, 1.55f, 1},
                mid = {x, y, z - r * .5f};
        for (int k = 0; k < sides; k++) {
            int m = (k + 1) % sides;
            inward = true;
            ref(x, y, z - r * .25f);
            quad(
                    ring(x, rim, k, sides),
                    ring(x, rim, m, sides),
                    ring(x, throat, m, sides),
                    ring(x, throat, k, sides),
                    dim);
            inward = false;
            ref(x, y, z - 20);
            quad(
                    ring(x, throat, k, sides),
                    ring(x, throat, m, sides),
                    ring(x, core, m, sides),
                    ring(x, core, k, sides),
                    glow);
            tri(mid, ring(x, core, k, sides), ring(x, core, m, sides), hot);
        }
    }

    // ---- Triangles ----

    void quad(float[] a, float[] b, float[] q, float[] e, float[] col) {
        tri(a, b, q, col);
        tri(a, q, e, col);
    }

    /** One triangle, turned to face away from the point ref set. */
    void tri(float[] a, float[] b, float[] q, float[] col) {
        float ux = b[0] - a[0],
                uy = b[1] - a[1],
                uz = b[2] - a[2],
                vx = q[0] - a[0],
                vy = q[1] - a[1],
                vz = q[2] - a[2];
        float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
        if (nx * nx + ny * ny + nz * nz < 1e-12f) {
            return;
        }
        float mx = (a[0] + b[0] + q[0]) / 3 - rx,
                my = (a[1] + b[1] + q[1]) / 3 - ry,
                mz = (a[2] + b[2] + q[2]) / 3 - rz;
        boolean flip = (nx * mx + ny * my + nz * mz < 0) != inward;
        if (mirrored) {
            flip = !flip;
        }
        v(a, col);
        if (flip) {
            v(q, col);
            v(b, col);
        } else {
            v(b, col);
            v(q, col);
        }
    }

    /** Adds one corner, turned and moved as frame says. */
    private void v(float[] p, float[] col) {
        if (n + 7 > d.length) {
            d = Arrays.copyOf(d, d.length * 2);
            cr = Arrays.copyOf(cr, cr.length * 2);
        }
        cr[n / 7] = crease;
        if (t == null) {
            d[n++] = p[0];
            d[n++] = p[1];
            d[n++] = p[2];
        } else {
            for (int r = 0; r < 12; r += 4) {
                d[n++] = t[r] * p[0] + t[r + 1] * p[1] + t[r + 2] * p[2] + t[r + 3];
            }
        }
        d[n++] = col[0];
        d[n++] = col[1];
        d[n++] = col[2];
        d[n++] = col[3];
    }

    // ---- The result ----

    /**
     * Turns the faces into a mesh. A corner is shaded smoothly with the neighbouring faces that meet it at
     * less than the crease angle it was built with; anything sharper stays an edge.
     */
    Gfx.Mesh build() {
        float[] out = faces();
        return new Gfx.Mesh(out, out.length, GLES30.GL_TRIANGLES);
    }

    /** The same, without handing it to the graphics driver, so it can be done on any thread. */
    float[] faces() {
        int count = n / 7;
        float[] area = new float[count * 3], unit = new float[count * 3];
        HashMap<Long, ArrayList<Integer>> at = new HashMap<>();
        for (int t = 0; t + 2 < count; t += 3) {
            int a = t * 7, b = a + 7, q = a + 14;
            float ux = d[b] - d[a],
                    uy = d[b + 1] - d[a + 1],
                    uz = d[b + 2] - d[a + 2],
                    vx = d[q] - d[a],
                    vy = d[q + 1] - d[a + 1],
                    vz = d[q + 2] - d[a + 2];
            float nx = uy * vz - uz * vy,
                    ny = uz * vx - ux * vz,
                    nz = ux * vy - uy * vx,
                    l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            for (int i = t; i < t + 3; i++) {
                area[i * 3] = nx;
                area[i * 3 + 1] = ny;
                area[i * 3 + 2] = nz;
                unit[i * 3] = nx / l;
                unit[i * 3 + 1] = ny / l;
                unit[i * 3 + 2] = nz / l;
                long key = Math.round(d[i * 7] * 400) * 73856093L
                        ^ Math.round(d[i * 7 + 1] * 400) * 19349663L
                        ^ Math.round(d[i * 7 + 2] * 400) * 83492791L;
                ArrayList<Integer> list = at.get(key);
                if (list == null) {
                    list = new ArrayList<>();
                    at.put(key, list);
                }
                list.add(i);
            }
        }
        float[] out = new float[count * 10];
        for (ArrayList<Integer> list : at.values()) {
            for (int i : list) {
                float nx = 0, ny = 0, nz = 0;
                for (int j : list) {
                    if (unit[i * 3] * unit[j * 3]
                                    + unit[i * 3 + 1] * unit[j * 3 + 1]
                                    + unit[i * 3 + 2] * unit[j * 3 + 2]
                            < Math.max(cr[i], cr[j])) {
                        continue;
                    }
                    nx += area[j * 3];
                    ny += area[j * 3 + 1];
                    nz += area[j * 3 + 2];
                }
                float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                int o = i * 10, s = i * 7;
                out[o] = d[s];
                out[o + 1] = d[s + 1];
                out[o + 2] = d[s + 2];
                out[o + 3] = nx / l;
                out[o + 4] = ny / l;
                out[o + 5] = nz / l;
                out[o + 6] = d[s + 3];
                out[o + 7] = d[s + 4];
                out[o + 8] = d[s + 5];
                out[o + 9] = d[s + 6];
            }
        }
        return out;
    }
}
