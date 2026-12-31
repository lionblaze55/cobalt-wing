package io.github.lionblaze55.cobaltwing.core;

/** Small mutable 3D vector. Forward is -Z, up is +Y, right is +X. */
public final class V3 {
    public float x, y, z;

    public V3() {}

    public V3(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public V3(V3 o) {
        x = o.x;
        y = o.y;
        z = o.z;
    }

    public V3 set(float a, float b, float c) {
        x = a;
        y = b;
        z = c;
        return this;
    }

    public V3 set(V3 o) {
        x = o.x;
        y = o.y;
        z = o.z;
        return this;
    }

    public V3 plus(V3 o) {
        return new V3(x + o.x, y + o.y, z + o.z);
    }

    public V3 minus(V3 o) {
        return new V3(x - o.x, y - o.y, z - o.z);
    }

    public V3 times(float s) {
        return new V3(x * s, y * s, z * s);
    }

    public V3 addScaled(V3 o, float s) {
        x += o.x * s;
        y += o.y * s;
        z += o.z * s;
        return this;
    }

    public float dot(V3 o) {
        return x * o.x + y * o.y + z * o.z;
    }

    public V3 cross(V3 o) {
        return new V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x);
    }

    public float len() {
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    public float dist(V3 o) {
        float a = x - o.x, b = y - o.y, c = z - o.z;
        return (float) Math.sqrt(a * a + b * b + c * c);
    }

    public float dist2(V3 o) {
        float a = x - o.x, b = y - o.y, c = z - o.z;
        return a * a + b * b + c * c;
    }

    /** How far along dir a place is from here. */
    public float along(V3 dir, V3 at) {
        return (at.x - x) * dir.x + (at.y - y) * dir.y + (at.z - z) * dir.z;
    }

    /** How straight dir points at a place as seen from here: 1 is dead on, -1 the other way. dir is 1 long. */
    public float aim(V3 at, V3 dir) {
        float a = at.x - x, b = at.y - y, c = at.z - z, l = (float) Math.sqrt(a * a + b * b + c * c);
        return l < 1e-6f ? -dir.z : a / l * dir.x + b / l * dir.y + c / l * dir.z;
    }

    public V3 norm() {
        float l = len();
        return l < 1e-6f ? new V3(0, 0, -1) : new V3(x / l, y / l, z / l);
    }

    public V3 lerpTo(V3 o, float t) {
        x += (o.x - x) * t;
        y += (o.y - y) * t;
        z += (o.z - z) * t;
        return this;
    }

    public static float clamp(float v, float a, float b) {
        return v < a ? a : (v > b ? b : v);
    }

    /** Squared distance from point p to segment a-b. */
    public static float segDist2(V3 a, V3 b, V3 p) {
        float dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
        float l2 = dx * dx + dy * dy + dz * dz;
        float t = l2 < 1e-6f ? 0 : clamp(((p.x - a.x) * dx + (p.y - a.y) * dy + (p.z - a.z) * dz) / l2, 0, 1);
        float cx = a.x + dx * t - p.x, cy = a.y + dy * t - p.y, cz = a.z + dz * t - p.z;
        return cx * cx + cy * cy + cz * cz;
    }
}
