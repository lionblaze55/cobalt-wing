package io.github.lionblaze55.cobaltwing.render;

import static android.opengl.GLES30.*;

import io.github.lionblaze55.cobaltwing.core.Assets;
import io.github.lionblaze55.cobaltwing.core.V3;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Arrays;

/** Thin OpenGL ES 3 layer: shaders, static meshes, and the two dynamic batches. */
public final class Gfx {
    private Gfx() {}

    // ---- Shaders --------------------------------------------------------------------------

    /** Builds a program from two files in resources/shaders. */
    public static int program(String vertexFile, String fragmentFile) {
        int p = glCreateProgram();
        int v = shader(GL_VERTEX_SHADER, vertexFile), f = shader(GL_FRAGMENT_SHADER, fragmentFile);
        glAttachShader(p, v);
        glAttachShader(p, f);
        glLinkProgram(p);
        int[] ok = new int[1];
        glGetProgramiv(p, GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) {
            throw new RuntimeException("Program link failed: " + glGetProgramInfoLog(p));
        }
        return p;
    }

    private static int shader(int type, String file) {
        int s = glCreateShader(type);
        glShaderSource(s, Assets.text("shaders/" + file));
        glCompileShader(s);
        int[] ok = new int[1];
        glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            throw new RuntimeException("Shader " + file + " failed: " + glGetShaderInfoLog(s));
        }
        return s;
    }

    static FloatBuffer floats(int n) {
        return ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    // ---- Static mesh: pos3 normal3 color4 --------------------------------------------------
    /** For the model viewer in tools: holds on to the last mesh built. */
    static boolean keep;

    static float[] kept;

    public static final class Mesh {
        final int vao, vbo, count, mode;
        public float radius;

        public Mesh(float[] data, int n, int mode) {
            this.mode = mode;
            if (keep) {
                kept = Arrays.copyOf(data, n);
            }
            count = n / 10;
            int[] id = new int[1];
            glGenVertexArrays(1, id, 0);
            vao = id[0];
            glGenBuffers(1, id, 0);
            vbo = id[0];
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            FloatBuffer fb = floats(n);
            fb.put(data, 0, n);
            fb.position(0);
            glBufferData(GL_ARRAY_BUFFER, n * 4, fb, GL_STATIC_DRAW);
            glEnableVertexAttribArray(0);
            glVertexAttribPointer(0, 3, GL_FLOAT, false, 40, 0);
            glEnableVertexAttribArray(1);
            glVertexAttribPointer(1, 3, GL_FLOAT, false, 40, 12);
            glEnableVertexAttribArray(2);
            glVertexAttribPointer(2, 4, GL_FLOAT, false, 40, 24);
            glBindVertexArray(0);
            for (int i = 0; i + 2 < n; i += 10) {
                radius = Math.max(radius, (float)
                        Math.sqrt(data[i] * data[i] + data[i + 1] * data[i + 1] + data[i + 2] * data[i + 2]));
            }
        }

        public void draw() {
            glBindVertexArray(vao);
            glDrawArrays(mode, 0, count);
        }

        void free() {
            glDeleteBuffers(1, new int[] {vbo}, 0);
            glDeleteVertexArrays(1, new int[] {vao}, 0);
        }
    }

    // ---- Dynamic batch used for glows and for the 2D interface -----------------------------
    static final class Batch {
        final int vao, vbo, floatsPerVertex;
        final float[] data;
        int n;
        final FloatBuffer fb;

        Batch(int maxVerts, int[] sizes) {
            int fp = 0;
            for (int s : sizes) {
                fp += s;
            }
            floatsPerVertex = fp;
            data = new float[maxVerts * fp];
            fb = floats(data.length);
            int[] id = new int[1];
            glGenVertexArrays(1, id, 0);
            vao = id[0];
            glGenBuffers(1, id, 0);
            vbo = id[0];
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            int off = 0;
            for (int i = 0; i < sizes.length; i++) {
                glEnableVertexAttribArray(i);
                glVertexAttribPointer(i, sizes[i], GL_FLOAT, false, fp * 4, off * 4);
                off += sizes[i];
            }
            glBindVertexArray(0);
        }

        boolean room(int verts) {
            return n + verts * floatsPerVertex <= data.length;
        }

        void flush() {
            if (n == 0) {
                return;
            }
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            fb.clear();
            fb.put(data, 0, n);
            fb.position(0);
            // Fresh memory each time: the GPU may still be drawing from the last.
            glBufferData(GL_ARRAY_BUFFER, n * 4, fb, GL_STREAM_DRAW);
            glDrawArrays(GL_TRIANGLES, 0, n / floatsPerVertex);
            n = 0;
        }
    }

    // ---- Matrices (column major) -----------------------------------------------------------
    public static void perspective(float[] m, float fovY, float aspect, float near, float far) {
        float f = 1f / (float) Math.tan(fovY / 2);
        Arrays.fill(m, 0);
        m[0] = f / aspect;
        m[5] = f;
        m[10] = (far + near) / (near - far);
        m[11] = -1;
        m[14] = 2 * far * near / (near - far);
    }

    /** View matrix from a camera position and basis vectors. */
    public static void view(float[] m, V3 p, V3 right, V3 up, V3 fwd) {
        m[0] = right.x;
        m[4] = right.y;
        m[8] = right.z;
        m[12] = -right.dot(p);
        m[1] = up.x;
        m[5] = up.y;
        m[9] = up.z;
        m[13] = -up.dot(p);
        m[2] = -fwd.x;
        m[6] = -fwd.y;
        m[10] = -fwd.z;
        m[14] = fwd.dot(p);
        m[3] = 0;
        m[7] = 0;
        m[11] = 0;
        m[15] = 1;
    }

    public static void mul(float[] o, float[] a, float[] b) {
        for (int c = 0; c < 4; c++) {
            for (int r = 0; r < 4; r++) {
                o[c * 4 + r] =
                        a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3];
            }
        }
    }
}
