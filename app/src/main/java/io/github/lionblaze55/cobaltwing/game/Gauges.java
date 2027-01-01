package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Lesson.Tool;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.Orders;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.Weapons;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** Hull, shield, speed and boost, and the buttons to fly and fight with. */
final class Gauges extends Part {
    /** For arcs that start at the top and go around. In radians. */
    private static final float TOP = -1.5708f, TURN = 6.2832f;

    Gauges(App a) {
        super(a);
    }

    void draw() {
        if (app.coach.has(Tool.THROTTLE)) {
            throttle();
        }
        if (app.coach.has(Tool.GUN)) {
            gunButton();
        }
        if (app.coach.has(Tool.MISSILE)) {
            secondaryButton();
        }
        rollAndBoost();
        if (!app.coach.on()) {
            modules();
        }
        topButtons();
        if (!tilting()) {
            app.controls.stick.draw();
        }
    }

    /** A ladder of thin segments at the right edge, with a mark where your thumb set it. The top one is boost. */
    private void throttle() {
        float x = ui.w - 44, y = Controls.GAUGE_Y, w = 26, h = Controls.GAUGE_H;
        int steps = 11;
        float step = h / steps;
        for (int k = 0; k < steps; k++) {
            float sy = y + h - (k + 1) * step + 2.5f;
            if (k == steps - 1) {
                ui.rect(x + 6, sy, w - 12, step - 5, Ui.AMBER, me.boosting ? .95f : .35f);
            } else {
                boolean lit = (k + .5f) / (steps - 1) <= me.throttle + .02f;
                ui.rect(x + 6, sy, w - 12, step - 5, lit ? Ui.COBALT : 0x2C3F5C, lit ? .95f : .6f);
            }
        }
        float set = y + h - (h - step) * app.controls.throttleSet;
        ui.quad(x - 5, set - 4, x + 2, set, x - 5, set + 4, x - 5, set + 4, Ui.INK, 1);
        ui.text("" + (int) me.speed, x + w / 2, y + h + 4, 7, Ui.INK, .9f, 1);
    }

    // ---- The round buttons ----

    private void gunButton() {
        float x = ui.w - 74, y = ui.h - 70, r = 50;
        int tried = app.controls.resetTry;
        boolean cooked = me.ventT > 0 && tried != 1, blocked = cooked && !(tried == 0 && Weapons.canReset(me));
        int ink = ring(x, y, r, blocked ? Ui.RED : Ui.GREEN, (me.in.buttons & Input.FIRE) != 0, -1);
        starIcon(x, y, r, ink);
        if (cooked) {
            resetRing(x, y);
        } else if (me.heat > .02f && tried != 1) {
            ui.arc(x, y, 56, TOP, TOP + TURN * me.heat, 3, Crosshair.heatColor(me.heat), .9f);
        }
    }

    /** Around the gun button, clear of the thumb, while the guns cool: a needle, and the green window to reset them. */
    private void resetRing(float x, float y) {
        Gun gun = Gun.ALL[me.loadout.gun];
        float needle = TOP + TURN * V3.clamp(Weapons.ventAge(me) / gun.vent, 0, 1);
        ui.arc(x, y, 56, TOP, needle, 3, Ui.RED, .9f);
        if (app.controls.resetTry == 0) {
            float from = TOP + TURN * gun.resetAt / gun.vent, to = TOP + TURN * (gun.resetAt + gun.resetFor) / gun.vent;
            ui.arc(x, y, 56, from, to, 6, Ui.GREEN, .95f);
        }
        float c = (float) Math.cos(needle), s = (float) Math.sin(needle);
        ui.line(x + c * 51, y + s * 51, x + c * 61, y + s * 61, 2.2f, 0xFFFFFF, 1);
    }

    /** Missiles, torpedoes or the railgun. It lights up white while a lock is held, like the original. */
    private void secondaryButton() {
        float[] p = app.controls.place(Controls.B_MSL);
        float x = p[0], y = p[1], r = p[2];
        boolean rail = me.loadout.secondary == Secondary.RAIL, torpedo = me.loadout.secondary == Secondary.TORPEDO;
        boolean ready = torpedo || (rail ? me.charge >= Secondary.CHARGE : me.lockT >= 1),
                canFire = me.ammo > 0 && ready;
        int c = Ui.DIM;
        if (canFire) {
            c = 0xFFFFFF;
        } else if (rail && me.ammo > 0) {
            c = Ui.INK;
        }
        float reload = me.ammo < me.st.ammo ? me.reload / world.weapons.reloadTime(me) : -1;
        int ink = ring(x, y, r, c, canFire || (me.in.buttons & Input.MISSILE) != 0, reload);
        if (rail) {
            railIcon(x, y, r, ink);
        } else {
            rocketIcon(x, y, r, torpedo ? .2f : .14f, ink);
        }
        ui.text("" + me.ammo, x - r * .4f, y + r * .3f, r > 40 ? 11 : 8, c == Ui.DIM ? Ui.DIM : ink, 1, 1);
    }

    /** The rings inside these show how far they have recharged. */
    private void rollAndBoost() {
        float[] p = app.controls.place(Controls.B_ROLL);
        boolean can = me.evades > 0 && me.evadeCd <= 0, pressed = (me.in.buttons & Input.ROLL) != 0;
        float back = me.evades >= me.st.evades ? 1 : me.evadeRegen / me.st.evadeRegen;
        if (p != null) {
            labeled("ROLL", "" + me.evades, p[0], p[1], p[2], can ? Ui.INK : Ui.DIM, pressed, back);
        }
        p = app.controls.place(Controls.B_BOOST);
        int c = me.boosting || me.fuel > .15f ? Ui.AMBER : Ui.DIM;
        if (p != null) {
            labeled("BOOST", null, p[0], p[1], p[2], c, me.boosting, me.fuel);
        }
    }

    /** Buttons that are only there if the ship carries what they are for. */
    private void modules() {
        float x = ui.w - 228;
        if (me.st.cloak) {
            int c = me.cloakCd <= 0 ? Ui.COBALT : Ui.DIM;
            labeled("CLOAK", null, x, ui.h - 104, 25, c, me.cloaked(), -1);
        }
        if (me.st.batteries > 0) {
            labeled("CELL", "" + me.batteries, x, ui.h - 158, 25, Ui.COBALT, false, -1);
        }
    }

    /** A round button with a word in it, and maybe a number under that. */
    private void labeled(String label, String count, float x, float y, float r, int c, boolean pressed, float charge) {
        int ink = ring(x, y, r, c, pressed, charge);
        float size = r > 40 ? 11 : r > 30 ? 8 : 6;
        ui.text(label, x, count != null ? y - size * 1.2f : y - size / 2, size, ink, .95f, 1);
        if (count != null) {
            ui.text(count, x, y + size * .25f, size, c == Ui.DIM ? Ui.DIM : ink, 1, 1);
        }
    }

    /**
     * What the round buttons share: a thin ring that fills when pressed. charge from 0 to 1 draws a recharge arc inside
     * it; below zero draws none. White and pressed makes it bright. Returns the color for what goes inside.
     */
    private int ring(float x, float y, float r, int c, boolean pressed, float charge) {
        boolean bright = pressed && c == 0xFFFFFF;
        ui.disc(x, y, r, pressed ? c : 0x040C1C, pressed && !bright ? .32f : pressed ? .2f : .28f);
        ui.circle(x, y, r, bright ? 2.6f : 1.1f, c, bright ? 1 : .85f);
        if (bright) {
            ui.circle(x, y, r + 4 + 3 * (float) Math.sin(app.time * 9), 1, c, .45f);
        }
        if (charge >= 0) {
            ui.arc(x, y, r - 3.5f, TOP, TOP + TURN * V3.clamp(charge, 0, 1), 2, c, .9f);
        }
        return bright ? 0xFFFFFF : Ui.INK;
    }

    // ---- Icons on them ----

    /** The guns: a star of eight rays. */
    private void starIcon(float x, float y, float r, int ink) {
        for (int i = 0; i < 8; i++) {
            float a = i * .7854f + .3927f, from = r * .16f, to = r * (i % 2 == 0 ? .5f : .34f);
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            ui.line(x + c * from, y + s * from, x + c * to, y + s * to, 1.2f, ink, .95f);
        }
        ui.disc(x, y, r * .09f, ink, 1);
    }

    /** Two rails with a slug between them, pointing up and to the right. */
    private void railIcon(float x, float y, float r, int ink) {
        float d = .7071f, l = r * .46f, gap = r * .15f, cx = x + r * .1f, cy = y - r * .1f;
        for (int e = -1; e <= 1; e += 2) {
            float o = d * gap * e;
            ui.line(cx - d * l + o, cy + d * l + o, cx + d * l + o, cy - d * l + o, 2, ink, .95f);
        }
        ui.line(cx - d * l * .2f, cy + d * l * .2f, cx + d * l * 1.35f, cy - d * l * 1.35f, 3, ink, .95f);
    }

    /** A rocket pointing up and to the right. wide is half its width, as a part of r. */
    private void rocketIcon(float x, float y, float r, float wide, int ink) {
        float d = .7071f, l = r * .95f, w = d * (r * wide), cx = x + r * .12f, cy = y - r * .12f;
        // The tail, where the nose begins, its tip, and how far up the fins reach.
        float tx = cx - d * l * .5f, ty = cy + d * l * .5f, nx = cx + d * l * .22f, ny = cy - d * l * .22f;
        float px = cx + d * l * .5f, py = cy - d * l * .5f, f = d * l * .22f;
        ui.quad(tx - w, ty - w, nx - w, ny - w, nx + w, ny + w, tx + w, ty + w, ink, .95f);
        ui.quad(nx - w, ny - w, px, py, px, py, nx + w, ny + w, ink, .95f);
        ui.quad(tx - w, ty - w, tx - 2 * w, ty - 4 * w, tx + f - w, ty - f - w, tx - w, ty - w, ink, .95f);
        ui.quad(tx + w, ty + w, tx + 4 * w, ty + 2 * w, tx + f + w, ty - f + w, tx + w, ty + w, ink, .95f);
    }

    // ---- The small buttons along the top ----

    private void topButtons() {
        if (world.orders.wingman(me.team) != null
                && small("WING: " + Orders.NAMES[world.orders.given[me.team]], 8, 62, 112, 22, 2, 10, 8)) {
            app.controls.orderTap = true;
        }
        if (small("II", ui.w - 112, 10, 24, 24, 10, 14, 9)) {
            app.pause();
        }
        if (small(Settings.VIEW_SHORT[prefs.view], 8, 10, 54, 22, 10, 2, 2)) {
            prefs.view = (prefs.view + 1) % 3;
            save();
        }
        if (!(app.coach.on() && world.school.basics())
                && small(prefs.fighter ? "FIGHTER" : "INTERCEPTOR", 8, 36, 112, 22, 2, 2, 8)) {
            app.controls.changeFlight();
        }
        if (tilting() && small("CENTER", 66, 10, 54, 22, 10, 2, 2)) {
            plat.recenterTilt();
            app.hud.status("CENTERED");
        }
    }

    /** Draws one, and says if it was tapped. It answers to a bit more room than it draws: above, below and beside. */
    private boolean small(String label, float x, float y, float w, float h, float above, float below, float beside) {
        float hx = x - beside, hy = y - above, hw = w + 2 * beside, hh = h + above + below;
        ui.rect(x, y, w, h, hovering(hx, hy, hw, hh) ? Ui.PRESSED : Ui.PANEL, .55f);
        ui.rect(x, y + h - 1, w, 1, Ui.COBALT, .85f);
        ui.text(label, x + w / 2, y + h / 2 - 3.5f, 7, Ui.INK, 1, 1);
        return tappedIn(hx, hy, hw, hh);
    }
}
