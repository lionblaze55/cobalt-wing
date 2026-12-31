package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Hill;
import io.github.lionblaze55.cobaltwing.core.Mission;
import io.github.lionblaze55.cobaltwing.core.Secondary;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** Brackets and names on what is in view, and arrows toward what isn't. */
final class Markers extends Part {
    Markers(App a) {
        super(a);
    }

    /** King of the hill: where the hill is and how far, on screen or as an arrow at the edge. */
    void hill() {
        if (world.cfg.mode != World.MODE_KOTH || !me.alive) {
            return;
        }
        float d = world.hill.pos.dist(me.pos);
        int c = world.hill.owner == me.team
                ? Ui.COBALT
                : world.hill.owner == 2 ? Ui.AMBER : world.hill.owner < 0 ? Ui.INK : Ui.RED;
        if (d < Hill.RADIUS) {
            app.hud.notice(world.hill.owner == 2 ? "CONTESTED" : "HOLDING THE HILL", 9, c, 1);
            return;
        }
        V3 rel = world.hill.pos.minus(scene.camera.pos);
        float z = rel.dot(scene.camera.forward), x = rel.dot(scene.camera.right), y = rel.dot(scene.camera.up);
        float[] p = scene.camera.project(world.hill.pos);
        if (z > 1 && p[0] > .17f && p[0] < .76f && p[1] > .22f && p[1] < .86f) {
            float px = p[0] * ui.w, py = p[1] * ui.h;
            ui.quad(px, py - 7, px + 7, py, px, py + 7, px - 7, py, c, .8f);
            ui.text("HILL " + (int) d + "M", px, py + 11, 6.5f, c, 1, 1);
        } else {
            float l = Math.max(1, (float) Math.sqrt(x * x + y * y)),
                    ux = x / l,
                    uy = -y / l,
                    px = ui.w / 2 + ux * ui.w * .36f,
                    py = ui.h / 2 + uy * ui.h * .3f;
            ui.quad(
                    px + ux * 11,
                    py + uy * 11,
                    px - uy * 7,
                    py + ux * 7,
                    px - ux * 3,
                    py - uy * 3,
                    px + uy * 7,
                    py - ux * 7,
                    c,
                    1);
            ui.text("HILL", px, py + 13, 6.5f, c, 1, 1);
        }
    }

    void targets() {
        float W = ui.w, H = ui.h;
        for (Ship s : world.ships) {
            if (!s.alive || !s.active || s == me || s.cloaked()) {
                continue;
            }
            float[] p = scene.camera.project(s.pos);
            if (p[2] < 1 || p[0] < -.1f || p[0] > 1.1f || p[1] < -.1f || p[1] > 1.1f) {
                continue;
            }
            float x = p[0] * W, y = p[1] * H, d = s.pos.dist(me.pos);
            boolean foe = s.team != me.team;
            if (s.id != me.target) {
                float r = Math.max(5, 420 / Math.max(50, d) * 5);
                bracket(x, y, r, !foe ? Ui.COBALT : s.ace ? Ui.AMBER : Ui.RED, .75f);
                if (!foe) {
                    ui.text(s.name, x, y + r + 3, 6.5f, Ui.COBALT, .9f, 1);
                } else if (s.ace) {
                    ui.text(s.label(), x, y + r + 3, 6.5f, Ui.AMBER, .9f, 1);
                }
            }
        }
        for (Body b : world.bodies) {
            if (!b.alive || !b.destructible()) {
                continue;
            }
            if (isTarget(b) == me.target) {
                continue;
            }
            boolean flak = b.parent >= 0 && b.kind == Body.TURRET;
            float[] p = scene.camera.project(b.pos);
            if (p[2] < 1 || p[0] < 0 || p[0] > 1 || p[1] < 0 || p[1] > 1) {
                continue;
            }
            float d = b.pos.dist(me.pos);
            float r = Math.max(6, b.radius * 340f / Math.max(60, d));
            if (b.guarded) {
                if (d < 900) {
                    ui.text(
                            b.kind == Body.CORE ? "CORE SHIELDED" : "REACTOR SHIELDED",
                            p[0] * W,
                            p[1] * H + r + 3,
                            6,
                            Ui.DIM,
                            .9f,
                            1);
                }
                continue;
            }
            if (flak && d > 800) {
                continue;
            }
            bracket(p[0] * W, p[1] * H, r, b.team == me.team ? Ui.COBALT : Ui.AMBER, flak ? .5f : .8f);
            if (flak) {
                continue;
            }
            // From afar the three names would pile up.
            if (b.kind == Body.ENGINE && d > 750) {
                continue;
            }
            if (b.parent >= 0
                    || d < 900
                    || b.kind == Body.GENERATOR
                    || b.kind == Body.TURRET && world.mission != null && world.mission.objective == Mission.CORE_RUN) {
                ui.text(b.name, p[0] * W, p[1] * H + r + 3, 6.5f, b.team == me.team ? Ui.COBALT : Ui.AMBER, .9f, 1);
            }
            if (b.maxHp > 1) {
                ui.rect(p[0] * W - r, p[1] * H - r - 4, r * 2, 2, 0x24344C, 1);
                ui.rect(p[0] * W - r, p[1] * H - r - 4, r * 2 * b.hp / b.maxHp, 2, Ui.GREEN, 1);
            }
        }
        if (!world.targeting.alive(me.target) || !me.alive) {
            return;
        }
        V3 tp = world.targeting.pos(me.target), tv = world.targeting.vel(me.target);
        float[] p = scene.camera.project(tp);
        if (p[2] < 1) {
            return;
        }
        float x = p[0] * W, y = p[1] * H, d = tp.dist(me.pos);
        boolean locked = me.lockT >= 1;
        int c = Ui.RED;
        float r = 13;
        ui.circle(x, y, r, 1.2f, c, 1);
        if (me.lockT > 0) {
            // White brackets flash about four times a second while they close in, then hold steady on a full lock.
            boolean on = locked || ((int) (app.time * 7.5f)) % 2 == 0;
            float lr = 11 + (1 - me.lockT) * 30;
            if (on) {
                bracket(x, y, lr, 0xFFFFFF, 1);
                bracket(x, y, lr + .8f, 0xFFFFFF, 1);
            }
        }
        if (me.target >= World.BODY_ID) { // How much of a structure is left.
            Body tb = world.bodies.get(me.target - World.BODY_ID);
            ui.rect(x + r + 5, y - r + 19, 30, 1.6f, 0x24344C, .9f);
            ui.rect(x + r + 5, y - r + 19, 30 * V3.clamp(tb.hp / tb.maxHp, 0, 1), 1.6f, Ui.INK, 1);
        }
        Ship ts = me.target >= World.BODY_ID ? null : world.ships.get(me.target);
        String name = ts == null ? world.bodies.get(me.target - World.BODY_ID).name : ts.label();
        ui.text(name, x + r + 5, y - r, 6.5f, ts != null && ts.ace ? Ui.AMBER : c, 1, 0);
        ui.text((int) d + "M", x + r + 5, y - r + 9, 6, c, 1, 0);
        if (ts != null) { // How much the target has left: shield over hull.
            float bx = x + r + 5, by = y - r + 19;
            ui.rect(bx, by, 30, 1.6f, 0x24344C, .9f);
            ui.rect(bx, by, 30 * V3.clamp(ts.shield / Math.max(1, ts.st.shield), 0, 1), 1.6f, Ui.COBALT, 1);
            ui.rect(bx, by + 3, 30, 1.6f, 0x24344C, .9f);
            ui.rect(bx, by + 3, 30 * V3.clamp(ts.hull / ts.st.hull, 0, 1), 1.6f, Ui.INK, 1);
        }
        // Out of missiles nothing can lock. Say so, where the lock brackets would be.
        if (world.targeting.hidden(me, me.target)) {
            ui.text("BLOCKED", x, y + r + 5, 6, Ui.DIM, .9f, 1);
        } else if (me.ammo == 0 && me.st.ammo > 0) {
            ui.text(
                    (me.loadout.secondary == Secondary.RAIL ? "SLUG IN " : "MISSILE IN ")
                            + (int) Math.ceil(Math.max(.1f, world.weapons.reloadTime(me) - me.reload)),
                    x,
                    y + r + 5,
                    6,
                    Ui.AMBER,
                    .9f,
                    1);
        }
        // The railgun needs no lead: aim straight at them.
        if (me.charge > 0) {
            return;
        }
        // Lead marker: where to point so a bolt fired now meets the target.
        V3 lead = world.targeting.intercept(me, me.target);
        if (lead == null) {
            return;
        }
        float[] q = scene.camera.project(lead);
        if (q[2] > 1) { // Green while the soft lock is on.
            float lx = q[0] * W, ly = q[1] * H;
            boolean helped = world.targeting.softLock(me, me.target);
            ui.box(lx - 6, ly - 6, 12, 12, helped ? 1.8f : 1.2f, helped ? Ui.GREEN : Ui.AMBER, 1);
        }
    }

    private static int isTarget(Body b) {
        return World.BODY_ID + b.id;
    }

    private void bracket(float x, float y, float r, int c, float a) {
        float l = Math.max(3, r * .45f);
        ui.line(x - r, y - r, x - r + l, y - r, 1.1f, c, a);
        ui.line(x - r, y - r, x - r, y - r + l, 1.1f, c, a);
        ui.line(x + r, y - r, x + r - l, y - r, 1.1f, c, a);
        ui.line(x + r, y - r, x + r, y - r + l, 1.1f, c, a);
        ui.line(x - r, y + r, x - r + l, y + r, 1.1f, c, a);
        ui.line(x - r, y + r, x - r, y + r - l, 1.1f, c, a);
        ui.line(x + r, y + r, x + r - l, y + r, 1.1f, c, a);
        ui.line(x + r, y + r, x + r, y + r - l, 1.1f, c, a);
    }

    /** Red arrows at the edge of a ring point toward enemies that are off screen. */
    void arrows() {
        float W = ui.w, H = ui.h, cx = W / 2, cy = H / 2, ringR = H * .36f;
        for (Ship s : world.ships) {
            if (!s.alive || !s.active || s.team == me.team || s.cloaked() || world.env.radarJam) {
                continue;
            }
            V3 rel = s.pos.minus(scene.camera.pos);
            float z = rel.dot(scene.camera.forward), x = rel.dot(scene.camera.right), y = rel.dot(scene.camera.up);
            float[] p = scene.camera.project(s.pos);
            if (p[2] > 1 && p[0] > .02f && p[0] < .98f && p[1] > .02f && p[1] < .98f) {
                continue;
            }
            float a = (float) Math.atan2(-y, x);
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
            float ax = cx + ca * ringR * W / H * .75f, ay = cy + sa * ringR;
            float nx = -sa, ny = ca;
            // Whoever is locking on to you stands out.
            float big = s == app.sounds.locker ? 1.7f : 1;
            ui.quad(
                    ax + ca * 9 * big,
                    ay + sa * 9 * big,
                    ax + nx * 5 * big,
                    ay + ny * 5 * big,
                    ax - nx * 5 * big,
                    ay - ny * 5 * big,
                    ax - nx * 5 * big,
                    ay - ny * 5 * big,
                    s == app.sounds.locker && app.sounds.lockerT < 1 ? Ui.AMBER : Ui.RED,
                    .9f);
        }
    }
}
