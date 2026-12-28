package io.github.lionblaze55.cobaltwing.render;

import static android.opengl.GLES30.*;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import io.github.lionblaze55.cobaltwing.core.V3;

/** Thin OpenGL ES 3 layer: shaders, static meshes, and the two dynamic batches. */
public final class Gfx {
    private Gfx() {}

    // ---- Shaders --------------------------------------------------------------------------
    static final String LIT_VS = "#version 300 es\n"
        + "layout(location=0) in vec3 aPos;\nlayout(location=1) in vec3 aNor;\nlayout(location=2) in vec4 aCol;\n"
        + "uniform mat4 uVP;\nuniform mat4 uM;\nout vec3 vN;\nout vec3 vW;\nout vec4 vC;\n"
        + "void main(){ vec4 w=uM*vec4(aPos,1.0); vW=w.xyz; vN=mat3(uM)*aNor; vC=aCol; gl_Position=uVP*w; }\n";
    static final String LIT_FS = "#version 300 es\nprecision highp float;\n" // World coordinates overflow mediump on many phone GPUs.
       
        + "in vec3 vN;\nin vec3 vW;\nin vec4 vC;\nout vec4 oC;\n"
        + "uniform vec3 uSun;\nuniform vec3 uSunCol;\nuniform vec3 uAmb;\nuniform vec3 uCam;\nuniform vec3 uFogCol;\nuniform float uFog;\nuniform vec3 uTint;\nuniform vec3 uFlash;\nuniform vec3 uRim;\n"
        + "void main(){ vec3 n=normalize(vN); vec3 v=normalize(uCam-vW); float d=max(dot(n,uSun),0.0);\n"
        + " vec3 h=normalize(uSun+v); float s=pow(max(dot(n,h),0.0),36.0)*0.8;\n"
        + " float rim=pow(1.0-max(dot(n,v),0.0),3.0)*0.35;\n"
        + " vec3 base=vC.rgb*uTint; vec3 c=base*(uAmb+uSunCol*d)+base*uAmb*max(dot(n,-uSun),0.0)*0.9+uSunCol*s*(0.3+d)+uAmb*rim+uRim*pow(1.0-max(dot(n,v),0.0),2.2)+base*vC.a*1.6+uFlash;\n"
        + " c=vec3(1.0)-exp(-c*1.25); float dist=length(uCam-vW); float f=exp(-uFog*dist); c=mix(uFogCol,c,f); oC=vec4(c,1.0); }\n";
    static final String UNLIT_VS = "#version 300 es\n"
        + "layout(location=0) in vec3 aPos;\nlayout(location=1) in vec3 aNor;\nlayout(location=2) in vec4 aCol;\n"
        + "uniform mat4 uVP;\nout vec4 vC;\n"
        + "void main(){ vC=aCol; gl_Position=uVP*vec4(aPos,1.0); gl_PointSize=max(1.0,aNor.x); }\n";
    static final String UNLIT_FS = "#version 300 es\nprecision mediump float;\nin vec4 vC;\nout vec4 oC;\n"
        + "void main(){ oC=vC; }\n";
    static final String GLOW_VS = "#version 300 es\n"
        + "layout(location=0) in vec3 aPos;\nlayout(location=1) in vec2 aUv;\nlayout(location=2) in vec4 aCol;\n"
        + "uniform mat4 uVP;\nout vec2 vUv;\nout vec4 vC;\n"
        + "void main(){ vUv=aUv; vC=aCol; gl_Position=uVP*vec4(aPos,1.0); }\n";
    static final String GLOW_FS = "#version 300 es\nprecision mediump float;\nin vec2 vUv;\nin vec4 vC;\nout vec4 oC;\n"
        + "void main(){ float d=length(vUv); float a=max(1.0-d,0.0); a=a*a; if(vC.a<0.0){ a=smoothstep(0.82,0.92,d)*smoothstep(1.0,0.94,d); oC=vec4(vC.rgb*a*-vC.a,1.0); return; } oC=vec4(vC.rgb*vC.a*(a+a*a*a*2.0),1.0); }\n";
    static final String UI_VS = "#version 300 es\n"
        + "layout(location=0) in vec2 aPos;\nlayout(location=1) in vec4 aCol;\n"
        + "uniform vec2 uScale;\nout vec4 vC;\n"
        + "void main(){ vC=aCol; gl_Position=vec4(aPos.x*uScale.x-1.0,1.0-aPos.y*uScale.y,0.0,1.0); }\n";
    static final String UI_FS = UNLIT_FS;

    public static String[][] allShaders() {
        return new String[][]{{"lit", LIT_VS, LIT_FS}, {"unlit", UNLIT_VS, UNLIT_FS}, {"glow", GLOW_VS, GLOW_FS}, {"ui", UI_VS, UI_FS}};
    }

    public static int program(String vs, String fs) {
        int p = glCreateProgram();
        int v = shader(GL_VERTEX_SHADER, vs), f = shader(GL_FRAGMENT_SHADER, fs);
        glAttachShader(p, v); glAttachShader(p, f); glLinkProgram(p);
        int[] ok = new int[1];
        glGetProgramiv(p, GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException("Program link failed: " + glGetProgramInfoLog(p));
        return p;
    }

    private static int shader(int type, String src) {
        int s = glCreateShader(type);
        glShaderSource(s, src); glCompileShader(s);
        int[] ok = new int[1];
        glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException("Shader compile failed: " + glGetShaderInfoLog(s));
        return s;
    }

    static FloatBuffer floats(int n) { return ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer(); }

    // ---- Static mesh: pos3 normal3 color4 --------------------------------------------------
    /** For the model viewer in tools: holds on to the last mesh built. */
    static boolean keep; static float[] kept;

    public static final class Mesh {
        final int vao, vbo, count, mode; public float radius;
        Mesh(float[] data, int n, int mode) {
            this.mode = mode;
            if (keep) kept = java.util.Arrays.copyOf(data, n);
            count = n / 10;
            int[] id = new int[1];
            glGenVertexArrays(1, id, 0); vao = id[0];
            glGenBuffers(1, id, 0); vbo = id[0];
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            FloatBuffer fb = floats(n); fb.put(data, 0, n); fb.position(0);
            glBufferData(GL_ARRAY_BUFFER, n * 4, fb, GL_STATIC_DRAW);
            glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 40, 0);
            glEnableVertexAttribArray(1); glVertexAttribPointer(1, 3, GL_FLOAT, false, 40, 12);
            glEnableVertexAttribArray(2); glVertexAttribPointer(2, 4, GL_FLOAT, false, 40, 24);
            glBindVertexArray(0);
            for (int i = 0; i + 2 < n; i += 10) radius = Math.max(radius, (float) Math.sqrt(data[i] * data[i] + data[i + 1] * data[i + 1] + data[i + 2] * data[i + 2]));
        }
        void draw() { glBindVertexArray(vao); glDrawArrays(mode, 0, count); }
        void free() { glDeleteBuffers(1, new int[]{vbo}, 0); glDeleteVertexArrays(1, new int[]{vao}, 0); }
    }

    // ---- Dynamic batch used for glows and for the 2D interface -----------------------------
    static final class Batch {
        final int vao, vbo, floatsPerVertex; final float[] data; int n; final FloatBuffer fb;
        Batch(int maxVerts, int[] sizes) {
            int fp = 0;
            for (int s : sizes) fp += s;
            floatsPerVertex = fp;
            data = new float[maxVerts * fp];
            fb = floats(data.length);
            int[] id = new int[1];
            glGenVertexArrays(1, id, 0); vao = id[0];
            glGenBuffers(1, id, 0); vbo = id[0];
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            glBufferData(GL_ARRAY_BUFFER, data.length * 4, null, GL_DYNAMIC_DRAW);
            int off = 0;
            for (int i = 0; i < sizes.length; i++) {
                glEnableVertexAttribArray(i);
                glVertexAttribPointer(i, sizes[i], GL_FLOAT, false, fp * 4, off * 4);
                off += sizes[i];
            }
            glBindVertexArray(0);
        }
        boolean room(int verts) { return n + verts * floatsPerVertex <= data.length; }
        void flush() {
            if (n == 0) return;
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            fb.clear(); fb.put(data, 0, n); fb.position(0);
            glBufferSubData(GL_ARRAY_BUFFER, 0, n * 4, fb);
            glDrawArrays(GL_TRIANGLES, 0, n / floatsPerVertex);
            n = 0;
        }
    }

    // ---- Matrices (column major) -----------------------------------------------------------
    public static void perspective(float[] m, float fovY, float aspect, float near, float far) {
        float f = 1f / (float) Math.tan(fovY / 2);
        java.util.Arrays.fill(m, 0);
        m[0] = f / aspect; m[5] = f; m[10] = (far + near) / (near - far); m[11] = -1; m[14] = 2 * far * near / (near - far);
    }

    /** View matrix from a camera position and basis vectors. */
    public static void view(float[] m, V3 p, V3 right, V3 up, V3 fwd) {
        m[0] = right.x; m[4] = right.y; m[8] = right.z; m[12] = -right.dot(p);
        m[1] = up.x; m[5] = up.y; m[9] = up.z; m[13] = -up.dot(p);
        m[2] = -fwd.x; m[6] = -fwd.y; m[10] = -fwd.z; m[14] = fwd.dot(p);
        m[3] = 0; m[7] = 0; m[11] = 0; m[15] = 1;
    }

    public static void mul(float[] o, float[] a, float[] b) {
        for (int c = 0; c < 4; c++) for (int r = 0; r < 4; r++) {
            o[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3];
        }
    }
}
