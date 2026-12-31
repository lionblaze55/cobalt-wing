package io.github.lionblaze55.cobaltwing.render;

import io.github.lionblaze55.cobaltwing.content.PaintJob;
import io.github.lionblaze55.cobaltwing.core.Dreadnought;
import io.github.lionblaze55.cobaltwing.render.models.Capital;
import io.github.lionblaze55.cobaltwing.render.models.CapitalParts;
import io.github.lionblaze55.cobaltwing.render.models.Fortress;
import io.github.lionblaze55.cobaltwing.render.models.Freighter;
import io.github.lionblaze55.cobaltwing.render.models.Frigate;
import io.github.lionblaze55.cobaltwing.render.models.Generator;
import io.github.lionblaze55.cobaltwing.render.models.Ships;
import io.github.lionblaze55.cobaltwing.render.models.Yard;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import javax.imageio.ImageIO;

/**
 * Draws the ship models to PNG files without a phone or a browser, so a design can be looked at seconds after a
 * change. It is a small software renderer that lights a model the way the game's shader does and drops back faces
 * the way OpenGL does, so a face that is inside out shows up here too.
 *
 *   java io.github.lionblaze55.cobaltwing.render.Showroom out/ [ship numbers...] [cap]
 */
public class Showroom {
    static final int SS = 2;
    static int W, H;
    static float[] zb;
    static float[][] fb;

    static void clear(int w, int h) {
        W = w * SS;
        H = h * SS;
        zb = new float[W * H];
        java.util.Arrays.fill(zb, -1e9f);
        fb = new float[W * H][];
    }

    /** verts: 10 floats each. yaw 0 looks from behind; pitch above zero looks down. scale is pixels per unit. */
    static void draw(
            float[] d, double yaw, double pitch, float scale, float cx, float cy, float[] sunView, float persp) {
        double cyw = Math.cos(yaw), syw = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
        float[] p = new float[9], n = new float[9], s = new float[6];
        float sl = (float) Math.sqrt(sunView[0] * sunView[0] + sunView[1] * sunView[1] + sunView[2] * sunView[2]);
        float sx = sunView[0] / sl, sy = sunView[1] / sl, sz = sunView[2] / sl;
        float hx = sx, hy = sy, hz = sz + 1, hl = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
        hx /= hl;
        hy /= hl;
        hz /= hl;
        for (int t = 0; t + 29 < d.length; t += 30) {
            for (int k = 0; k < 3; k++) {
                int o = t + k * 10;
                for (int q = 0; q < 2; q++) {
                    double x = d[o + q * 3], y = d[o + q * 3 + 1], z = d[o + q * 3 + 2];
                    double x1 = x * cyw + z * syw, z1 = -x * syw + z * cyw;
                    double y2 = y * cp - z1 * sp, z2 = y * sp + z1 * cp;
                    float[] dst = q == 0 ? p : n;
                    dst[k * 3] = (float) x1;
                    dst[k * 3 + 1] = (float) y2;
                    dst[k * 3 + 2] = (float) z2;
                }
                float w = persp > 0 ? persp / (persp - p[k * 3 + 2]) : 1;
                s[k * 2] = (cx + p[k * 3] * scale * w) * SS;
                s[k * 2 + 1] = (cy - p[k * 3 + 1] * scale * w) * SS;
            }
            float area = (s[2] - s[0]) * (s[5] - s[1]) - (s[4] - s[0]) * (s[3] - s[1]);
            // Screen y runs down, so a front face has a negative area here.
            if (area >= 0) {
                continue;
            }
            int x0 = (int) Math.max(0, Math.floor(Math.min(s[0], Math.min(s[2], s[4])))),
                    x1 = (int) Math.min(W - 1, Math.ceil(Math.max(s[0], Math.max(s[2], s[4]))));
            int y0 = (int) Math.max(0, Math.floor(Math.min(s[1], Math.min(s[3], s[5])))),
                    y1 = (int) Math.min(H - 1, Math.ceil(Math.max(s[1], Math.max(s[3], s[5]))));
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    float px = x + .5f, py = y + .5f;
                    float a = ((s[2] - px) * (s[5] - py) - (s[4] - px) * (s[3] - py)) / area,
                            b = ((s[4] - px) * (s[1] - py) - (s[0] - px) * (s[5] - py)) / area,
                            c = 1 - a - b;
                    if (a < 0 || b < 0 || c < 0) {
                        continue;
                    }
                    float z = a * p[2] + b * p[5] + c * p[8];
                    int i = y * W + x;
                    if (z <= zb[i]) {
                        continue;
                    }
                    zb[i] = z;
                    float nx = a * n[0] + b * n[3] + c * n[6],
                            ny = a * n[1] + b * n[4] + c * n[7],
                            nz = a * n[2] + b * n[5] + c * n[8],
                            nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                    nx /= nl;
                    ny /= nl;
                    nz /= nl;
                    float dd = Math.max(0, nx * sx + ny * sy + nz * sz),
                            spec = (float) Math.pow(Math.max(0, nx * hx + ny * hy + nz * hz), 36) * .8f;
                    float back = Math.max(0, -(nx * sx + ny * sy + nz * sz)) * .9f,
                            nv = Math.max(0, nz),
                            rim = (float) Math.pow(1 - nv, 3) * .35f,
                            rim2 = (float) Math.pow(1 - nv, 2.2);
                    float[] amb = {.30f, .33f, .42f},
                            sun = {1.7f, 1.62f, 1.5f},
                            rimc = {.02f, .09f, .22f},
                            out = new float[3];
                    for (int ch = 0; ch < 3; ch++) {
                        float base = a * d[t + 6 + ch] + b * d[t + 16 + ch] + c * d[t + 26 + ch], glow = d[t + 9];
                        float v = base * (amb[ch] + sun[ch] * dd)
                                + base * amb[ch] * back
                                + sun[ch] * spec * (.3f + dd)
                                + amb[ch] * rim
                                + rimc[ch] * rim2
                                + base * glow * 1.6f;
                        out[ch] = 1 - (float) Math.exp(-v * 1.25f);
                    }
                    fb[i] = out;
                }
            }
        }
    }

    static void paste(BufferedImage img, int ox, int oy, float[] bg) {
        int w = W / SS, h = H / SS;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float r = 0, g = 0, b = 0;
                for (int j = 0; j < SS; j++) {
                    for (int i = 0; i < SS; i++) {
                        float[] c = fb[(y * SS + j) * W + x * SS + i];
                        if (c == null) {
                            c = bg;
                        }
                        r += c[0];
                        g += c[1];
                        b += c[2];
                    }
                }
                float k = 255f / (SS * SS);
                img.setRGB(
                        ox + x,
                        oy + y,
                        0xFF000000
                                | Math.min(255, (int) (r * k)) << 16
                                | Math.min(255, (int) (g * k)) << 8
                                | Math.min(255, (int) (b * k)));
            }
        }
    }

    static float[] mesh(Runnable r) {
        Gfx.keep = true;
        r.run();
        return Gfx.kept;
    }

    /** Copies a mesh, scaled and moved. */
    static float[] placed(float[] d, float scale, float x, float y, float z) {
        float[] o = d.clone();
        for (int i = 0; i < o.length; i += 10) {
            o[i] = o[i] * scale + x;
            o[i + 1] = o[i + 1] * scale + y;
            o[i + 2] = o[i + 2] * scale + z;
        }
        return o;
    }

    static float[] join(ArrayList<float[]> parts) {
        int n = 0;
        for (float[] p : parts) {
            n += p.length;
        }
        float[] o = new float[n];
        n = 0;
        for (float[] p : parts) {
            System.arraycopy(p, 0, o, n, p.length);
            n += p.length;
        }
        return o;
    }

    public static void main(String[] a) throws Exception {
        android.opengl.GLES30.out = new java.io.PrintWriter(new java.io.StringWriter());
        android.opengl.GLES30.resourcesOnly = true;
        File dir = new File(a[0]);
        dir.mkdirs();
        float[] bg = {.035f, .045f, .075f}, key = {-.45f, .65f, .6f}, side = {.8f, .25f, .35f};
        String[] names = {"dart", "", "bulwark", "talon", "", "broadside", "", "", "drone", "raider", "hunter"};
        for (int i = 1; i < a.length; i++) {
            if (a[i].equals("cap")) {
                capital(dir, bg);
                continue;
            }
            if (a[i].equals("works")) {
                works(dir, bg);
                continue;
            }
            final int shape = Integer.parseInt(a[i]);
            float[] d = mesh(() -> Ships.build(shape, shape >= 8 ? 1 : 0, PaintJob.ALL[0]));
            int w = 640, h = 440;
            BufferedImage img = new BufferedImage(w * 3, h * 2, BufferedImage.TYPE_INT_RGB);
            double[][] views = {{2.5, .38}, {0, .26}, {.0001, 1.5707}, {1.5708, 0}, {3.6, -.25}, {.75, .3}};
            float[] sc = {36, 40, 36, 38, 36, 36};
            for (int v = 0; v < 6; v++) {
                clear(w, h);
                draw(d, views[v][0], views[v][1], sc[v], w / 2f, h / 2f, v == 4 ? side : key, v == 1 ? 60 : 0);
                paste(img, v % 3 * w, v / 3 * h, bg);
            }
            ImageIO.write(img, "png", new File(dir, names[shape] + ".png"));
            System.out.println(names[shape] + ": " + d.length / 30 + " triangles");
        }
    }

    /** The freighter, frigate, generator, citadel, its ring forts and the shipyard's three pieces. */
    static void works(File dir, float[] bg) throws Exception {
        Runnable[] all = {
            Freighter::build,
            Frigate::build,
            Generator::build,
            () -> Fortress.build(68, true),
            () -> Fortress.build(22, false),
            () -> Yard.build(0),
            () -> Yard.build(1),
            () -> Yard.build(2)
        };
        float[] sc = {15, 9, 17, 2.6f, 7, 17, 17, 14}, key = {-.45f, .65f, .6f};
        int w = 640, h = 440;
        BufferedImage img = new BufferedImage(w * 4, h * 4, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < all.length; i++) {
            float[] d = mesh(all[i]);
            System.out.print(d.length / 30 + " ");
            for (int v = 0; v < 2; v++) {
                clear(w, h);
                draw(d, v == 0 ? 2.45 : .7, v == 0 ? .35 : .25, sc[i], w / 2f, h / 2f + (i == 3 ? 40 : 0), key, 0);
                paste(img, (i % 2 * 2 + v) * w, i / 2 * h, bg);
            }
        }
        System.out.println("triangles");
        ImageIO.write(img, "png", new File(dir, "works.png"));
    }

    static void capital(File dir, float[] bg) throws Exception {
        ArrayList<float[]> parts = new ArrayList<>();
        parts.add(mesh(() -> Capital.half(0)));
        parts.add(mesh(() -> Capital.half(1)));
        float[] eng = mesh(CapitalParts::engine),
                core = mesh(CapitalParts::reactor),
                gun = mesh(() -> CapitalParts.gun());
        for (int i = 0; i < 3; i++) {
            parts.add(placed(eng, 13, -26 + 26 * i, -14, 206));
        }
        parts.add(placed(core, 13, 0, 17, 148));
        for (float[] q : Dreadnought.TURRETS) {
            parts.add(placed(gun, Dreadnought.GUN / Dreadnought.SCALE, q[0], q[1], q[2]));
        }
        float[] d = join(parts), key = {-.45f, .65f, .6f}, low = {.7f, .3f, .5f};
        int w = 960, h = 540;
        BufferedImage img = new BufferedImage(w * 2, h * 3, BufferedImage.TYPE_INT_RGB);
        double[][] views = {{2.45, .32}, {.7, .28}, {.0001, 1.5707}, {1.5708, .0001}, {3.1416, .42}, {3.1416, .12}};
        float[] sc = {1.75f, 1.75f, 1.12f, 1.9f, 4.2f, 5.2f};
        for (int v = 0; v < 6; v++) {
            clear(w, h);
            draw(
                    d,
                    views[v][0],
                    views[v][1],
                    sc[v],
                    w / 2f,
                    h / 2f + (v == 5 ? 60 : v == 4 ? -40 : 0),
                    key,
                    v == 5 ? 420 : v == 4 ? 520 : 0);
            paste(img, v % 2 * w, v / 2 * h, bg);
        }
        ImageIO.write(img, "png", new File(dir, "capital.png"));
        for (int i = 0; i < parts.size() && i < 8; i++) {
            System.out.print(parts.get(i).length / 30 + " ");
        }
        System.out.println("capital: " + d.length / 30 + " triangles");
    }
}
