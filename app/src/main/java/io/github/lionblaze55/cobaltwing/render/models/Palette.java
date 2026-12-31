package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Kit.c;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.lit;

import io.github.lionblaze55.cobaltwing.content.PaintJob;

/** The colors a ship is built from. */
final class Palette {
    /** The hull, and its bellies and shadowed panels. */
    final float[] HULL, SHADE;
    /** Seams and machinery, and the housings around it. On the Hollow the housings are blood-red armor. */
    final float[] DARK, METAL;
    /** Team colors, or those of a paint job, and the glow of lamps and engines. */
    final float[] PAINT, GLOW;
    /** Metal that has been hot, and warning marks. */
    final float[] HOT, MARK;
    /** The Hollow's glowing edges, and canopies. */
    final float[] EDGE, GLASS;

    Palette(boolean hollow, boolean red, PaintJob job) {
        float[] hull = job.hull(), trim = job.trim();
        if (hollow) {
            HULL = c(.25f, .235f, .29f);
            SHADE = c(.13f, .125f, .16f);
        } else if (hull != null) {
            HULL = c(hull[0], hull[1], hull[2]);
            SHADE = c(hull[0] * .5f, hull[1] * .5f, hull[2] * .52f);
        } else {
            HULL = c(.80f, .83f, .88f);
            SHADE = c(.40f, .44f, .51f);
        }
        DARK = hollow ? c(.05f, .05f, .065f) : c(.10f, .11f, .14f);
        METAL = hollow ? c(.34f, .13f, .16f) : c(.22f, .24f, .29f);
        if (trim != null) {
            PAINT = c(trim[0], trim[1], trim[2]);
        } else {
            PAINT = red ? c(.80f, .10f, .08f) : c(.05f, .25f, .88f);
        }
        GLOW = red ? lit(1.5f, .20f, .07f) : lit(.30f, .85f, 1.5f);
        HOT = c(.34f, .25f, .2f);
        MARK = c(.92f, .56f, .1f);
        EDGE = new float[] {1.25f, .10f, .04f, .75f};
        GLASS = hollow ? lit(1.4f, .22f, .08f) : new float[] {.05f, .10f, .17f, .2f};
    }
}
