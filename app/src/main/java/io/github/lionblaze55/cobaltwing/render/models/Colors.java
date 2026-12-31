package io.github.lionblaze55.cobaltwing.render.models;

import static io.github.lionblaze55.cobaltwing.render.models.Kit.c;
import static io.github.lionblaze55.cobaltwing.render.models.Kit.lit;

/**
 * What everything bigger than a fighter is painted with. Each color is red, green, blue and how much it glows, from 0 to
 * 1 or a little over. Kit.c makes a plain one and Kit.lit a glowing one. The fighters have theirs in Palette.
 */
final class Colors {
    private Colors() {}

    // ---- Your side: off-white and cobalt over dark machinery, with amber where hands and cranes go ----

    static final float[] WHITE = c(.60f, .63f, .68f),
            WHITE2 = c(.42f, .45f, .51f),
            STEEL = c(.23f, .25f, .30f),
            STEEL2 = c(.15f, .165f, .20f),
            BLACK = c(.06f, .065f, .08f);
    static final float[] COBALT = c(.10f, .24f, .60f),
            COBALT2 = c(.07f, .15f, .38f),
            AMBER = c(.66f, .38f, .09f),
            GLASS = lit(.45f, .85f, 1.35f),
            WARM = lit(1.5f, 1.15f, .75f),
            RED = {1.4f, .15f, .08f, 1},
            DRIVE = lit(.35f, .8f, 1.6f);

    /** What Machinery.field paints with on your side. The order is the same as in HOLLOW. */
    static final float[][] OURS = {STEEL, STEEL2, STEEL2, BLACK, WHITE2, COBALT2, {.9f, .55f, .2f, .5f}};

    // ---- The Hollow: dark plate, blood-red armor and edges that glow ----

    static final float[] PLATE = c(.21f, .20f, .25f),
            PLATE2 = c(.145f, .14f, .18f),
            DECK = c(.10f, .10f, .125f),
            DARK = c(.05f, .05f, .065f);
    static final float[] ARMOR = c(.38f, .13f, .16f), ARMOR2 = c(.25f, .09f, .12f);
    static final float[] EMBER = {1.25f, .12f, .04f, .8f},
            LAMP = lit(1.5f, 1.1f, .7f),
            SLIT = {.9f, .14f, .05f, .6f},
            HOT = lit(1.6f, .75f, .3f),
            CUT = {1.1f, .4f, .1f, .7f};

    /**
     * What Machinery.field paints with, once Kit.pal is set to it: two shades of plate, deck, dark, pipes and armor, and
     * the heat in the gaps.
     */
    static final float[][] HOLLOW = {PLATE, PLATE2, DECK, DARK, ARMOR, ARMOR2, SLIT};

    /** Outlines for Kit.shell: the hull (an armored belt over a sloped belly), a ridge, and a blade's edge. */
    static final float[][] HULL = {{1, 1}, {1, 0}, {.7f, -1}},
            RIDGE = {{.62f, 1}, {1, .2f}, {1, -1}},
            TIER = {{.8f, 1}, {1, .6f}, {1, -1}},
            EDGE = {{.25f, 1}, {1, .1f}, {1, -.3f}, {.3f, -1}};
}
