package io.github.lionblaze55.cobaltwing.core;

import java.util.ArrayList;

/**
 * What the big things are made of, as far as flying and shooting into them goes. Each is a list of simple solids that
 * follow its model in render.Structures (or render.Capital), so what looks solid is solid and gaps are gaps. All in the
 * models' own units. The number of values says which solid it is:
 *   3: an upright drum with eight walls: bottom, top, and the distance from its axis to a wall.
 *   6: a box: middle x, y, z and half sizes.
 *   7: a rod with round ends: from x, y, z to x, y, z, and its radius.
 */
public final class Hulls {
    private Hulls() {}

    /** The tiers of the Hollow's strongholds, bottom to top: height and width, as parts of the whole thing's radius. */
    public static final float[][] CITADEL_TIERS = {
        {-.94f, .30f},
        {-.78f, .56f},
        {-.52f, .80f},
        {-.24f, .94f},
        {-.06f, 1},
        {.06f, 1},
        {.24f, .94f},
        {.50f, .81f},
        {.74f, .60f},
        {.90f, .38f},
        {.99f, .20f}
    };

    public static final float[][] FORT_TIERS = {
        {-.92f, .30f}, {-.62f, .70f}, {-.2f, .95f}, {.2f, .95f}, {.62f, .74f}, {.98f, .52f}
    };
    static final float CITADEL_R = 68, FORT_R = 22;
    public static final float[][] CITADEL = stronghold(CITADEL_R, true), FORT = stronghold(FORT_R, false);
    public static final float[][] FREIGHTER = {
        // Containers over, under and beside the spine
        {0, 0, 1, 1.9f, 4.7f, 8.9f},
        {0, 0, 1, 6.7f, 2.1f, 8.9f},
        // The cockpit block
        {0, .1f, -11.6f, 3.6f, 1.9f, 2.8f},
        {0, 2, -12, 1.4f, .8f, 2.3f},
        {0, -.2f, -15.6f, 2.2f, .9f, 1.4f},
        // The engines
        {0, 0, 12.7f, 5, 3, 2.7f},
        {0, -.1f, 15.8f, 3.9f, 2.7f, .9f},
        {4, 2.6f, 12.8f, 7.7f, 5.9f, 13.9f, .8f},
        {-4, 2.6f, 12.8f, -7.7f, 5.9f, 13.9f, .8f},
        {4, -2.6f, 12.8f, 7.7f, -5.9f, 13.9f, .8f},
        {-4, -2.6f, 12.8f, -7.7f, -5.9f, 13.9f, .8f}
    };
    public static final float[][] FRIGATE = {
        {0, 0, 4, 6.9f, 3.1f, 18.7f},
        {4.1f, 3.8f, 1, 1.5f, 1.3f, 8},
        {-4.1f, 3.8f, 1, 1.5f, 1.3f, 8},
        {4.2f, -.6f, 22.8f, 2.6f, 2.6f, 2.8f},
        {-4.2f, -.6f, 22.8f, 2.6f, 2.6f, 2.8f},
        // The prongs
        {4.1f, 0, -12, 4.1f, -.4f, -29.6f, 1.2f},
        {-4.1f, 0, -12, -4.1f, -.4f, -29.6f, 1.2f},
        // The tower and its crown
        {0, 4.6f, 15, 3.9f, 2.4f, 4.7f},
        {0, 8, 15.6f, 2.4f, 1.6f, 3},
        {0, 9.4f, 16.5f, 0, 19.5f, 20.2f, .7f},
        {2.3f, 8.6f, 16, 5.2f, 13, 18.2f, .8f},
        {5.2f, 13, 18.2f, 6.5f, 16.6f, 20.3f, .5f},
        {-2.3f, 8.6f, 16, -5.2f, 13, 18.2f, .8f},
        {-5.2f, 13, 18.2f, -6.5f, 16.6f, 20.3f, .5f},
        // The wings
        {10, -.5f, 14.5f, 3.4f, .8f, 7},
        {-10, -.5f, 14.5f, 3.4f, .8f, 7},
        {13, -1.2f, 17, 17.2f, 1.6f, 22.5f, 1},
        {-13, -1.2f, 17, -17.2f, 1.6f, 22.5f, 1},
        {6, -1.6f, 12, 10.2f, -7, 18, .9f},
        {-6, -1.6f, 12, -10.2f, -7, 18, .9f},
        {0, -5.2f, 15, .7f, 2.6f, 6},
        {0, -9.4f, 20, .5f, 2, 2.6f}
    };
    public static final float[][] GENERATOR = generator();
    /** The shipyard's crane, half-built ship and habitat. */
    public static final float[][][] YARD = {
        {
            {0, 0, -11.5f, 0, 0, 11.5f, 1.4f},
            {0, 0, 11.6f, 1.7f, 1.6f, .9f},
            {0, 0, -11.6f, 1.7f, 1.6f, .9f},
            {0, -1.9f, 3.7f, 1.9f, 1.2f, 1.8f},
            {0, -3, 4, 0, -9, 4, .5f}
        },
        {
            {0, 0, -7.5f, 0, 0, 8.6f, 4.4f},
            {0, -4, 1, .8f, .7f, 12.5f},
            {0, -5, .5f, 7.2f, .2f, 8.5f},
            {7, -5, -7, 7, 5, -7, .3f},
            {7, -5, -2, 7, 5, -2, .3f},
            {7, -5, 3, 7, 5, 3, .3f},
            {7, -5, 8, 7, 5, 8, .3f},
            {-7, -5, -7, -7, 5, -7, .3f},
            {-7, -5, -2, -7, 5, -2, .3f},
            {-7, -5, 3, -7, 5, 3, .3f},
            {-7, -5, 8, -7, 5, 8, .3f}
        },
        {
            {0, 0, -3.6f, 0, 0, 3.6f, 3.6f},
            {0, 0, 8, 1.7f, 1.7f, 2.4f},
            {0, 0, -8, 1.7f, 1.7f, 2.4f},
            {0, 8.9f, 0, 3.3f, 3.7f, .15f},
            {0, -8.9f, 0, 3.3f, 3.7f, .15f},
            {0, -13, 0, 0, 13, 0, .25f}
        }
    };
    /** Drawn size of a shipyard piece: its radius times this, for each unit of its model. */
    public static final float YARD_SCALE = 1.5f / 12;

    static float[][] of(int kind, float radius) {
        switch (kind) {
            case Body.CAPITAL -> {
                return Dreadnought.BOXES;
            }
            case Body.HULL -> {
                return radius > 100 ? CITADEL : FORT;
            }
            case Body.TRANSPORT -> {
                return FREIGHTER;
            }
            case Body.FRIGATE -> {
                return FRIGATE;
            }
            case Body.GENERATOR -> {
                return GENERATOR;
            }
            default -> {
                return null;
            }
        }
    }

    private static float[][] stronghold(float R, boolean big) {
        ArrayList<float[]> o = new ArrayList<>();
        float[][] t = big ? CITADEL_TIERS : FORT_TIERS;
        float flat = (float) Math.cos(Math.PI / 8);
        for (int i = 0; i + 1 < t.length; i++) {
            o.add(new float[] {t[i][0] * R, t[i + 1][0] * R, Math.max(t[i][1], t[i + 1][1]) * R * flat + .5f});
        }
        for (int i = 0; i < 8; i++) { // The crown
            double a = (i + 1.5) * Math.PI / 4;
            if (big) {
                arm(o, a, .97f * R, -.1f * R, 1.12f * R, .12f * R, 1.8f);
                arm(o, a, 1.12f * R, .12f * R, 1.155f * R, (i % 2 == 0 ? .58f : .39f) * R, 1.1f);
                arm(o, a, .94f * R, -.18f * R, .975f * R, -(i % 2 == 0 ? .64f : .46f) * R, 1.1f);
            } else if (i % 2 == 0) {
                arm(o, a, .93f * R, -.1f * R, 1.18f * R, .64f * R, .6f);
            }
        }
        // The spike underneath
        o.add(new float[] {0, -.9f * R, 0, 0, -1.12f * R, 0, .12f * R});
        o.add(new float[] {0, -1.1f * R, 0, 0, -1.46f * R, 0, .05f * R});
        // The claw around the core
        if (big) {
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + Math.PI / 8;
                arm(o, a, 11, 65, 20.5f, 76, 2);
                arm(o, a, 20.5f, 76, 20, 90, 1.6f);
                arm(o, a, 20, 90, 13.6f, 100, 1);
            }
        }
        return o.toArray(new float[0][]);
    }

    private static float[][] generator() {
        ArrayList<float[]> o = new ArrayList<>();
        o.add(new float[] {-6.2f, 6.2f, 6.9f});
        o.add(new float[] {-8.2f, 8.2f, 4.2f});
        o.add(new float[] {0, -12.4f, 0, 0, 12.4f, 0, .4f});
        for (int i = 0; i < 4; i++) {
            for (int e = -1; e <= 1; e += 2) {
                arm(o, i * Math.PI / 2 + .4, 6.8f, e * 5.6f, 9.6f, e * 8.2f, .4f);
            }
        }
        return o.toArray(new float[0][]);
    }

    /** A rod in the upright plane at an angle around the Y axis, given by distances from it and heights. */
    private static void arm(ArrayList<float[]> o, double a, float r0, float y0, float r1, float y1, float r) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        o.add(new float[] {c * r0, y0, s * r0, c * r1, y1, s * r1, r});
    }

    /**
     * How a ball at q with radius r overlaps the solids: which way out as x, y, z, then how far, or null if it is
     * clear. Where several overlap it, the deepest one counts.
     */
    public static float[] touch(float[][] solids, V3 q, float r) {
        float[] best = null;
        for (float[] b : solids) {
            float nx, ny, nz, depth;
            if (b.length == 7) {
                float ax = b[3] - b[0],
                        ay = b[4] - b[1],
                        az = b[5] - b[2],
                        px = q.x - b[0],
                        py = q.y - b[1],
                        pz = q.z - b[2];
                float t = V3.clamp((px * ax + py * ay + pz * az) / (ax * ax + ay * ay + az * az), 0, 1);
                nx = px - ax * t;
                ny = py - ay * t;
                nz = pz - az * t;
                float d2 = nx * nx + ny * ny + nz * nz, sum = b[6] + r;
                if (d2 >= sum * sum) {
                    continue;
                }
                float d = (float) Math.sqrt(d2);
                if (d > 1e-4f) {
                    nx /= d;
                    ny /= d;
                    nz /= d;
                } else {
                    nx = 0;
                    ny = 1;
                    nz = 0;
                }
                depth = sum - d;
            } else if (b.length == 3) {
                float mid = (b[0] + b[1]) / 2, dy = q.y - mid, over = Math.abs(dy) - (b[1] - b[0]) / 2;
                if (over >= r) {
                    continue;
                }
                float side = -1e9f, sx = 1, sz = 0; // The wall it is closest to
                for (int i = 0; i < 8; i++) {
                    float d = q.x * WALL[i][0] + q.z * WALL[i][1];
                    if (d > side) {
                        side = d;
                        sx = WALL[i][0];
                        sz = WALL[i][1];
                    }
                }
                side -= b[2];
                if (side >= r) {
                    continue;
                }
                float up = dy < 0 ? -1 : 1;
                if (side > 0 && over > 0) {
                    float d = (float) Math.sqrt(side * side + over * over);
                    if (d >= r) {
                        continue;
                    }
                    nx = sx * side / d;
                    ny = up * over / d;
                    nz = sz * side / d;
                    depth = r - d;
                } else if (side > over) {
                    nx = sx;
                    ny = 0;
                    nz = sz;
                    depth = r - side;
                } else {
                    nx = 0;
                    ny = up;
                    nz = 0;
                    depth = r - over;
                }
            } else {
                float dx = q.x - b[0], dy = q.y - b[1], dz = q.z - b[2];
                float ex = dx - V3.clamp(dx, -b[3], b[3]),
                        ey = dy - V3.clamp(dy, -b[4], b[4]),
                        ez = dz - V3.clamp(dz, -b[5], b[5]),
                        d2 = ex * ex + ey * ey + ez * ez;
                if (d2 >= r * r) {
                    continue;
                }
                if (d2 > 1e-6f) {
                    float d = (float) Math.sqrt(d2);
                    nx = ex / d;
                    ny = ey / d;
                    nz = ez / d;
                    depth = r - d;
                } else { // The middle is inside: leave by the nearest face.
                    float px = b[3] - Math.abs(dx), py = b[4] - Math.abs(dy), pz = b[5] - Math.abs(dz);
                    nx = ny = nz = 0;
                    if (px <= py && px <= pz) {
                        nx = dx < 0 ? -1 : 1;
                        depth = px + r;
                    } else if (py <= pz) {
                        ny = dy < 0 ? -1 : 1;
                        depth = py + r;
                    } else {
                        nz = dz < 0 ? -1 : 1;
                        depth = pz + r;
                    }
                }
            }
            if (best == null || depth > best[3]) {
                best = new float[] {nx, ny, nz, depth};
            }
        }
        return best;
    }

    private static final float[][] WALL = new float[8][2];

    static {
        for (int i = 0; i < 8; i++) {
            WALL[i][0] = (float) Math.cos(i * Math.PI / 4);
            WALL[i][1] = (float) Math.sin(i * Math.PI / 4);
        }
    }

    /** How far a set of solids reaches from the middle. */
    static float reach(float[][] solids) {
        float m = 0;
        for (float[] b : solids) {
            if (b.length == 3) {
                m = Math.max(m, (float) Math.hypot(Math.max(Math.abs(b[0]), Math.abs(b[1])), b[2] * 1.083f));
            } else if (b.length == 6) {
                m = Math.max(m, new V3(Math.abs(b[0]) + b[3], Math.abs(b[1]) + b[4], Math.abs(b[2]) + b[5]).len());
            } else {
                m = Math.max(m, Math.max(new V3(b[0], b[1], b[2]).len(), new V3(b[3], b[4], b[5]).len()) + b[6]);
            }
        }
        return m;
    }
}
