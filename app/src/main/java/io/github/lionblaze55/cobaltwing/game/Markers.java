package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Hill;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** Brackets and names on what is in view, and arrows toward what isn't. */
final class Markers extends Part {
    Markers(App a) {
        super(a);
    }

    // ---- Everyone in view ----

    /** Marks everyone in view, and your target last so it stays on top. */
    void targets() {
        for (Ship s : world.ships) {
            if (s.alive && s.active && s != me && !s.cloaked() && s.id != me.target) {
                ship(s);
            }
        }
        for (Body b : world.bodies) {
            if (b.alive && b.destructible() && World.BODY_ID + b.id != me.target) {
                body(b);
            }
        }
        if (me.alive && world.targeting.alive(me.target)) {
            target();
        }
    }

    /** Corners around a fighter: blue for friends, red for enemies, amber for aces. */
    private void ship(Ship s) {
        float[] p = scene.camera.project(s.pos);
        if (p[2] < 1 || p[0] < -.1f || p[0] > 1.1f || p[1] < -.1f || p[1] > 1.1f) {
            return;
        }
        float x = p[0] * ui.w, y = p[1] * ui.h, r = Math.max(5, 420 / Math.max(50, s.pos.dist(me.pos)) * 5);
        boolean foe = s.team != me.team;
        bracket(x, y, r, !foe ? Ui.COBALT : s.ace ? Ui.AMBER : Ui.RED, .75f);
        if (!foe) {
            ui.text(s.name, x, y + r + 3, 6.5f, Ui.COBALT, .9f, 1);
        } else if (s.ace) {
            ui.text(s.label(), x, y + r + 3, 6.5f, Ui.AMBER, .9f, 1);
        }
    }

    /** Generators, turrets, transports, and the parts of a dreadnought. */
    private void body(Body b) {
        float[] p = scene.camera.project(b.pos);
        if (p[2] < 1 || p[0] < 0 || p[0] > 1 || p[1] < 0 || p[1] > 1) {
            return;
        }
        float x = p[0] * ui.w, y = p[1] * ui.h, d = b.pos.dist(me.pos);
        float r = Math.max(6, b.radius * 340f / Math.max(60, d));
        if (b.guarded) {
            if (d < 900) {
                String what = b.kind == Body.CORE ? "CORE SHIELDED" : "REACTOR SHIELDED";
                ui.text(what, x, y + r + 3, 6, Ui.DIM, .9f, 1);
            }
            return;
        }
        boolean flak = b.parent >= 0 && b.kind == Body.TURRET;
        int c = b.team == me.team ? Ui.COBALT : Ui.AMBER;
        if (flak) { // A dreadnought has dozens. Only the near ones get a bracket, and no name.
            if (d <= 800) {
                bracket(x, y, r, c, .5f);
            }
            return;
        }
        bracket(x, y, r, c, .8f);
        // From afar the names of the three engines would pile up.
        if (b.kind == Body.ENGINE && d > 750) {
            return;
        }
        boolean coreRun = world.mission != null && world.mission.objective == Mission.CORE_RUN;
        if (b.parent >= 0 || d < 900 || b.kind == Body.GENERATOR || b.kind == Body.TURRET && coreRun) {
            ui.text(b.name, x, y + r + 3, 6.5f, c, .9f, 1);
        }
        if (b.maxHp > 1) {
            bar(x - r, y - r - 4, r * 2, 2, b.hp / b.maxHp, Ui.GREEN);
        }
    }

    /** The four corners of a square with its middle at x, y. */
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

    // ---- Your target ----

    /** Everything about the one you are after. */
    private void target() {
        V3 at = world.targeting.pos(me.target);
        float[] p = scene.camera.project(at);
        if (p[2] < 1) {
            return;
        }
        float x = p[0] * ui.w, y = p[1] * ui.h, r = 13;
        ui.circle(x, y, r, 1.2f, Ui.RED, 1);
        if (me.lockT > 0) {
            // White brackets flash about four times a second while they close in, then hold steady on a full lock.
            boolean on = me.lockT >= 1 || (int) (app.time * 7.5f) % 2 == 0;
            float lr = 11 + (1 - me.lockT) * 30;
            if (on) {
                bracket(x, y, lr, 0xFFFFFF, 1);
                bracket(x, y, lr + .8f, 0xFFFFFF, 1);
            }
        }
        targetInfo(x + r + 5, y - r, at.dist(me.pos));
        boolean covered = world.targeting.hidden(me, me.target);
        if (covered) {
            ui.text("BLOCKED", x, y + r + 5, 6, Ui.DIM, .9f, 1);
        } else if (me.ammo == 0 && me.st.ammo > 0) {
            // Out of missiles nothing can lock. Say so, where the lock brackets would be.
            int wait = (int) Math.ceil(Math.max(.1f, world.weapons.reloadTime(me) - me.reload));
            String what = me.loadout.secondary == Secondary.RAIL ? "SLUG IN " : "MISSILE IN ";
            ui.text(what + wait, x, y + r + 5, 6, Ui.AMBER, .9f, 1);
        }
        aimBox(!covered);
    }

    /** Name, distance and how much is left. */
    private void targetInfo(float x, float y, float d) {
        Ship s = me.target < World.BODY_ID ? world.ships.get(me.target) : null;
        Body b = s == null ? world.bodies.get(me.target - World.BODY_ID) : null;
        ui.text(s != null ? s.label() : b.name, x, y, 6.5f, s != null && s.ace ? Ui.AMBER : Ui.RED, 1, 0);
        ui.text((int) d + "M", x, y + 9, 6, Ui.RED, 1, 0);
        if (s != null) { // Shield over hull
            bar(x, y + 19, 30, 1.6f, s.shield / Math.max(1, s.st.shield), Ui.COBALT);
            bar(x, y + 22, 30, 1.6f, s.hull / s.st.hull, Ui.INK);
        } else {
            bar(x, y + 19, 30, 1.6f, b.hp / b.maxHp, Ui.INK);
        }
    }

    /**
     * Where to point: ahead of the target for the guns, and straight at it for a railgun that is charging. Green while a
     * shot would hit, if the target flies on like that.
     */
    private void aimBox(boolean open) {
        boolean rail = me.charge > 0;
        V3 at = rail ? world.targeting.pos(me.target) : world.targeting.intercept(me, me.target);
        float[] p = at == null ? null : scene.camera.project(at);
        if (p != null && p[2] > 1) {
            boolean hits = open
                    && (rail ? world.targeting.railOnCourse(me, me.target) : world.targeting.onCourse(me, me.target));
            float w = hits ? 1.8f : 1.2f;
            ui.box(p[0] * ui.w - 6, p[1] * ui.h - 6, 12, 12, w, hits ? Ui.GREEN : Ui.AMBER, 1);
        }
    }

    private void bar(float x, float y, float w, float h, float part, int color) {
        ui.rect(x, y, w, h, Ui.TRACK, 1);
        ui.rect(x, y, w * V3.clamp(part, 0, 1), h, color, 1);
    }

    // ---- Out of view ----

    /** Red arrows at the edge of a ring point toward enemies that are off screen. */
    void arrows() {
        float W = ui.w, H = ui.h, cx = W / 2, cy = H / 2, ringR = H * .36f;
        for (Ship s : world.ships) {
            if (!s.alive || !s.active || s.team == me.team || s.cloaked() || world.env.radarJam) {
                continue;
            }
            V3 rel = s.pos.minus(scene.camera.pos);
            float x = rel.dot(scene.camera.right), y = rel.dot(scene.camera.up);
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

    // ---- The hill ----

    /** King of the hill: where the hill is and how far, on screen or as an arrow at the edge. */
    void hill() {
        if (world.cfg.mode != World.MODE_KOTH || !me.alive) {
            return;
        }
        float d = world.hill.pos.dist(me.pos);
        int c = Ui.RED;
        if (world.hill.owner == me.team) {
            c = Ui.COBALT;
        } else if (world.hill.owner < 0) {
            c = Ui.INK;
        } else if (world.hill.owner == 2) {
            c = Ui.AMBER; // Both teams are in it.
        }
        if (d < Hill.RADIUS) {
            app.hud.notice(world.hill.owner == 2 ? "CONTESTED" : "HOLDING THE HILL", 9, c, 1);
            return;
        }
        V3 rel = world.hill.pos.minus(scene.camera.pos);
        float x = rel.dot(scene.camera.right), y = rel.dot(scene.camera.up);
        float[] p = scene.camera.project(world.hill.pos);
        if (p[2] > 1 && p[0] > .17f && p[0] < .76f && p[1] > .22f && p[1] < .86f) {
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
}
