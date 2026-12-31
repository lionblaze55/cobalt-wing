package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.core.Targeting;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.Weapons;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** The ring, the aim marks, the guns' heat and the hit marker. */
final class Crosshair extends Part {
    private static final float ARC = .82f; // Half the sweep of the status arcs, in radians.

    // Half its sweep. It sits at the bottom of the ring.
    private static final float HEAT_ARC = .46f;

    float hitMark, hitSoundAt;

    Crosshair(App a) {
        super(a);
    }

    @Override
    void begin() {
        hitMark = 0;
    }

    /** The reticle. The ring is the missile lock zone; the arcs around it are the ship's vital signs. */
    void draw(float dt) {
        // The nose point sits a little above center in chase view.
        float[] p = scene.camera.project(me.pos.plus(me.rot.forward().times(400)));
        float x = p[0] * ui.w, y = p[1] * ui.h, pi = (float) Math.PI;
        // The ring is drawn at the real lock angle, so it stays honest at any field of view.
        float ring = (float) (ui.h
                / 2
                * Math.tan(Math.toRadians(Targeting.LOCK_CONE_DEG))
                / Math.tan(Math.toRadians(prefs.fov) / 2));
        ui.circle(x, y, ring, 1, Ui.COBALT, .55f);

        // Left: shield outside, hull inside. Right: boost outside, barrel rolls inside. All fill from the bottom.
        float sh = me.st.shield > 0 ? V3.clamp(me.shield / me.st.shield, 0, 1) : 0,
                hl = V3.clamp(me.hull / me.st.hull, 0, 1);
        float r1 = ring + 8, r2 = ring + 14;
        ui.arc(x, y, r2, pi - ARC, pi + ARC, 2.6f, Ui.TRACK, .7f);
        if (sh > .01f) {
            ui.arc(x, y, r2, pi - ARC, pi - ARC + 2 * ARC * sh, 2.6f, Ui.COBALT, 1);
        }
        ui.arc(x, y, r1, pi - ARC, pi + ARC, 1.8f, Ui.TRACK, .7f);
        boolean low = hl < .3f;
        if (hl > .01f && !(low && ((int) (app.time * 5)) % 2 == 0)) {
            ui.arc(x, y, r1, pi - ARC, pi - ARC + 2 * ARC * hl, 1.8f, low ? Ui.RED : Ui.INK, 1);
        }
        ui.arc(x, y, r2, -ARC, ARC, 2.6f, Ui.TRACK, .7f);
        if (me.fuel > .01f) {
            ui.arc(x, y, r2, ARC - 2 * ARC * me.fuel, ARC, 2.6f, Ui.AMBER, me.boosting || me.fuel > .15f ? 1 : .5f);
        }
        int rolls = Math.max(1, me.st.evades);
        float gap = .07f, seg = (2 * ARC - gap * (rolls - 1)) / rolls;
        for (int i = 0; i < rolls; i++) {
            float a1 = ARC - i * (seg + gap);
            ui.arc(x, y, r1, a1 - seg, a1, 1.8f, i < me.evades ? Ui.INK : Ui.TRACK, i < me.evades ? 1 : .7f);
            // Recharging
            if (i == me.evades) {
                ui.arc(x, y, r1, a1 - seg * Math.min(1, me.evadeRegen / me.st.evadeRegen), a1, 1.8f, Ui.DIM, 1);
            }
        }
        heatGauge(x, y, r1, r2, dt);
        float lx = (float) Math.cos(ARC) * (r2 + 4), ly = (float) Math.sin(ARC) * (r2 + 4) + 3;
        ui.text("SHIELD", x - lx, y + ly, 6, Ui.COBALT, .8f, 2);
        ui.text("HULL " + (int) Math.ceil(me.hull), x - lx, y + ly + 9, 6, low ? Ui.RED : Ui.DIM, .9f, 2);
        ui.text("BOOST", x + lx, y + ly, 6, Ui.AMBER, .8f, 0);
        ui.text("ROLL " + me.evades, x + lx, y + ly + 9, 6, Ui.DIM, .9f, 0);

        // Horizon bars either side: they tilt as you bank and slide as you climb or dive.
        float hx = scene.camera.up.y, hy = scene.camera.right.y, hl2 = (float) Math.sqrt(hx * hx + hy * hy);
        if (hl2 > .2f) {
            hx /= hl2;
            hy /= hl2;
            float off = V3.clamp(scene.camera.forward.y * 150, -ring * .7f, ring * .7f),
                    ox = x - hy * off,
                    oy = y + hx * off;
            for (int side = -1; side <= 1; side += 2) {
                for (int d = 0; d < 3; d++) {
                    float a0 = (ring + 26 + d * 20) * side, a1 = (ring + 40 + d * 20) * side;
                    ui.line(ox + hx * a0, oy + hy * a0, ox + hx * a1, oy + hy * a1, 1.1f, Ui.COBALT, .7f);
                }
                float e = (ring + 82) * side;
                ui.line(
                        ox + hx * e + hy * 5,
                        oy + hy * e - hx * 5,
                        ox + hx * e - hy * 5,
                        oy + hy * e + hx * 5,
                        1.1f,
                        Ui.COBALT,
                        .7f);
            }
        }
        ui.line(x - 9, y, x - 3, y, 1.1f, Ui.INK, .9f);
        ui.line(x + 3, y, x + 9, y, 1.1f, Ui.INK, .9f);
        ui.line(x, y - 9, x, y - 3, 1.1f, Ui.INK, .9f);
        ui.line(x, y + 3, x, y + 9, 1.1f, Ui.INK, .9f);
        railGauge(x, y);
        // Hit marker: four ticks snap in around the crosshair when a shot lands, red on a kill.
        if (hitMark > 0) {
            hitMark -= dt;
            boolean kill = app.hud.killBanner.left > 2.05f;
            float a = Math.min(1, hitMark * 9), in = kill ? 7 : 5, out = kill ? 15 : 11;
            for (int i = 0; i < 4; i++) {
                float sx = (i & 1) == 0 ? 1 : -1, sy = (i & 2) == 0 ? 1 : -1;
                ui.line(
                        x + sx * in,
                        y + sy * in,
                        x + sx * out,
                        y + sy * out,
                        kill ? 2 : 1.5f,
                        kill ? Ui.RED : 0xFFFFFF,
                        a);
            }
        }
    }

    /** The railgun charging: a ring closes around the crosshair, turns green for a perfect shot, then stays white. */
    private void railGauge(float x, float y) {
        if (me.charge <= 0) {
            return;
        }
        float full = Math.min(1, me.charge / Secondary.CHARGE), pi = (float) Math.PI;
        boolean perfect = Weapons.isPerfect(me);
        ui.circle(x, y, 19, 1, Ui.INK, .3f);
        ui.arc(
                x,
                y,
                19,
                -pi / 2,
                -pi / 2 + 2 * pi * full,
                perfect ? 5 : full < 1 ? 2.4f : 3,
                perfect ? Ui.GREEN : full < 1 ? Ui.COBALT : 0xFFFFFF,
                1);
        // Four marks run in with it, to feel the moment coming.
        float far = 19 + 16 * (1 - full);
        for (int i = 0; i < 4 && full < 1; i++) {
            float c = (float) Math.cos(i * pi / 2 + pi / 4), s = (float) Math.sin(i * pi / 2 + pi / 4);
            ui.line(x + c * far, y + s * far, x + c * (far + 6), y + s * (far + 6), 1.6f, Ui.INK, .4f + .6f * full);
        }
    }

    static int heatColor(float h) {
        return h > .8f ? Ui.RED : h > .55f ? Ui.AMBER : Ui.INK;
    }

    /** Gun heat, under the ring. Once the guns cook off it turns into the reset gauge: a needle, and a green window. */
    private void heatGauge(float x, float y, float r1, float r2, float dt) {
        float mid = (float) Math.PI / 2, a0 = mid + HEAT_ARC, full = 2 * HEAT_ARC; // Left to right
        app.controls.resetFlash = Math.max(0, app.controls.resetFlash - dt);
        if (app.controls.resetFlash > 0) {
            ui.arc(x, y, r1 + 2, a0 - full, a0, 7, Ui.GREEN, app.controls.resetFlash * 2);
            ui.text("RESET", x, y + r2 + 9, 8, Ui.GREEN, Math.min(1, app.controls.resetFlash * 4), 1);
            return;
        }
        if (me.ventT <= 0) {
            if (me.heat < .02f) {
                return;
            }
            ui.arc(x, y, r1, a0 - full, a0, 1.8f, Ui.TRACK, .7f);
            ui.arc(x, y, r1, a0 - full * me.heat, a0, me.heat > .8f ? 3.2f : 2.2f, heatColor(me.heat), 1);
            return;
        }
        // Done here; the host's word is on its way.
        if (app.controls.resetTry == 1) {
            return;
        }
        int g = me.loadout.gun;
        float all = Gun.ALL[g].vent, at = Weapons.ventAge(me) / all;
        boolean open = app.controls.resetTry == 0, now = open && Weapons.canReset(me);
        ui.arc(x, y, r1 + 2, a0 - full, a0, 7, 0x3A1420, .85f);
        ui.arc(x, y, r1 + 2, a0 - full * at, a0, 7, Ui.RED, open ? .55f : .8f);
        if (open) {
            ui.arc(
                    x,
                    y,
                    r1 + 2,
                    a0 - full * (Gun.ALL[g].resetAt + Gun.ALL[g].resetFor) / all,
                    a0 - full * Gun.ALL[g].resetAt / all,
                    7,
                    Ui.GREEN,
                    now ? 1 : .75f);
        }
        float n = a0 - full * V3.clamp(at, 0, 1), c = (float) Math.cos(n), s = (float) Math.sin(n);
        ui.line(x + c * (r1 - 5), y + s * (r1 - 5), x + c * (r1 + 9), y + s * (r1 + 9), 2.4f, 0xFFFFFF, 1);
        ui.text(
                !open ? "COOLING" : prefs.resets < 3 ? "TAP GUN ON GREEN" : "OVERHEAT",
                x,
                y + r2 + 9,
                8,
                now ? Ui.GREEN : Ui.RED,
                1,
                1);
    }
}
