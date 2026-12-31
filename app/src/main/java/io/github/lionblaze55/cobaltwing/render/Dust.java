package io.github.lionblaze55.cobaltwing.render;

import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;

/** A few drifting specks around the camera, which give a sense of speed in empty space. */
final class Dust {
    private final Scene scene;

    /** A few drifting specks around the camera give a sense of speed in empty space. */
    private final float[] specks = new float[90];

    private boolean scattered;

    /** Where the speck being drawn starts and ends. */
    private final V3 from = new V3(), to = new V3();

    Dust(Scene scene) {
        this.scene = scene;
    }

    /** Specks that rush past, so you can feel how fast you are. */
    void draw(Ship me) {
        if (me == null) {
            return;
        }
        if (!scattered) {
            for (int i = 0; i < specks.length; i++) {
                specks[i] = scene.rng.nextFloat() * 200;
            }
            scattered = true;
        }
        V3 v = me.vel.times(.022f);
        for (int i = 0; i < 30; i++) {
            float x = wrap(specks[i * 3] - scene.camera.pos.x),
                    y = wrap(specks[i * 3 + 1] - scene.camera.pos.y),
                    z = wrap(specks[i * 3 + 2] - scene.camera.pos.z);
            float fade = Math.max(0, 1 - (float) Math.sqrt(x * x + y * y + z * z) / 100f) * .55f;
            from.set(scene.camera.pos.x + x, scene.camera.pos.y + y, scene.camera.pos.z + z);
            to.set(from.x - v.x, from.y - v.y, from.z - v.z);
            if (fade > 0.01f) {
                scene.glow.beam(from, to, .22f, fade, fade, fade * 1.1f, 1);
            }
        }
    }

    /** The specks repeat every 200 meters, so there is always the same number around you. */
    private static float wrap(float v) {
        v = v % 200f;
        if (v < -100) {
            v += 200;
        } else if (v > 100) {
            v -= 200;
        }
        return v;
    }
}
