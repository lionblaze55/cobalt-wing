package io.github.lionblaze55.cobaltwing.render;

import static android.opengl.GLES30.*;

import io.github.lionblaze55.cobaltwing.core.V3;
import java.util.Arrays;

/**
 * Planets. Each is painted once by a shader, as seen from where it will be looked at, into a picture that is then drawn
 * like any other. That affords continents, craters, clouds and shadows at the screen's full sharpness for the price of
 * one texture. The sky's planet never moves against the stars, so one picture of it is always right.
 */
public final class Planets {
    public static final int NONE = 0, EARTH = 1, SATURN = 2, MOON = 3, MARS = 4, VIOLET = 5, HOLLOW = 6, TITAN = 7;

    /** The shader that paints a planet into a texture, and the one that shows the picture. */
    private int bakeP;

    private final int picP, uVP, uFade;
    private final Gfx.Batch quad = new Gfx.Batch(6, new int[] {3, 2});
    private Gfx.Mesh square;
    /** The pictures for the map by planet, and the one in the sky. 0 is none. */
    private final int[] icon = new int[8];

    private int sky;
    /** How big the one in the sky is, where it hangs, and which way its picture is turned. */
    private float skyHalf;

    private final V3 skyDir = new V3(), skyRight = new V3(), skyUp = new V3();
    /** The size of the screen, to go back to after painting. */
    int pxW = 16, pxH = 16;

    /** The two triangles of a square. */
    private static final float[][] CORNERS = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};

    /** The matrix for the map. */
    private final float[] flat = new float[16];
    /** The planet painted in this frame, or -1. More than one would make the map stutter when it opens. */
    private int lastBaked = -1;

    Planets() {
        picP = Gfx.program("picture.vert", "picture.frag");
        uVP = glGetUniformLocation(picP, "uVP");
        uFade = glGetUniformLocation(picP, "uFade");
    }

    // ---- Painting one ----

    /** Readies the planet in an arena's sky, or none. */
    void load(int kind, V3 sun) {
        if (sky != 0) {
            glDeleteTextures(1, new int[] {sky}, 0);
            sky = 0;
        }
        if (kind == NONE) {
            return;
        }
        // Where it hangs, how many of its radii away it is, and which way its north points.
        skyDir.set((kind == EARTH
                        ? new V3(.15f, -.75f, -.65f)
                        : kind == SATURN ? new V3(-.6f, -.12f, -.8f) : new V3(-.85f, .04f, -.36f))
                .norm());
        float dist = kind == EARTH ? 30 / 19f : kind == SATURN ? 30 / 10.5f : 30 / 8f,
                reach = kind == EARTH ? 1.14f : kind == SATURN ? 2.46f : 1.03f;
        V3 axis = kind == SATURN ? new V3(-.34f, .90f, .26f).norm() : new V3(.45f, .55f, -.70f).norm();
        skyRight.set(skyDir.cross(new V3(0, 1, 0)).norm());
        skyUp.set(skyRight.cross(skyDir).norm());
        skyHalf = (float) Math.tan(Math.asin(Math.min(.97f, reach / dist)));
        sky = bake(kind, 1536, dist, skyHalf, skyDir, skyRight, skyUp, sun, axis, false);
    }

    /** Paints one planet. half is how much the picture spans: the tangent of the angle from its middle to its edge. */
    private int bake(
            int kind, int size, float dist, float half, V3 dir, V3 right, V3 up, V3 sun, V3 axis, boolean mip) {
        int[] tex = new int[1], fbo = new int[1];
        glGenTextures(1, tex, 0);
        glBindTexture(GL_TEXTURE_2D, tex[0]);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, size, size, 0, GL_RGBA, GL_UNSIGNED_BYTE, null);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, mip ? GL_LINEAR_MIPMAP_LINEAR : GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glGenFramebuffers(1, fbo, 0);
        glBindFramebuffer(GL_FRAMEBUFFER, fbo[0]);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex[0], 0);
        if (bakeP == 0) {
            bakeP = Gfx.program("planet.vert", "planet.frag");
        }
        if (square == null) {
            float[] q = new float[60];
            float[][] c = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
            for (int i = 0; i < 6; i++) {
                q[i * 10] = c[i][0];
                q[i * 10 + 1] = c[i][1];
            }
            square = new Gfx.Mesh(q, 60, GL_TRIANGLES);
        }
        glViewport(0, 0, size, size);
        glDisable(GL_BLEND);
        glDisable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE);
        glUseProgram(bakeP);
        // From up close there is more to see than one continent.
        set("uKind", kind);
        set("uDist", dist);
        set("uFine", mip ? 1 : 2.1f);
        set("uHalf", half);
        set("uPx", 2 * half * dist / size * 1.2f);
        set("uSun", sun);
        set("uDir", dir);
        set("uRight", right);
        set("uUp", up);
        set("uAxis", axis);
        square.draw();
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glDeleteFramebuffers(1, fbo, 0);
        glViewport(0, 0, pxW, pxH);
        if (mip) {
            glBindTexture(GL_TEXTURE_2D, tex[0]);
            glGenerateMipmap(GL_TEXTURE_2D);
        }
        return tex[0];
    }

    private void set(String n, float v) {
        glUniform1f(glGetUniformLocation(bakeP, n), v);
    }

    private void set(String n, V3 v) {
        glUniform3f(glGetUniformLocation(bakeP, n), v.x, v.y, v.z);
    }

    // ---- In the sky ----

    /** The planet of the place, far behind everything. */
    void drawSky(float[] skyVP) {
        if (sky == 0) {
            return;
        }
        for (float[] q : CORNERS) {
            float a = q[0] * skyHalf, b = q[1] * skyHalf;
            put(
                    (skyDir.x + skyRight.x * a + skyUp.x * b) * 30,
                    (skyDir.y + skyRight.y * a + skyUp.y * b) * 30,
                    (skyDir.z + skyRight.z * a + skyUp.z * b) * 30,
                    q[0] * .5f + .5f,
                    q[1] * .5f + .5f);
        }
        show(sky, skyVP, 1);
    }

    // ---- On the map ----

    /** Call once a frame before drawing icons: at most one new picture is painted in each. */
    public void newFrame() {
        lastBaked = -1;
    }

    /**
     * Draws a planet on a menu, in its units, with its middle at (x, y) and radius r. The menu must have been flushed.
     */
    public void drawIcon(Ui ui, int kind, float x, float y, float r, float fade) {
        float reach = kind == SATURN ? 2.46f : 1.2f, dist = 9;
        if (icon[kind] == 0) {
            if (lastBaked >= 0) {
                return;
            }
            lastBaked = kind;
            V3 axis = kind == SATURN ? new V3(-.36f, .85f, .38f).norm() : new V3(.3f, .93f, .2f).norm();
            icon[kind] = bake(
                    kind,
                    kind == SATURN ? 768 : 512,
                    dist,
                    reach / dist,
                    new V3(0, 0, -1),
                    new V3(1, 0, 0),
                    new V3(0, 1, 0),
                    new V3(-.62f, .42f, .66f).norm(),
                    axis,
                    true);
        }
        float s = r * reach;
        for (float[] q : CORNERS) {
            put(x + q[0] * s, y - q[1] * s, 0, q[0] * .5f + .5f, q[1] * .5f + .5f);
        }
        Arrays.fill(flat, 0);
        flat[0] = 2 / ui.w;
        flat[5] = -2 / ui.h;
        flat[10] = 1;
        flat[12] = -1;
        flat[13] = 1;
        flat[15] = 1;
        glDisable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE);
        glDepthMask(false);
        show(icon[kind], flat, fade);
    }

    // ---- Drawing the picture ----

    /** One corner of the picture: where it goes, and which part of the texture. */
    private void put(float x, float y, float z, float u, float v) {
        float[] d = quad.data;
        int n = quad.n;
        d[n] = x;
        d[n + 1] = y;
        d[n + 2] = z;
        d[n + 3] = u;
        d[n + 4] = v;
        quad.n = n + 5;
    }

    /** Draws what put has collected. */
    private void show(int tex, float[] m, float fade) {
        glUseProgram(picP);
        glUniformMatrix4fv(uVP, 1, false, m, 0);
        glUniform1f(uFade, fade);
        glBindTexture(GL_TEXTURE_2D, tex);
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        quad.flush();
        glDisable(GL_BLEND);
    }
}
