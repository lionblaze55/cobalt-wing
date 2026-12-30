package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Dreadnought;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** The radar. */
final class Radar extends Part {
    Radar(App a) {
        super(a);
    }

    /** Top-right square scope, seen from above with your nose pointing up. */
    void draw() {
        float r = 33, cx = ui.w - 12 - r, cy = 10 + r;
        ui.rect(cx - r, cy - r, r * 2, r * 2, 0x061226, .55f);
        ui.box(cx - r, cy - r, r * 2, r * 2, 1, Ui.COBALT, .4f);
        for (int i = 0; i < 4; i++) { // Bright corners on a faint frame.
            float sx = (i & 1) == 0 ? -1 : 1, sy = (i & 2) == 0 ? -1 : 1;
            ui.line(cx + sx * r, cy + sy * r, cx + sx * (r - 7), cy + sy * r, 1.4f, Ui.COBALT, 1);
            ui.line(cx + sx * r, cy + sy * r, cx + sx * r, cy + sy * (r - 7), 1.4f, Ui.COBALT, 1);
        }
        ui.circle(cx, cy, r * .5f, .8f, Ui.COBALT, .22f);
        if (world.env.radarJam) {
            java.util.Random n = new java.util.Random((long) (app.time * 8));
            for (int i = 0; i < 24; i++) {
                ui.rect(
                        cx + (n.nextFloat() * 2 - 1) * (r - 3),
                        cy + (n.nextFloat() * 2 - 1) * (r - 3),
                        1.6f,
                        1.6f,
                        Ui.DIM,
                        .7f);
            }
            ui.text("JAMMED", cx, cy - 3, 6, Ui.AMBER, 1, 1);
            return;
        }
        float scale = r / 1400f;
        V3 f = me.rot.forward();
        float fl = (float) Math.sqrt(f.x * f.x + f.z * f.z);
        float fx = fl > .01f ? f.x / fl : 0, fz = fl > .01f ? f.z / fl : -1;
        float rx = -fz, rz = fx;
        ui.quad(cx, cy - 4, cx + 3, cy + 3, cx, cy + 1.5f, cx - 3, cy + 3, 0xFFFFFF, 1);
        for (Ship s : world.ships) {
            if (!s.alive || !s.active || s == me || (s.cloaked() && s.team != me.team)) {
                continue;
            }
            blip(cx, cy, r, scale, s.pos, fx, fz, rx, rz, s.team == me.team ? 0x9FC4FF : Ui.RED, 2.2f);
        }
        if (world.cfg.mode == World.MODE_KOTH) {
            blip(cx, cy, r, scale, world.hill.pos, fx, fz, rx, rz, 0xFFFFFF, 5);
        }
        for (Body b : world.bodies) {
            if (b.alive && b.kind == Body.CAPITAL) {
                for (int i = -2; i <= 2; i++) {
                    blip(
                            cx,
                            cy,
                            r,
                            scale,
                            b.pos.plus(b.rot.rot(0, 0, i * 90 * Dreadnought.SCALE)),
                            fx,
                            fz,
                            rx,
                            rz,
                            Ui.AMBER,
                            3.4f);
                }
            }
        }
        for (Body b : world.bodies) {
            if (b.alive && b.parent < 0 && b.destructible()) {
                blip(cx, cy, r, scale, b.pos, fx, fz, rx, rz, b.team == me.team ? Ui.GREEN : Ui.AMBER, 2.8f);
            }
        }
        if (world.cfg.mode == World.MODE_CTF) {
            for (int i = 0; i < 2; i++) {
                blip(cx, cy, r, scale, world.flags.pos[i], fx, fz, rx, rz, i == me.team ? 0xA0C8FF : 0xFFFFFF, 3f);
            }
        }
    }

    private void blip(
            float cx, float cy, float r, float scale, V3 p, float fx, float fz, float rx, float rz, int c, float size) {
        float dx = p.x - me.pos.x, dz = p.z - me.pos.z;
        float along = dx * fx + dz * fz, side = dx * rx + dz * rz;
        float x = side * scale, y = -along * scale, d = (float) Math.sqrt(x * x + y * y);
        x = V3.clamp(x, -(r - 3), r - 3);
        y = V3.clamp(y, -(r - 3), r - 3);
        ui.rect(cx + x - size / 2, cy + y - size / 2, size, size, c, 1);
    }
}
