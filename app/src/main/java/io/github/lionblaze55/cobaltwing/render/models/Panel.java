package io.github.lionblaze55.cobaltwing.render.models;

/** Places flat pieces on the sloped dash panel. */
final class Panel {
    final Kit k;
    final float sill, y0, y1, z0, z1;

    Panel(Kit k, float sill, float y0, float y1, float z0, float z1) {
        this.k = k;
        this.sill = sill;
        this.y0 = y0;
        this.y1 = y1;
        this.z0 = z0;
        this.z1 = z1;
    }

    private float[] at(float u, float v, float lift) {
        // The panel leans back, so "above it" is up and toward the pilot.
        return new float[] {u * sill, y0 + (y1 - y0) * v + lift * .3f, z0 + (z1 - z0) * v + lift};
    }

    void box(float u0, float v0, float u1, float v1, float lift, float[] col) {
        k.quad(at(u0, v0, lift), at(u1, v0, lift), at(u1, v1, lift), at(u0, v1, lift), col);
    }

    void frame(float u0, float v0, float u1, float v1, float[] col) {
        float t = .006f, tv = .035f;
        box(u0, v0, u1, v0 + tv, .003f, col);
        box(u0, v1 - tv, u1, v1, .003f, col);
        box(u0, v0, u0 + t, v1, .003f, col);
        box(u1 - t, v0, u1, v1, .003f, col);
    }
}
