package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.Orders;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.Weapons;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** Hull, shield, speed and boost, and the buttons to fly and fight with. */
final class Gauges extends Part {
    Gauges(App a) {
        super(a);
    }

    void draw() {
        float W = ui.w, H = ui.h;
        // Throttle: a ladder of thin segments. The top one is boost.
        float gx = W - 44, gy = Controls.GAUGE_Y, gw = 26, gh = Controls.GAUGE_H;
        int steps = 11;
        float ph = gh / steps;
        for (int k = 0; k < steps; k++) {
            float py = gy + gh - (k + 1) * ph;
            boolean top = k == steps - 1, lit = top ? me.boosting : (k + .5f) / (steps - 1) <= me.throttle + .02f;
            ui.rect(
                    gx + 6,
                    py + 2.5f,
                    gw - 12,
                    ph - 5,
                    top ? Ui.AMBER : lit ? Ui.COBALT : 0x2C3F5C,
                    lit ? .95f : top ? .35f : .6f);
        }
        float ty = gy + gh - (gh - ph) * app.controls.throttleSet;
        ui.quad(gx - 5, ty - 4, gx + 2, ty, gx - 5, ty + 4, gx - 5, ty + 4, Ui.INK, 1);
        ui.text("" + (int) me.speed, gx + gw / 2, gy + gh + 4, 7, Ui.INK, .9f, 1);
        boolean tiltMode = tilting();
        float[] pm = app.controls.place(Controls.B_MSL),
                pr = app.controls.place(Controls.B_ROLL),
                pb = app.controls.place(Controls.B_BOOST);
        boolean cooked = me.ventT > 0 && app.controls.resetTry != 1;
        round(
                W - 74,
                H - 70,
                50,
                "GUN",
                cooked && !(app.controls.resetTry == 0 && Weapons.canReset(me)) ? Ui.RED : Ui.GREEN,
                (me.in.buttons & Input.FIRE) != 0,
                null,
                -1);
        // Around the button, clear of the thumb: heat, or the reset with its window.
        float up = -1.5708f, turn = 6.2832f;
        int gun = me.loadout.gun;
        if (cooked) {
            float all = Gun.ALL[gun].vent, n = up + turn * V3.clamp(Weapons.ventAge(me) / all, 0, 1);
            ui.arc(W - 74, H - 70, 56, up, n, 3, Ui.RED, .9f);
            if (app.controls.resetTry == 0) {
                ui.arc(
                        W - 74,
                        H - 70,
                        56,
                        up + turn * Gun.ALL[gun].resetAt / all,
                        up + turn * (Gun.ALL[gun].resetAt + Gun.ALL[gun].resetFor) / all,
                        6,
                        Ui.GREEN,
                        .95f);
            }
            ui.line(
                    W - 74 + (float) Math.cos(n) * 51,
                    H - 70 + (float) Math.sin(n) * 51,
                    W - 74 + (float) Math.cos(n) * 61,
                    H - 70 + (float) Math.sin(n) * 61,
                    2.2f,
                    0xFFFFFF,
                    1);
        } else if (me.heat > .02f && app.controls.resetTry != 1) {
            ui.arc(W - 74, H - 70, 56, up, up + turn * me.heat, 3, Crosshair.heatColor(me.heat), .9f);
        }
        boolean rail = me.loadout.secondary == Secondary.RAIL, torpedo = me.loadout.secondary == Secondary.TORPEDO;
        boolean canFire = me.ammo > 0 && (torpedo || (rail ? me.charge >= Secondary.CHARGE : me.lockT >= 1));
        // The missile button lights up white while a lock is held, like the original.
        round(
                pm[0],
                pm[1],
                pm[2],
                rail ? "RAIL" : torpedo ? "TORP" : "MSL",
                canFire ? 0xFFFFFF : rail && me.ammo > 0 ? Ui.INK : Ui.DIM,
                canFire || (me.in.buttons & Input.MISSILE) != 0,
                "" + me.ammo,
                me.ammo < me.st.ammo ? me.reload / world.weapons.reloadTime(me) : -1);
        // The rings on ROLL and BOOST show how far they have recharged.
        boolean canRoll = me.evades > 0 && me.evadeCd <= 0;
        round(
                pr[0],
                pr[1],
                pr[2],
                "ROLL",
                canRoll ? Ui.INK : Ui.DIM,
                (me.in.buttons & Input.ROLL) != 0,
                "" + me.evades,
                me.evades >= me.st.evades ? 1 : me.evadeRegen / me.st.evadeRegen);
        round(
                pb[0],
                pb[1],
                pb[2],
                "BOOST",
                me.boosting || me.fuel > .15f ? Ui.AMBER : Ui.DIM,
                me.boosting,
                null,
                me.fuel);
        if (me.st.cloak) {
            round(W - 228, H - 104, 25, "CLOAK", me.cloakCd <= 0 ? Ui.COBALT : Ui.DIM, me.cloaked(), null, -1);
        }
        if (me.st.batteries > 0) {
            round(W - 228, H - 158, 25, "CELL", Ui.COBALT, false, "" + me.batteries, -1);
        }
        if (world.orders.wingman(me.team) != null) {
            if (small("WING: " + Orders.NAMES[world.orders.given[me.team]], 8, 62, 112, 22, 2, 10, 8)) {
                app.controls.orderTap = true;
            }
        }
        if (small("II", W - 112, 10, 24, 24, 10, 14, 9)) {
            app.pause();
        }
        if (small(Settings.VIEW_SHORT[prefs.view], 8, 10, 54, 22, 10, 2, 2)) {
            prefs.view = (prefs.view + 1) % 3;
            save();
        }
        if (small(prefs.fighter ? "FIGHTER" : "INTERCEPTOR", 8, 36, 112, 22, 2, 2, 8)) {
            app.controls.changeFlight();
        }
        if (tiltMode) {
            if (small("CENTER", 66, 10, 54, 22, 10, 2, 2)) {
                plat.recenterTilt();
                app.hud.status("CENTERED");
            }
        } else {
            app.controls.stick.draw();
        }
    }

    /**
     * The small buttons along the top. Each answers to a bit more room than it draws: above, below and to the sides.
     */
    private boolean small(String label, float x, float y, float w, float h, float above, float below, float beside) {
        float hx = x - beside, hy = y - above, hw = w + 2 * beside, hh = h + above + below;
        ui.rect(x, y, w, h, hovering(hx, hy, hw, hh) ? Ui.PRESSED : Ui.PANEL, .55f);
        ui.rect(x, y + h - 1, w, 1, Ui.COBALT, .85f);
        ui.text(label, x + w / 2, y + h / 2 - 3.5f, 7, Ui.INK, 1, 1);
        return tappedIn(hx, hy, hw, hh);
    }

    /**
     * Round flight button: a thin ring that fills when pressed. charge from 0 to 1 draws a recharge arc inside
     * it; below zero draws none. The laser and missile buttons carry icons, like the original.
     */
    private void round(float x, float y, float r, String label, int c, boolean pressed, String sub, float charge) {
        // The missile button with a lock held: bright, but still a ring.
        boolean lit = pressed && c == 0xFFFFFF;
        ui.disc(x, y, r, pressed ? c : 0x040C1C, pressed ? (lit ? .2f : .32f) : .28f);
        ui.circle(x, y, r, lit ? 2.6f : 1.1f, c, lit ? 1 : .85f);
        if (lit) {
            ui.circle(x, y, r + 4 + 3 * (float) Math.sin(app.time * 9), 1, c, .45f);
        }
        if (charge >= 0) {
            ui.arc(x, y, r - 3.5f, -1.5708f, -1.5708f + 6.2832f * V3.clamp(charge, 0, 1), 2, c, .9f);
        }
        int ink = lit ? 0xFFFFFF : Ui.INK;
        if (label.equals("GUN")) {
            for (int i = 0; i < 8; i++) {
                float a = i * .7854f + .3927f, l0 = r * .16f, l1 = r * (i % 2 == 0 ? .5f : .34f);
                ui.line(
                        x + (float) Math.cos(a) * l0,
                        y + (float) Math.sin(a) * l0,
                        x + (float) Math.cos(a) * l1,
                        y + (float) Math.sin(a) * l1,
                        1.2f,
                        ink,
                        .95f);
            }
            ui.disc(x, y, r * .09f, ink, 1);
            return;
        }
        if (label.equals("RAIL")) {
            // Two rails with a slug between them, pointing up and to the right.
            float d = .7071f, l = r * .46f, gap = r * .15f, cx = x + r * .1f, cy = y - r * .1f;
            for (int e = -1; e <= 1; e += 2) {
                float ox = d * gap * e, oy = d * gap * e;
                ui.line(cx - d * l + ox, cy + d * l + oy, cx + d * l + ox, cy - d * l + oy, 2, ink, .95f);
            }
            ui.line(cx - d * l * .2f, cy + d * l * .2f, cx + d * l * 1.35f, cy - d * l * 1.35f, 3, ink, .95f);
            ui.text(sub, x - r * .4f, y + r * .3f, r > 40 ? 11 : 8, c == Ui.DIM ? Ui.DIM : ink, 1, 1);
            return;
        }
        if (label.equals("MSL") || label.equals("TORP")) {
            // A rocket pointing up and to the right, with the count beside it.
            float d = .7071f,
                    L = r * .95f,
                    wd = r * (label.equals("TORP") ? .2f : .14f),
                    cx = x + r * .12f,
                    cy = y - r * .12f;
            float tx = cx - d * L * .5f, ty = cy + d * L * .5f, nx = cx + d * L * .22f, ny = cy - d * L * .22f;
            ui.quad(
                    tx - d * wd,
                    ty - d * wd,
                    nx - d * wd,
                    ny - d * wd,
                    nx + d * wd,
                    ny + d * wd,
                    tx + d * wd,
                    ty + d * wd,
                    ink,
                    .95f);
            ui.quad(
                    nx - d * wd,
                    ny - d * wd,
                    cx + d * L * .5f,
                    cy - d * L * .5f,
                    cx + d * L * .5f,
                    cy - d * L * .5f,
                    nx + d * wd,
                    ny + d * wd,
                    ink,
                    .95f);
            ui.quad(
                    tx - d * wd,
                    ty - d * wd,
                    tx - d * wd * 3 + d * wd,
                    ty - d * wd * 3 - d * wd,
                    tx + d * L * .22f - d * wd,
                    ty - d * L * .22f - d * wd,
                    tx - d * wd,
                    ty - d * wd,
                    ink,
                    .95f);
            ui.quad(
                    tx + d * wd,
                    ty + d * wd,
                    tx + d * wd * 3 + d * wd,
                    ty + d * wd * 3 - d * wd,
                    tx + d * L * .22f + d * wd,
                    ty - d * L * .22f + d * wd,
                    tx + d * wd,
                    ty + d * wd,
                    ink,
                    .95f);
            float size = r > 40 ? 11 : 8;
            if (sub != null) {
                ui.text(sub, x - r * .4f, y + r * .3f, size, c == Ui.DIM ? Ui.DIM : ink, 1, 1);
            }
            return;
        }
        float size = r > 40 ? 11 : r > 30 ? 8 : 6;
        ui.text(label, x, sub != null ? y - size * 1.2f : y - size / 2, size, ink, .95f, 1);
        if (sub != null) {
            ui.text(sub, x, y + size * .25f, size, c == Ui.DIM ? Ui.DIM : ink, 1, 1);
        }
    }
}
