package android.opengl;

import java.io.PrintWriter;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Base64;

/**
 * Test double for android.opengl.GLES30. It has the same signatures as the real class, and it writes each
 * call out as a line of JSON. tools/replay.html plays those lines back in WebGL2 so the game's real
 * renderer can be looked at on a machine without Android. Not part of the app.
 */
public class GLES30 {
    public static final int GL_VERTEX_SHADER = 35633,
            GL_FRAGMENT_SHADER = 35632,
            GL_LINK_STATUS = 35714,
            GL_COMPILE_STATUS = 35713,
            GL_ARRAY_BUFFER = 34962,
            GL_STATIC_DRAW = 35044,
            GL_STREAM_DRAW = 0x88E0,
            GL_DYNAMIC_DRAW = 35048,
            GL_FLOAT = 5126,
            GL_TRIANGLES = 4,
            GL_POINTS = 0,
            GL_COLOR_BUFFER_BIT = 16384,
            GL_DEPTH_BUFFER_BIT = 256,
            GL_DEPTH_TEST = 2929,
            GL_CULL_FACE = 2884,
            GL_BLEND = 3042,
            GL_BACK = 1029,
            GL_TEXTURE_2D = 3553,
            GL_RGBA8 = 32856,
            GL_RGBA = 6408,
            GL_UNSIGNED_BYTE = 5121,
            GL_TEXTURE_MIN_FILTER = 10241,
            GL_TEXTURE_MAG_FILTER = 10240,
            GL_LINEAR = 9729,
            GL_LINEAR_MIPMAP_LINEAR = 9987,
            GL_TEXTURE_WRAP_S = 10242,
            GL_TEXTURE_WRAP_T = 10243,
            GL_CLAMP_TO_EDGE = 33071,
            GL_FRAMEBUFFER = 36160,
            GL_COLOR_ATTACHMENT0 = 36064,
            GL_ONE = 1,
            GL_SRC_ALPHA = 770,
            GL_ONE_MINUS_SRC_ALPHA = 771;
    public static PrintWriter out;
    private static int next = 1;
    /** When true, keep only calls that create or fill resources, so skipped frames stay small. */
    public static boolean resourcesOnly;

    private static boolean offscreen; // Drawing into a texture makes a resource too.
    private static final java.util.Set<String> DRAWING = new java.util.HashSet<>(java.util.Arrays.asList(
            "bufferSub",
            "drawArrays",
            "uMat4",
            "u1f",
            "u2f",
            "u3f",
            "clear",
            "clearColor",
            "enable",
            "disable",
            "depthMask",
            "cullFace",
            "blendFunc",
            "useProgram"));

    static void rec(String f, Object... a) {
        if (out == null || (skipping() && DRAWING.contains(f))) {
            return;
        }
        if (skipping() && f.startsWith("bind")) {
            binds.put(a.length > 1 ? f + a[0] : f, new Object[] {f, a});
            return;
        }
        for (Object[] b : binds.values()) {
            write((String) b[0], (Object[]) b[1]);
        }
        binds.clear();
        write(f, a);
    }

    private static boolean skipping() {
        return resourcesOnly && !offscreen;
    }

    /** What skipped frames left bound. It only matters once something uses it, and only the last of each kind does. */
    private static final java.util.Map<String, Object[]> binds = new java.util.LinkedHashMap<>();

    private static void write(String f, Object... a) {
        StringBuilder s = new StringBuilder("[\"").append(f).append('"');
        for (Object o : a) {
            s.append(',');
            if (o instanceof String) {
                s.append('"')
                        .append(((String) o)
                                .replace("\\", "\\\\")
                                .replace("\"", "\\\"")
                                .replace("\n", "\\n"))
                        .append('"');
            } else if (o instanceof Boolean) {
                s.append(o);
            } else {
                s.append(o);
            }
        }
        out.println(s.append(']'));
    }

    static String b64(Buffer b, int bytes) {
        FloatBuffer f = ((FloatBuffer) b).duplicate();
        f.position(0);
        ByteBuffer o = ByteBuffer.allocate(bytes).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < bytes / 4; i++) {
            o.putFloat(f.get(i));
        }
        return Base64.getEncoder().encodeToString(o.array());
    }

    public static int glCreateProgram() {
        int i = next++;
        rec("createProgram", i);
        return i;
    }

    public static int glCreateShader(int t) {
        int i = next++;
        rec("createShader", i, t);
        return i;
    }

    public static void glShaderSource(int s, String src) {
        rec("shaderSource", s, src);
    }

    public static void glCompileShader(int s) {
        rec("compileShader", s);
    }

    public static void glAttachShader(int p, int s) {
        rec("attachShader", p, s);
    }

    public static void glLinkProgram(int p) {
        rec("linkProgram", p);
    }

    public static void glGetShaderiv(int s, int n, int[] v, int o) {
        v[o] = 1;
    }

    public static void glGetProgramiv(int s, int n, int[] v, int o) {
        v[o] = 1;
    }

    public static String glGetShaderInfoLog(int s) {
        return "";
    }

    public static String glGetProgramInfoLog(int s) {
        return "";
    }

    public static int glGetUniformLocation(int p, String n) {
        int i = next++;
        rec("uniformLoc", i, p, n);
        return i;
    }

    public static void glUseProgram(int p) {
        rec("useProgram", p);
    }

    public static void glGenBuffers(int n, int[] v, int o) {
        v[o] = next++;
        rec("genBuffer", v[o]);
    }

    public static void glGenVertexArrays(int n, int[] v, int o) {
        v[o] = next++;
        rec("genVao", v[o]);
    }

    public static void glDeleteBuffers(int n, int[] v, int o) {
        rec("delBuffer", v[o]);
    }

    public static void glDeleteVertexArrays(int n, int[] v, int o) {
        rec("delVao", v[o]);
    }

    public static void glBindVertexArray(int v) {
        rec("bindVao", v);
    }

    public static void glBindBuffer(int t, int b) {
        rec("bindBuffer", t, b);
    }

    // Streamed data is drawing, not a resource.
    public static void glBufferData(int t, int size, Buffer b, int u) {
        if (u == GL_STREAM_DRAW && skipping()) {
            return;
        }
        if (b == null) {
            rec("bufferNull", t, size, u);
        } else {
            rec(u == GL_STREAM_DRAW ? "bufferSub" : "bufferData", t, b64(b, size), u);
        }
    }

    public static void glEnableVertexAttribArray(int i) {
        rec("enableAttr", i);
    }

    public static void glVertexAttribPointer(int i, int sz, int t, boolean n, int st, int off) {
        rec("attrPtr", i, sz, t, n, st, off);
    }

    public static void glDrawArrays(int m, int f, int c) {
        rec("drawArrays", m, f, c);
    }

    public static void glUniformMatrix4fv(int l, int c, boolean t, float[] v, int o) {
        StringBuilder s = new StringBuilder("[");
        for (int i = 0; i < 16; i++) {
            if (i > 0) {
                s.append(',');
            }
            s.append(v[o + i]);
        }
        rec("uMat4", l, s.append(']').toString().replace("NaN", "0"));
    }

    public static void glGenTextures(int n, int[] v, int o) {
        v[o] = next++;
        rec("genTex", v[o]);
    }

    public static void glDeleteTextures(int n, int[] v, int o) {
        rec("delTex", v[o]);
    }

    public static void glBindTexture(int t, int i) {
        rec("bindTex", t, i);
    }

    public static void glTexImage2D(int t, int l, int in, int w, int h, int b, int f, int ty, Buffer d) {
        rec("texNull", t, l, in, w, h, b, f, ty);
    }

    public static void glTexParameteri(int t, int p, int v) {
        rec("texParam", t, p, v);
    }

    public static void glGenerateMipmap(int t) {
        rec("mipmap", t);
    }

    public static void glGenFramebuffers(int n, int[] v, int o) {
        v[o] = next++;
        rec("genFbo", v[o]);
    }

    public static void glDeleteFramebuffers(int n, int[] v, int o) {
        rec("delFbo", v[o]);
    }

    public static void glBindFramebuffer(int t, int i) {
        offscreen = i != 0;
        rec("bindFbo", t, i);
    }

    public static void glFramebufferTexture2D(int t, int a, int tt, int i, int l) {
        rec("fboTex", t, a, tt, i, l);
    }

    public static void glUniform1f(int l, float x) {
        rec("u1f", l, x);
    }

    public static void glUniform2f(int l, float x, float y) {
        rec("u2f", l, x, y);
    }

    public static void glUniform3f(int l, float x, float y, float z) {
        rec("u3f", l, x, y, z);
    }

    public static void glClearColor(float r, float g, float b, float a) {
        rec("clearColor", r, g, b, a);
    }

    public static void glClear(int m) {
        rec("clear", m);
    }

    public static void glEnable(int c) {
        rec("enable", c);
    }

    public static void glDisable(int c) {
        rec("disable", c);
    }

    public static void glDepthMask(boolean b) {
        rec("depthMask", b);
    }

    public static void glCullFace(int m) {
        rec("cullFace", m);
    }

    public static void glBlendFunc(int a, int b) {
        rec("blendFunc", a, b);
    }

    public static void glViewport(int x, int y, int w, int h) {
        rec("viewport", x, y, w, h);
    }
}
