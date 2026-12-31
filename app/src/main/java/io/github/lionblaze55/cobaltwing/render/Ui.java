package io.github.lionblaze55.cobaltwing.render;

import static android.opengl.GLES30.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * 2D drawing in virtual units: 360 high, and as wide as the screen's shape makes it. On squarish screens (tablets, open
 * foldables) the units shrink instead, so there are never fewer than MIN_W across and the menus always fit. All text is
 * a stroke font drawn from line segments, so the game ships with no font or texture files and stays sharp on any
 * screen.
 */
public final class Ui {
    private final int prog, uScale;
    private final Gfx.Batch b;
    public float w = 640, h = 360;

    // Palette: phosphor on deep blue, used for all interface drawing.
    public static final int INK = 0xE6F2FF,
            DIM = 0x7F95B5,
            AMBER = 0xFFB340,
            COBALT = 0x4A8CFF,
            RED = 0xFF4B3E,
            GREEN = 0x5CF2A0,
            PANEL = 0x0A1830,
            PRESSED = 0x1C3F7A, // A row or button under a finger, or picked
            BOX = 0x071226, // Popups and groups of text
            SHADE = 0x020814, // Over the scene, so what is on top can be read
            TRACK = 0x24344C, // The empty part of a bar
            MINE = 0x3A2A0C; // Your own row in a table

    // Polylines on a 4x6 grid. Each pair of digits is x then y; a space lifts the pen.
    private static final HashMap<Character, String> G = new HashMap<>();

    /** The strokes of each letter: both ends, and which way it runs as a direction 1 long. */
    private static final float[][][] PARSED = new float[128][][];

    public static final float MIN_W = 620;

    /**
     * Above 0, text gets a dark backing and lighter colors, and circles and arcs a dark edge. The flight display
     * turns it on where the sky is bright, so nothing washes out.
     */
    public float outline;

    // Menus show the same text every frame.
    private static final HashMap<String, ArrayList<String>> wrapped = new HashMap<>();

    public Ui() {
        prog = Gfx.program("ui.vert", "flat.frag");
        uScale = glGetUniformLocation(prog, "uScale");
        b = new Gfx.Batch(60000, new int[] {2, 4});
    }

    // ---- Once a frame ----

    public void size(int pw, int ph) {
        w = Math.max(MIN_W, 360f * pw / Math.max(1, ph));
        h = w * ph / Math.max(1, pw);
    }

    /** Call before drawing any of it, and end afterwards. */
    public void begin() {
        glDisable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE);
        glDepthMask(false);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glUseProgram(prog);
        glUniform2f(uScale, 2f / w, 2f / h);
    }

    public void end() {
        b.flush();
        glDisable(GL_BLEND);
        glDepthMask(true);
    }

    // ---- Shapes ----

    public void rect(float x, float y, float rw, float rh, int rgb, float a) {
        quad(x, y, x + rw, y, x + rw, y + rh, x, y + rh, rgb, a);
    }

    /** From a0 at the top to a1 at the bottom. */
    public void gradV(float x, float y, float rw, float rh, int rgb, float a0, float a1) {
        grad(x, y, rw, rh, rgb, a0, a0, a1, a1);
    }

    /** From a0 at the left to a1 at the right. */
    public void gradH(float x, float y, float rw, float rh, int rgb, float a0, float a1) {
        grad(x, y, rw, rh, rgb, a0, a1, a1, a0);
    }

    /** The corners go clockwise from the top left. */
    private void grad(float x, float y, float rw, float rh, int rgb, float a0, float a1, float a2, float a3) {
        if (!b.room(6)) {
            b.flush();
        }
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, bl = (rgb & 255) / 255f;
        v(x, y, r, g, bl, a0);
        v(x + rw, y, r, g, bl, a1);
        v(x + rw, y + rh, r, g, bl, a2);
        v(x, y, r, g, bl, a0);
        v(x + rw, y + rh, r, g, bl, a2);
        v(x, y + rh, r, g, bl, a3);
    }

    public void box(float x, float y, float rw, float rh, float th, int rgb, float a) {
        rect(x, y, rw, th, rgb, a);
        rect(x, y + rh - th, rw, th, rgb, a);
        rect(x, y + th, th, rh - 2 * th, rgb, a);
        rect(x + rw - th, y + th, th, rh - 2 * th, rgb, a);
    }

    public void line(float x0, float y0, float x1, float y1, float th, int rgb, float a) {
        float dx = x1 - x0, dy = y1 - y0, l = (float) Math.sqrt(dx * dx + dy * dy);
        if (l > 1e-4f) {
            stroke(x0, y0, x1, y1, dx / l * th * .5f, dy / l * th * .5f, rgb, a);
        }
    }

    /** A line whose direction, half its width long, is known: (ex, ey). Square caps, so strokes join cleanly. */
    private void stroke(float x0, float y0, float x1, float y1, float ex, float ey, int rgb, float a) {
        quad(
                x0 - ey - ex,
                y0 + ex - ey,
                x1 - ey + ex,
                y1 + ex + ey,
                x1 + ey + ex,
                y1 - ex + ey,
                x0 + ey - ex,
                y0 - ex - ey,
                rgb,
                a);
    }

    public void circle(float cx, float cy, float r, float th, int rgb, float a) {
        arc(cx, cy, r, 0, 6.2832f, th, rgb, a);
    }

    public void arc(float cx, float cy, float r, float a0, float a1, float th, int rgb, float alpha) {
        if (outline > 0) {
            ring(cx, cy, r, a0, a1, th + 1.6f, 0x040A14, alpha * outline * .8f);
        }
        ring(cx, cy, r, a0, a1, th, rgb, alpha);
    }

    /** Part of a circle, as short straight pieces. Angles in radians, clockwise from the right. */
    private void ring(float cx, float cy, float r, float a0, float a1, float th, int rgb, float alpha) {
        int seg = Math.max(6, (int) (Math.abs(a1 - a0) * r / 3f));
        seg = Math.min(seg, 64);
        // Each point is the last one turned by the same small step, which needs no more sines.
        float turn = (a1 - a0) / seg, cs = (float) Math.cos(turn), sn = (float) Math.sin(turn), k = th * .5f / r;
        float nx0 = (float) Math.cos(a0) * r, ny0 = (float) Math.sin(a0) * r;
        for (int i = 0; i < seg; i++) {
            float nx1 = nx0 * cs - ny0 * sn, ny1 = nx0 * sn + ny0 * cs;
            float px = cx + nx0, py = cy + ny0, x = cx + nx1, y = cy + ny1;
            quad(
                    px + nx0 * k,
                    py + ny0 * k,
                    x + nx1 * k,
                    y + ny1 * k,
                    x - nx1 * k,
                    y - ny1 * k,
                    px - nx0 * k,
                    py - ny0 * k,
                    rgb,
                    alpha);
            nx0 = nx1;
            ny0 = ny1;
        }
    }

    /** A filled circle. */
    public void disc(float cx, float cy, float r, int rgb, float a) {
        int seg = 28;
        for (int i = 0; i < seg; i++) {
            double t0 = i * 2 * Math.PI / seg, t1 = (i + 1) * 2 * Math.PI / seg;
            float x0 = cx + (float) Math.cos(t0) * r,
                    y0 = cy + (float) Math.sin(t0) * r,
                    x1 = cx + (float) Math.cos(t1) * r,
                    y1 = cy + (float) Math.sin(t1) * r;
            quad(cx, cy, x0, y0, x1, y1, x1, y1, rgb, a);
        }
    }

    /** Four corners in order. Everything else here is made of these. */
    public void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int rgb, float a) {
        if (!b.room(6)) {
            b.flush();
        }
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, bl = (rgb & 255) / 255f;
        v(x0, y0, r, g, bl, a);
        v(x1, y1, r, g, bl, a);
        v(x2, y2, r, g, bl, a);
        v(x0, y0, r, g, bl, a);
        v(x2, y2, r, g, bl, a);
        v(x3, y3, r, g, bl, a);
    }

    /** One corner of a triangle. */
    private void v(float x, float y, float r, float g, float bl, float a) {
        float[] d = b.data;
        int n = b.n;
        d[n] = x;
        d[n + 1] = y;
        d[n + 2] = r;
        d[n + 3] = g;
        d[n + 4] = bl;
        d[n + 5] = a;
        b.n = n + 6;
    }

    // ---- Panels ----

    /** Flat plate with its top-right and bottom-left corners cut off by c. The look of every menu control. */
    public void plate(float x, float y, float w, float h, float c, int rgb, float a) {
        c = Math.min(c, Math.min(w, h) / 2);
        quad(x, y, x + c, y, x + c, y + h, x, y + h - c, rgb, a);
        rect(x + c, y, w - 2 * c, h, rgb, a);
        quad(x + w - c, y, x + w, y + c, x + w, y + h, x + w - c, y + h, rgb, a);
    }

    /** Hairline around a plate. */
    public void plateLine(float x, float y, float w, float h, float c, float th, int rgb, float a) {
        c = Math.min(c, Math.min(w, h) / 2);
        line(x, y, x + w - c, y, th, rgb, a);
        line(x + w - c, y, x + w, y + c, th, rgb, a);
        line(x + w, y + c, x + w, y + h, th, rgb, a);
        line(x + w, y + h, x + c, y + h, th, rgb, a);
        line(x + c, y + h, x, y + h - c, th, rgb, a);
        line(x, y + h - c, x, y, th, rgb, a);
    }

    /** Dark panel used behind groups of text. */
    public void panel(float x, float y, float w, float h, float a) {
        plate(x, y, w, h, 9, BOX, a);
        plateLine(x, y, w, h, 9, 1, COBALT, .4f);
    }

    // ---- Text ----

    /** align: 0 left, 1 center, 2 right. y is the top of the capitals. */
    public void text(String s, float x, float y, float size, int rgb, float a, int align) {
        textT(s, x, y, size, rgb, a, align, 1);
    }

    /** Text with a stroke-weight multiplier. */
    public void textT(String s, float x, float y, float size, int rgb, float a, int align, float weight) {
        float unit = size / 6f, adv = size * .92f, half = Math.max(.8f, size * .13f) * weight * .5f;
        float cx = align == 0 ? x : align == 1 ? x - textW(s, size) / 2 : x - textW(s, size);
        if (outline > 0) {
            rgb = rgb == DIM ? INK : rgb == COBALT ? 0xA6CAFF : rgb == RED ? 0xFF9C90 : rgb;
            if (!s.isEmpty()) {
                rect(cx - 2.5f, y - 2, textW(s, size) + 5, size + 4, 0x040A14, a * outline * .75f);
            }
        }
        for (int i = 0; i < s.length(); i++) {
            for (float[] l : glyph(Character.toUpperCase(s.charAt(i)))) {
                stroke(
                        cx + l[0] * unit,
                        y + l[1] * unit,
                        cx + l[2] * unit,
                        y + l[3] * unit,
                        l[4] * half,
                        l[5] * half,
                        rgb,
                        a);
            }
            cx += adv;
        }
    }

    /** Wrap to a pixel width; returns the height used. */
    public float wrapped(String s, float x, float y, float width, float size, int rgb, float a) {
        float cy = y;
        for (String line : lines(s, width, size)) {
            text(line, x, cy, size, rgb, a, 0);
            cy += size * 1.55f;
        }
        return cy - y;
    }

    /** The lines that wrapped() would draw. */
    public static List<String> lines(String s, float width, float size) {
        int perLine = Math.max(4, (int) (width / (size * .92f)));
        String key = perLine + s;
        ArrayList<String> out = wrapped.get(key);
        if (out != null) {
            return out;
        }
        if (wrapped.size() > 200) {
            wrapped.clear();
        }
        wrapped.put(key, out = new ArrayList<>());
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            if (line.length() + word.length() + 1 > perLine && line.length() > 0) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) {
                line.append(' ');
            }
            line.append(word);
        }
        if (line.length() > 0) {
            out.add(line.toString());
        }
        return out;
    }

    /** Text width at glyph height h. */
    public static float textW(String s, float h) {
        return s.length() * h * .92f - h * .25f;
    }

    /** The size at which text is at most this wide, and never bigger than size. */
    public static float fit(String s, float size, float width) {
        return Math.min(size, width / Math.max(1, s.length()) / .92f);
    }

    /** The strokes of a letter, worked out once from the text at the top of this file. */
    private static float[][] glyph(char c) {
        if (c >= PARSED.length) {
            c = ' ';
        }
        if (PARSED[c] == null) {
            ArrayList<float[]> lines = new ArrayList<>();
            for (String part : G.getOrDefault(c, "").split(" ")) {
                for (int i = 0; i + 3 < part.length(); i += 2) {
                    float x0 = part.charAt(i) - '0', y0 = part.charAt(i + 1) - '0';
                    float x1 = part.charAt(i + 2) - '0', y1 = part.charAt(i + 3) - '0';
                    float l = (float) Math.hypot(x1 - x0, y1 - y0);
                    lines.add(new float[] {x0, y0, x1, y1, (x1 - x0) / l, (y1 - y0) / l});
                }
            }
            PARSED[c] = lines.toArray(new float[0][]);
        }
        return PARSED[c];
    }

    static {
        String[][] d = {
            {"A", "0602204246 0343"},
            {"B", "0006 003041423303 334445360606"},
            {"C", "4130100105163645"},
            {"D", "00304145360600"},
            {"E", "40000646 0333"},
            {"F", "400006 0333"},
            {"G", "41301001051636454323"},
            {"H", "0006 4046 0343"},
            {"I", "1030 2026 1636"},
            {"J", "4045361605"},
            {"K", "0006 4003 0346"},
            {"L", "000646"},
            {"M", "0600234046"},
            {"N", "06004640"},
            {"O", "103041453616050110"},
            {"P", "06003041423303"},
            {"Q", "103041453616050110 2546"},
            {"R", "06003041423303 2346"},
            {"S", "413010010213334445361605"},
            {"T", "0040 2026"},
            {"U", "000516364540"},
            {"V", "002640"},
            {"W", "0016233640"},
            {"X", "0046 4006"},
            {"Y", "0023 4023 2326"},
            {"Z", "00400646"},
            {"0", "103041453616050110 3115"},
            {"1", "1120 2026 1636"},
            {"2", "01103041420646"},
            {"3", "01103041423323 334445361605"},
            {"4", "300343 3036"},
            {"5", "400003334445361605"},
            {"6", "4130100105163645443303"},
            {"7", "004016"},
            {"8", "103041423313020110 1304051636454433"},
            {"9", "4130100102133342 4145361605"},
            {".", "2526"},
            {",", "252615"},
            {":", "2122 2425"},
            {"-", "0343"},
            {"+", "0343 2124"},
            {"/", "0640"},
            {"!", "2023 2526"},
            {"?", "01103041422324 2526"},
            {"'", "2022"},
            {"%", "0640 0011 3546"},
            {"(", "30212536"},
            {")", "10212516"},
            {">", "102316"},
            {"<", "302336"},
            {"_", "0646"},
            {"*", "1135 3115 0343"},
            {"=", "0242 0444"},
        };
        for (String[] e : d) {
            G.put(e[0].charAt(0), e[1]);
        }
    }

    // ---- Colors ----

    public static int mix(int a, int b, float t) {
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t),
                g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t),
                bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }
}
