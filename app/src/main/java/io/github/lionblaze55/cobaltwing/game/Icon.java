package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.render.Ui;

/** The small pictures on buttons, as strokes on a grid from -8 to 8: x and y of one end, then of the other. */
enum Icon {
    /** A pencil. */
    RENAME(
            -7, 7, -5.5f, 2.5f, -7, 7, -2.5f, 5.5f, -5.5f, 2.5f, 4, -7, -2.5f, 5.5f, 7, -4, 4, -7, 7, -4, 1.5f, -4.5f,
            4.5f, -1.5f),
    /** Two sheets, one behind the other. */
    DUPLICATE(
            -7, -3, 3, -3, 3, -3, 3, 7, 3, 7, -7, 7, -7, 7, -7, -3, -3, -7, 7, -7, 7, -7, 7, 3, -3, -7, -3, -5, 5, 3, 7,
            3),
    /** A trash can. */
    DELETE(
            -7, -5, 7, -5, -2.5f, -7.5f, 2.5f, -7.5f, -5, -5, -4, 7.5f, 5, -5, 4, 7.5f, -4, 7.5f, 4, 7.5f, -1.5f, -1.5f,
            -1.5f, 4, 1.5f, -1.5f, 1.5f, 4);

    private final float[] strokes;

    Icon(float... strokes) {
        this.strokes = strokes;
    }

    void draw(Ui ui, float x, float y, float scale, int color, float a) {
        for (int i = 0; i < strokes.length; i += 4) {
            ui.line(
                    x + strokes[i] * scale,
                    y + strokes[i + 1] * scale,
                    x + strokes[i + 2] * scale,
                    y + strokes[i + 3] * scale,
                    1.3f,
                    color,
                    a);
        }
    }
}
