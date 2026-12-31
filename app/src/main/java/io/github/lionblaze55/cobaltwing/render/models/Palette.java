package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Kit.c;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.lit;

import io.github.lionblaze55.cobaltwing.content.PaintJob;

// ---- The ships -------------------------------------------------------------------------
/** The colors a ship is built from. */
final class Palette {
    final float[] W, S, D, M, P, G, H, A, E, GLASS;

    Palette(boolean hollow, boolean red, PaintJob job) {
        // Hull
        W = hollow
                ? c(.25f, .235f, .29f)
                : job.hull() != null ? c(job.hull()[0], job.hull()[1], job.hull()[2]) : c(.80f, .83f, .88f);
        // Shadowed panels and bellies
        S = hollow
                ? c(.13f, .125f, .16f)
                : job.hull() != null
                        ? c(job.hull()[0] * .5f, job.hull()[1] * .5f, job.hull()[2] * .52f)
                        : c(.40f, .44f, .51f);
        D = hollow ? c(.05f, .05f, .065f) : c(.10f, .11f, .14f); // Machinery and seams
        // Housings; on the Hollow, blood-red armor
        M = hollow ? c(.34f, .13f, .16f) : c(.22f, .24f, .29f);
        // Paint
        P = job.trim() != null
                ? c(job.trim()[0], job.trim()[1], job.trim()[2])
                : red ? c(.80f, .10f, .08f) : c(.05f, .25f, .88f);
        G = red ? lit(1.5f, .20f, .07f) : lit(.30f, .85f, 1.5f); // Lamps and engine glow
        H = c(.34f, .25f, .2f); // Metal that has been hot
        A = c(.92f, .56f, .1f); // Warning marks
        E = new float[] {1.25f, .10f, .04f, .75f}; // The Hollow's glowing edges
        GLASS = hollow ? lit(1.4f, .22f, .08f) : new float[] {.05f, .10f, .17f, .2f};
    }
}
