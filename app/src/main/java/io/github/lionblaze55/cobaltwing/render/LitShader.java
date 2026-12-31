package io.github.lionblaze55.cobaltwing.render;

import static android.opengl.GLES30.*;

import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.V3;

/** The shader for everything solid: one sun, a base light, fog, and a few looks set per object. See lit.frag. */
final class LitShader {
    private final int program = Gfx.program("lit.vert", "lit.frag");
    private final int uVP = uniform("uVP"), uM = uniform("uM");
    private final int uSun = uniform("uSun"), uSunCol = uniform("uSunCol"), uAmb = uniform("uAmb");
    private final int uCam = uniform("uCam"), uFogCol = uniform("uFogCol"), uFog = uniform("uFog");
    private final int uTint = uniform("uTint"), uFlash = uniform("uFlash"), uRim = uniform("uRim");
    private final int uHull = uniform("uHull"), uGrain = uniform("uGrain");
    private final float[] model = new float[16];

    private int uniform(String name) {
        return glGetUniformLocation(program, name);
    }

    /** Starts drawing with an arena's light, and every look at its default. */
    void begin(Env e, float[] vp, V3 eye, float lightning) {
        glUseProgram(program);
        projection(vp);
        V3 sun = new V3(e.sunDir[0], e.sunDir[1], e.sunDir[2]).norm();
        sunDirection(sun);
        float l = 1 + lightning * 1.6f;
        sunColor(e.sun[0] * l, e.sun[1] * l, e.sun[2] * l);
        if (e.ground) {
            ambient(.42f, .30f, .22f);
        } else if (e.fog > 0) {
            ambient(.24f + e.fogCol[0] * .4f, .22f + e.fogCol[1] * .4f, .26f + e.fogCol[2] * .4f);
        } else {
            ambient(.16f + e.skyA[0] * .35f, .17f + e.skyA[1] * .35f, .22f + e.skyA[2] * .35f);
        }
        glUniform3f(uCam, eye.x, eye.y, eye.z);
        glUniform3f(
                uFogCol, e.fogCol[0] + lightning * .3f, e.fogCol[1] + lightning * .35f, e.fogCol[2] + lightning * .45f);
        fog(e.fog);
        hull(0);
        rim(0, 0, 0);
        flash(0, 0, 0);
        tint(1, 1, 1);
    }

    void projection(float[] vp) {
        glUniformMatrix4fv(uVP, 1, false, vp, 0);
    }

    void sunDirection(V3 to) {
        glUniform3f(uSun, to.x, to.y, to.z);
    }

    void sunColor(float r, float g, float b) {
        glUniform3f(uSunCol, r, g, b);
    }

    void ambient(float r, float g, float b) {
        glUniform3f(uAmb, r, g, b);
    }

    void fog(float density) {
        glUniform1f(uFog, density);
    }

    /** Multiplies the mesh's own colors. */
    void tint(float r, float g, float b) {
        glUniform3f(uTint, r, g, b);
    }

    /** Added on top, for hits and damage. */
    void flash(float r, float g, float b) {
        glUniform3f(uFlash, r, g, b);
    }

    /** A light along the edges. */
    void rim(float r, float g, float b) {
        glUniform3f(uRim, r, g, b);
    }

    /** Armor panels and lit windows, for big hulls. 0 is off. */
    void hull(float amount) {
        glUniform1f(uHull, amount);
    }

    /** How big the hull's panels are against the mesh. */
    void grain(float scale) {
        glUniform1f(uGrain, scale);
    }

    void place(Quat rot, V3 pos, float scale) {
        rot.toMat4(model, pos, scale);
        glUniformMatrix4fv(uM, 1, false, model, 0);
    }

    void draw(Gfx.Mesh m, Quat rot, V3 pos, float scale) {
        place(rot, pos, scale);
        m.draw();
    }
}
