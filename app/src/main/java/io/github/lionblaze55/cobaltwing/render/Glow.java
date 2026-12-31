package io.github.lionblaze55.cobaltwing.render;

import static android.opengl.GLES30.*;

import io.github.lionblaze55.cobaltwing.core.V3;

/**
 * Draws light: soft sprites, hoops and beams that add to the picture. They gather in one batch between begin and end.
 */
public final class Glow {
    private final Scene scene;
    private final Gfx.Batch batch = new Gfx.Batch(48000, new int[] {3, 2, 4});
    private final int program = Gfx.program("glow.vert", "glow.frag"), uVP = glGetUniformLocation(program, "uVP");

    /** The points of a circle in this many sides, x and y after each other. Every engine draws dozens of them. */
    private final float[][] circles = new float[64][];

    Glow(Scene scene) {
        this.scene = scene;
    }

    /** Sprites and beams from here on add their light to the picture. They are drawn by endGlow. */
    void begin() {
        glUseProgram(program);
        glUniformMatrix4fv(uVP, 1, false, scene.camera.vp, 0);
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE);
    }

    void end() {
        batch.flush();
        glDisable(GL_BLEND);
    }

    /** One corner of a triangle. */
    private void corner(float x, float y, float z, float u, float v, float r, float g, float b, float a) {
        float[] d = batch.data;
        int n = batch.n;
        d[n] = x;
        d[n + 1] = y;
        d[n + 2] = z;
        d[n + 3] = u;
        d[n + 4] = v;
        d[n + 5] = r;
        d[n + 6] = g;
        d[n + 7] = b;
        d[n + 8] = a;
        batch.n = n + 9;
    }

    /** Camera-facing soft sprite. a<0 draws a thin ring instead of a soft disc. */
    public void sprite(float x, float y, float z, float size, float r, float g, float b, float a) {
        if (!batch.room(6)) {
            return;
        }
        float rx = scene.camera.right.x * size, ry = scene.camera.right.y * size, rz = scene.camera.right.z * size;
        float ux = scene.camera.up.x * size, uy = scene.camera.up.y * size, uz = scene.camera.up.z * size;
        corner(x - rx - ux, y - ry - uy, z - rz - uz, -1, -1, r, g, b, a);
        corner(x + rx - ux, y + ry - uy, z + rz - uz, 1, -1, r, g, b, a);
        corner(x + rx + ux, y + ry + uy, z + rz + uz, 1, 1, r, g, b, a);
        corner(x - rx - ux, y - ry - uy, z - rz - uz, -1, -1, r, g, b, a);
        corner(x + rx + ux, y + ry + uy, z + rz + uz, 1, 1, r, g, b, a);
        corner(x - rx + ux, y - ry + uy, z - rz + uz, -1, 1, r, g, b, a);
    }

    /** The points of a circle with so many sides, worked out once. */
    private float[] circle(int sides) {
        if (circles[sides] == null) {
            float[] c = circles[sides] = new float[2 * sides + 2];
            for (int j = 0; j <= sides; j++) {
                double t = j * 2 * Math.PI / sides;
                c[2 * j] = (float) Math.cos(t);
                c[2 * j + 1] = (float) Math.sin(t);
            }
        }
        return circles[sides];
    }

    /** A glowing hoop around the axes ax and ay. Each piece faces the camera, so it shows from any side. */
    void ring(
            float cx,
            float cy,
            float cz,
            V3 ax,
            V3 ay,
            float rad,
            float w,
            float r,
            float g,
            float b,
            float al,
            int sides) {
        if (!batch.room(sides * 6)) {
            return;
        }
        float px = cx + ax.x * rad, py = cy + ax.y * rad, pz = cz + ax.z * rad;
        float[] around = circle(sides);
        for (int j = 1; j <= sides; j++) {
            float c = around[2 * j] * rad, sn = around[2 * j + 1] * rad;
            float qx = cx + ax.x * c + ay.x * sn, qy = cy + ax.y * c + ay.y * sn, qz = cz + ax.z * c + ay.z * sn;
            // Sideways is at right angles to both the piece and the line of sight. The ends overlap a little to hide
            // the joints.
            float dx = qx - px,
                    dy = qy - py,
                    dz = qz - pz,
                    vx = scene.camera.pos.x - px,
                    vy = scene.camera.pos.y - py,
                    vz = scene.camera.pos.z - pz;
            float sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx;
            float l = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (l > 1e-6f) {
                sx *= w / l;
                sy *= w / l;
                sz *= w / l;
                float ex = dx * .12f, ey = dy * .12f, ez = dz * .12f;
                float x0 = px - ex, y0 = py - ey, z0 = pz - ez, x1 = qx + ex, y1 = qy + ey, z1 = qz + ez;
                corner(x0 - sx, y0 - sy, z0 - sz, 0, -1, r, g, b, al);
                corner(x1 - sx, y1 - sy, z1 - sz, 0, -1, r, g, b, al);
                corner(x1 + sx, y1 + sy, z1 + sz, 0, 1, r, g, b, al);
                corner(x0 - sx, y0 - sy, z0 - sz, 0, -1, r, g, b, al);
                corner(x1 + sx, y1 + sy, z1 + sz, 0, 1, r, g, b, al);
                corner(x0 + sx, y0 + sy, z0 + sz, 0, 1, r, g, b, al);
            }
            px = qx;
            py = qy;
            pz = qz;
        }
    }

    /** Glowing beam from a to b, facing the camera. */
    void beam(V3 a, V3 b, float w, float r, float g, float bl, float al) {
        if (!batch.room(6)) {
            return;
        }
        // Sideways: at right angles to the beam and the line of sight. Plain numbers, since there are hundreds of these
        // a frame.
        float dx = b.x - a.x,
                dy = b.y - a.y,
                dz = b.z - a.z,
                vx = scene.camera.pos.x - a.x,
                vy = scene.camera.pos.y - a.y,
                vz = scene.camera.pos.z - a.z;
        float sx = dy * vz - dz * vy,
                sy = dz * vx - dx * vz,
                sz = dx * vy - dy * vx,
                l = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (l < 1e-6f) {
            sx = 0;
            sy = 0;
            sz = -w;
        } else {
            sx = sx / l * w;
            sy = sy / l * w;
            sz = sz / l * w;
        }
        // uv.y runs across the beam, uv.x stays near 0 so the falloff is purely sideways.
        corner(a.x - sx, a.y - sy, a.z - sz, 0, -1, r, g, bl, al);
        corner(b.x - sx, b.y - sy, b.z - sz, 0, -1, r, g, bl, al);
        corner(b.x + sx, b.y + sy, b.z + sz, 0, 1, r, g, bl, al);
        corner(a.x - sx, a.y - sy, a.z - sz, 0, -1, r, g, bl, al);
        corner(b.x + sx, b.y + sy, b.z + sz, 0, 1, r, g, bl, al);
        corner(a.x + sx, a.y + sy, a.z + sz, 0, 1, r, g, bl, al);
    }
}
