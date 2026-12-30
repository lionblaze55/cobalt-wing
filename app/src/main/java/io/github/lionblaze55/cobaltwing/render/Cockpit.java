package io.github.lionblaze55.cobaltwing.render;

import static io.github.lionblaze55.cobaltwing.render.Kit.c;
import static io.github.lionblaze55.cobaltwing.render.Kit.s;

import io.github.lionblaze55.cobaltwing.core.PaintJob;

/** The inside of the ship. */
public final class Cockpit {
    private Cockpit() {}

    /**
     * The inside of the ship, seen from the pilot's eye at the origin looking down -Z: a slim canopy frame, the
     * nose ahead, and a dash with three lit screens. Nothing rises above the dash near the middle, so the view
     * and the reticle stay clear. Fighters get a tighter canopy than interceptors.
     */
    public static Gfx.Mesh build(boolean fighter, int team, PaintJob job) {
        Kit k = new Kit();
        boolean red = team == 1;
        final float[] frame = c(.075f, .08f, .10f),
                deck = c(.045f, .048f, .06f),
                bezel = c(.11f, .12f, .15f),
                hull =
                        job.hull() != null
                                ? c(job.hull()[0] * .4f, job.hull()[1] * .4f, job.hull()[2] * .42f)
                                : c(.3f, .32f, .37f);
        final float[] paint = job.trim() != null
                ? c(job.trim()[0] * .7f, job.trim()[1] * .7f, job.trim()[2] * .7f)
                : red ? c(.62f, .09f, .07f) : c(.05f, .2f, .68f);
        final float[] trim = red ? new float[] {.9f, .2f, .08f, .8f} : new float[] {.12f, .5f, 1, .8f};
        final float[] glass = {.02f, .06f, .12f, .6f},
                cyan = {.15f, .7f, 1, .9f},
                amber = {1, .62f, .16f, .9f},
                green = {.25f, 1, .55f, .9f};
        final float dashY = fighter ? -.34f : -.36f,
                sill = fighter ? .78f : .92f,
                topX = fighter ? .42f : .58f,
                topY = fighter ? .46f : .52f;

        // The nose, ahead of the windshield and below the line of sight.
        k.body(
                0,
                new float[][] {
                    s(-2.7f, .02f, .015f, .02f, dashY - .14f, 2),
                    s(-2.2f, .1f, .04f, .04f, dashY - .13f, 2.3f),
                    s(-1.6f, .2f, .06f, .06f, dashY - .11f, 2.6f),
                    s(-1.03f, .28f, .07f, .08f, dashY - .09f, 2.8f)
                },
                12,
                (x, y, z) -> z < -2.2f ? paint : hull,
                true,
                false);

        // Canopy: two pillars, a bow across the top, and rails running back past the pilot's shoulders.
        float[] dl = {-sill, dashY, -1.02f},
                dr = {sill, dashY, -1.02f},
                tl = {-topX, topY, -1.12f},
                tr = {topX, topY, -1.12f};
        k.bar(dl, tl, .014f, frame);
        k.bar(dr, tr, .014f, frame);
        k.bar(tl, tr, .012f, frame);
        k.bar(tl, new float[] {-topX * 1.35f, topY + .06f, .4f}, .012f, frame);
        k.bar(tr, new float[] {topX * 1.35f, topY + .06f, .4f}, .012f, frame);
        for (int e = -1; e <= 1; e += 2) {
            k.bar(
                    new float[] {e * sill, dashY, -1.02f},
                    new float[] {e * sill * 1.22f, dashY - .02f, .4f},
                    .024f,
                    frame);
            // A line of light along each sill.
            k.bar(
                    new float[] {e * sill * .985f, dashY + .026f, -1},
                    new float[] {e * sill * 1.2f, dashY + .006f, .38f},
                    .004f,
                    trim);
        }

        // Dash: a hood along the top edge, a sloped panel facing the pilot, and a deck running back.
        // The panel stands almost upright, where the pilot can see it.
        final float y1 = dashY - .2f, z0 = -1.02f, z1 = -.95f;
        k.bar(dl, dr, .02f, frame);
        k.ref(0, dashY - 2, -3); // Everything below faces up and back, toward the pilot.
        k.quad(
                new float[] {-sill, dashY, z0},
                new float[] {sill, dashY, z0},
                new float[] {sill, y1, z1},
                new float[] {-sill, y1, z1},
                frame);
        k.quad(
                new float[] {-sill, y1, z1},
                new float[] {sill, y1, z1},
                new float[] {sill * 1.22f, y1 - .05f, .2f},
                new float[] {-sill * 1.22f, y1 - .05f, .2f},
                deck);
        // Screens sit a hair above the panel. u runs across it from -1 to 1, v down it from 0 to 1.
        Panel on = new Panel(k, sill, dashY, y1, z0, z1);
        // Center: the scope.
        on.box(-.27f, .12f, .27f, .92f, .001f, bezel);
        on.box(-.25f, .17f, .25f, .87f, .002f, glass);
        on.frame(-.17f, .28f, .17f, .76f, cyan);
        on.frame(-.085f, .4f, .085f, .64f, cyan);
        on.box(-.004f, .22f, .004f, .82f, .003f, cyan);
        on.box(-.22f, .505f, .22f, .535f, .003f, cyan);
        for (int e = -1; e <= 1; e += 2) {
            float u0 = e < 0 ? -.84f : .36f, u1 = u0 + .48f;
            on.box(u0, .16f, u1, .84f, .001f, bezel);
            on.box(u0 + .02f, .2f, u1 - .02f, .8f, .002f, glass);
            float[] col = e < 0 ? cyan : amber;
            float[] len = e < 0 ? new float[] {.34f, .24f, .4f, .16f, .3f} : new float[] {.2f, .38f, .28f, .4f, .12f};
            // Status bars
            for (int i = 0; i < 5; i++) {
                on.box(u0 + .05f, .27f + i * .1f, u0 + .05f + len[i], .31f + i * .1f, .003f, col);
            }
            // A ready lamp either side of the scope
            on.box(e * .31f - .012f, .44f, e * .31f + .012f, .56f, .003f, green);
        }
        return k.build();
    }
}
