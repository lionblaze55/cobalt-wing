package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Colors.*;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.b;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.h;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.s;

import io.github.lionblaze55.cobaltwing.core.Hulls;
import io.github.lionblaze55.cobaltwing.render.Gfx;
import java.util.Random;

/**
 * A Hollow stronghold with eight sides, stacked in tiers that keep to a ball of radius R (which is what you collide
 * with). The big one is the citadel, with a claw on its roof for the core; the small ones ring it.
 */
public final class Fortress {
    private static final int SIDES = 8;

    private final Kit k = new Kit();
    private final Random r;
    private final boolean citadel;
    private final float R;
    /** For each tier how high it starts and how wide it is, both as parts of R. The last one only says where it ends. */
    private final float[][] tiers;

    private Fortress(float R, boolean citadel) {
        this.R = R;
        this.citadel = citadel;
        r = new Random(citadel ? 21 : 22);
        tiers = citadel ? Hulls.CITADEL_TIERS : Hulls.FORT_TIERS;
        k.pal = HOLLOW;
    }

    public static Gfx.Mesh build(float R, boolean citadel) {
        Fortress f = new Fortress(R, citadel);
        for (int t = 0; t + 1 < f.tiers.length; t++) {
            f.tier(t);
        }
        for (int i = 0; i < SIDES; i++) {
            f.spire(i);
        }
        f.spikeBelow();
        if (citadel) {
            f.claws();
        }
        return f.k.build();
    }

    // ---- Tiers ----

    /** An upright drum of eight walls, set back from the one below or above it. */
    private void tier(int t) {
        float y0 = tiers[t][0] * R,
                y1 = tiers[t + 1][0] * R,
                wide = Math.max(tiers[t][1] * R, tiers[t + 1][1] * R),
                wall = y1 - y0,
                mid = (y0 + y1) / 2;
        boolean band = citadel ? t == 4 : t == 2; // The armored belt at the widest place
        float out = band ? wide : wide * .985f;
        k.upright();
        k.body(
                0,
                new float[][] {s(y0 + .02f, out, out, out, 0, 2), s(y1 - .02f, out, out, out, 0, 2)},
                SIDES,
                (x, y, z) -> t % 2 == 0 ? PLATE2 : PLATE);
        k.reset();
        float face = out * (float) Math.cos(Math.PI / SIDES), half = out * (float) Math.sin(Math.PI / SIDES);
        for (int i = 0; i < SIDES; i++) {
            // The body's corners sit half a step around, so its walls face these ways.
            double a = (i + 1) * 2 * Math.PI / SIDES;
            k.facing(a, face, mid);
            if (band) {
                belt(half, wall);
            } else {
                wall(half, wall);
            }
            k.reset();
            k.facing(a + Math.PI / SIDES, out, mid);
            corner(wall, t % 2 == 0);
            k.reset();
        }
        roof(t, y1, wide, face);
    }

    /** One wall of the armored belt: a glowing slit behind seven ribs. half is half its width, wall its height. */
    private void belt(float half, float wall) {
        k.block(-half * .96f, half * .96f, -wall * .3f, wall * .3f, 0, .5f, .2f, ARMOR2);
        k.block(-half * .9f, half * .9f, -wall * .10f, wall * .10f, .5f, .62f, 0, EMBER);
        for (int q = -3; q <= 3; q++) {
            float x = q * half * .27f;
            k.block(x - .35f, x + .35f, -wall * .34f, wall * .34f, 0, 1.1f, .2f, PLATE);
        }
    }

    /** One wall of any other tier: machinery, with a ledge along it. */
    private void wall(float half, float wall) {
        float cell = citadel ? 9.5f : 4.4f, tall = citadel ? 1.8f : 1;
        Machinery.field(k, r, -half * .9f, half * .9f, -wall * .42f, wall * .42f, 0, cell, tall);
        k.block(-half * .98f, half * .98f, wall * .43f, wall * .5f, 0, .7f, .2f, ARMOR2);
    }

    private void corner(float wall, boolean glowing) {
        k.shell(
                0,
                Kit.BRICK,
                new float[][] {h(-wall * .5f, .7f, .5f, .7f, 0), h(wall * .5f, .7f, .5f, .7f, 0)},
                (x, y, z) -> ARMOR);
        if (glowing) {
            k.block(-.12f, .12f, -wall * .36f, wall * .36f, .5f, .6f, 0, EMBER);
        }
    }

    /** Machinery on top of a tier, where the next one is narrower. */
    private void roof(int t, float y, float wide, float face) {
        float inner = t + 2 < tiers.length ? Math.max(tiers[t + 1][1], tiers[t + 2][1]) * R : 0;
        float from = inner * (float) Math.cos(Math.PI / SIDES) + .4f, to = face - .8f;
        if (inner <= 0 || inner >= wide - 2 || to - from <= 1) {
            return;
        }
        for (int i = 0; i < SIDES; i++) {
            double a = (i + 1) * 2 * Math.PI / SIDES;
            float co = (float) Math.cos(a), si = (float) Math.sin(a);
            k.frame(new float[] {-si, 0, co}, new float[] {0, 1, 0}, new float[] {co, 0, si}, 0, y, 0);
            Machinery.field(k, r, -inner * .34f, inner * .34f, from, to, 0, citadel ? 5.5f : 3.4f, 1.4f);
            k.reset();
        }
    }

    // ---- Spires ----

    /** One of the crown standing out from the widest band. The small forts have half as many. */
    private void spire(int i) {
        double a = (i + 1.5) * 2 * Math.PI / SIDES;
        boolean even = i % 2 == 0;
        outward(a);
        if (citadel) {
            k.blade(
                    new float[][] {
                        b(R * .97f, -R * .1f, -3, 3, 1.6f),
                        b(R * 1.12f, R * .12f, -2, 2.4f, 1),
                        b(R * 1.16f, R * (even ? .62f : .42f), -.4f, .6f, .2f)
                    },
                    new float[][] {PLATE, ARMOR},
                    EMBER,
                    false);
            k.blade(
                    new float[][] {
                        b(R * .93f, -R * .16f, -2.4f, 2.4f, 1.2f), b(R * .98f, -R * (even ? .7f : .5f), -.4f, .4f, .2f)
                    },
                    new float[][] {ARMOR2},
                    EMBER,
                    false);
        } else if (even) {
            k.blade(
                    new float[][] {b(R * .93f, -R * .1f, -1.4f, 1.4f, .7f), b(R * 1.2f, R * .7f, -.3f, .4f, .12f)},
                    new float[][] {ARMOR},
                    EMBER,
                    false);
        }
        k.reset();
    }

    private void spikeBelow() {
        k.upright();
        k.body(
                0,
                new float[][] {
                    s(-R * (citadel ? 1.55f : 1.5f), .15f, .15f, .15f, 0, 2),
                    s(-R * .9f, R * .2f, R * .2f, R * .2f, 0, 2)
                },
                8,
                (x, y, z) -> ARMOR2);
        k.reset();
    }

    /** Four claws around the core, which floats at 205 meters, and the ring they stand on. */
    private void claws() {
        for (int i = 0; i < 4; i++) {
            outward(i * Math.PI / 2 + (float) Math.PI / 8);
            k.blade(
                    new float[][] {
                        b(11, 65, -3, 3, 1.4f),
                        b(20.5f, 76, -2.4f, 2.4f, 1.2f),
                        b(20, 90, -1.6f, 1.6f, .8f),
                        b(13, 101, -.3f, .4f, .2f)
                    },
                    new float[][] {PLATE, ARMOR, ARMOR},
                    EMBER,
                    false);
            k.reset();
        }
        k.upright();
        k.hoop(0, 0, 66.6f, 68, 9, 8, 5.5f, 16, ARMOR, EMBER, PLATE2);
        k.reset();
    }

    /** Turns the kit so that X points away from the axis at an angle and Y still points up. */
    private void outward(double a) {
        float co = (float) Math.cos(a), si = (float) Math.sin(a);
        k.frame(new float[] {co, 0, si}, new float[] {0, 1, 0}, new float[] {-si, 0, co}, 0, 0, 0);
    }
}
