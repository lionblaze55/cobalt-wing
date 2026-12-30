package io.github.lionblaze55.cobaltwing.core;

/** Unit quaternion rotating local vectors into world space. */
public final class Quat {
    public float x, y, z, w = 1;

    public Quat() {}

    public Quat(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    public Quat(Quat o) {
        x = o.x;
        y = o.y;
        z = o.z;
        w = o.w;
    }

    public Quat set(Quat o) {
        x = o.x;
        y = o.y;
        z = o.z;
        w = o.w;
        return this;
    }

    public static Quat axis(float ax, float ay, float az, float ang) {
        float s = (float) Math.sin(ang / 2);
        return new Quat(ax * s, ay * s, az * s, (float) Math.cos(ang / 2));
    }

    public Quat mul(Quat q) {
        return new Quat(
                w * q.x + x * q.w + y * q.z - z * q.y,
                w * q.y - x * q.z + y * q.w + z * q.x,
                w * q.z + x * q.y - y * q.x + z * q.w,
                w * q.w - x * q.x - y * q.y - z * q.z);
    }

    public Quat normalize() {
        float l = (float) Math.sqrt(x * x + y * y + z * z + w * w);
        if (l < 1e-6f) {
            x = y = z = 0;
            w = 1;
            return this;
        }
        x /= l;
        y /= l;
        z /= l;
        w /= l;
        return this;
    }

    public Quat conj() {
        return new Quat(-x, -y, -z, w);
    }

    public V3 rot(float vx, float vy, float vz) {
        float tx = 2 * (y * vz - z * vy), ty = 2 * (z * vx - x * vz), tz = 2 * (x * vy - y * vx);
        return new V3(vx + w * tx + y * tz - z * ty, vy + w * ty + z * tx - x * tz, vz + w * tz + x * ty - y * tx);
    }

    public V3 rot(V3 v) {
        return rot(v.x, v.y, v.z);
    }

    public V3 forward() {
        return rot(0, 0, -1);
    }

    public V3 up() {
        return rot(0, 1, 0);
    }

    public V3 right() {
        return rot(1, 0, 0);
    }

    /** Normalized lerp along the short arc. */
    public Quat nlerp(Quat o, float t) {
        float d = x * o.x + y * o.y + z * o.z + w * o.w;
        float s = d < 0 ? -1 : 1;
        x += (o.x * s - x) * t;
        y += (o.y * s - y) * t;
        z += (o.z * s - z) * t;
        w += (o.w * s - w) * t;
        return normalize();
    }

    public static Quat yawPitchBank(float yaw, float pitch, float bank) {
        return axis(0, 1, 0, yaw)
                .mul(axis(1, 0, 0, pitch))
                .mul(axis(0, 0, 1, -bank))
                .normalize();
    }

    /** Column-major 4x4 model matrix. */
    public void toMat4(float[] m, V3 p, float s) {
        float xx = x * x,
                yy = y * y,
                zz = z * z,
                xy = x * y,
                xz = x * z,
                yz = y * z,
                wx = w * x,
                wy = w * y,
                wz = w * z;
        m[0] = (1 - 2 * (yy + zz)) * s;
        m[1] = 2 * (xy + wz) * s;
        m[2] = 2 * (xz - wy) * s;
        m[3] = 0;
        m[4] = 2 * (xy - wz) * s;
        m[5] = (1 - 2 * (xx + zz)) * s;
        m[6] = 2 * (yz + wx) * s;
        m[7] = 0;
        m[8] = 2 * (xz + wy) * s;
        m[9] = 2 * (yz - wx) * s;
        m[10] = (1 - 2 * (xx + yy)) * s;
        m[11] = 0;
        m[12] = p.x;
        m[13] = p.y;
        m[14] = p.z;
        m[15] = 1;
    }
}
