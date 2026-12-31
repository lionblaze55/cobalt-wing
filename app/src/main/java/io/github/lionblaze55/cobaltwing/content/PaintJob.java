package io.github.lionblaze55.cobaltwing.content;

/**
 * A paint job, earned with medal points. Lamps, engine glow and edge light always keep the team's color. A trim or hull
 * of null keeps the squadron's own color.
 */
public record PaintJob(String name, int points, float[] trim, float[] hull) {
    public static final PaintJob[] ALL = {
        new PaintJob("SQUADRON", 0, null, null),
        new PaintJob("JADE", 3, color(.03f, .46f, .27f), null),
        new PaintJob("AMBER", 8, color(.86f, .43f, .03f), null),
        new PaintJob("VIOLET", 14, color(.36f, .12f, .72f), null),
        new PaintJob("ONYX", 21, color(.62f, .66f, .72f), color(.12f, .13f, .16f)),
        new PaintJob("SANDSTORM", 29, color(.30f, .17f, .08f), color(.66f, .54f, .36f)),
        new PaintJob("GOLD", 38, color(.10f, .10f, .13f), color(.86f, .60f, .16f)),
    };

    /** Gold in every tutorial and mission. */
    public static final int MOST_POINTS = 54;

    /** Bronze is worth 1, silver 2 and gold 3. Free flight has no medal. */
    public static int medalPoints(int[] medals) {
        int n = 0;
        for (int i = 1; i < medals.length; i++) {
            n += medals[i];
        }
        return n;
    }

    private static float[] color(float r, float g, float b) {
        return new float[] {r, g, b};
    }
}
