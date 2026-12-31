package io.github.lionblaze55.cobaltwing.render.models;

/** Picks the color {r, g, b, glow} of a face from where its middle is. */
interface Paint {
    float[] at(float x, float y, float z);
}
