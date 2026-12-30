package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Synth;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.game.Touches.Touch;

/** Turns fingers and tilt into what the ship should do. */
final class Controls extends Part {
    Controls(App a) { super(a); }

    @Override void begin() { throttleSet = .7f; boostLatch = orderTap = false; stickId = gaugeId = -1; latch = 0; }

    static final float GAUGE_Y = 86, GAUGE_H = 148;
    float throttleSet = .7f;
    int stickId = -1, gaugeId = -1; float stickX, stickY, stickCX, stickCY;
    int latch; private float latchT;

    // Flight buttons. A finger belongs to the button it pressed until it is well clear of it, so a drifting thumb
    // doesn't stop firing, and a finger on the stick or the gauge never sets a button off.
    static final int B_GUN = 0, B_MSL = 1, B_ROLL = 2, B_BOOST = 3, B_CLOAK = 4, B_CELL = 5, B_COUNT = 6;
    private static final int[] BUTTON_BIT = {World.BTN_FIRE, World.BTN_MISSILE, World.BTN_EVADE, World.BTN_BOOST, World.BTN_CLOAK, World.BTN_BATTERY};

    /** Where a button is, as {x, y, radius}, or null if this ship or control doesn't have it. */
    float[] place(int b) {
        float W = ui.w, H = ui.h; boolean t = tilting();
        switch (b) {
            case B_GUN: return new float[]{W - 74, H - 70, 50};
            // With tilt, the left thumb is free: missiles go bottom left, as in the original, with boost above, so both
            // work while the right thumb fires. The stick needs the left thumb, so there they sit on the right.
            case B_MSL: return t ? new float[]{62, H - 62, 46} : new float[]{W - 170, H - 48, 35};
            case B_BOOST: return t ? new float[]{54, H - 146, 30} : new float[]{W - 98, H - 150, 28};
            case B_ROLL: return new float[]{W - 158, H - 134, 30};
            case B_CLOAK: return me.st.cloak ? new float[]{W - 228, H - 104, 25} : null;
            default: return me.st.batteries > 0 ? new float[]{W - 228, H - 158, 25} : null;
        }
    }
    private int buttonAt(Touch t, float slack) {
        int best = -1; float bd = 9;
        for (int b = 0; b < B_COUNT; b++) {
            float[] p = place(b);
            if (p == null) continue;
            float d = (float) Math.sqrt((t.x - p[0]) * (t.x - p[0]) + (t.y - p[1]) * (t.y - p[1]));
            if (d < p[2] + slack && d / p[2] < bd) { bd = d / p[2]; best = b; }
        }
        return best;
    }

    boolean boostLatch, boostDown, boostIgnore; private float boostT;
    boolean orderTap;

    void readControls(float dt) {
        World.Input in = me.in;
        float W = ui.w, H = ui.h;
        boolean useTilt = tilting();
        // ---- Throttle gauge: a finger that lands on it stays with it.
        float gx = W - 44, gy = GAUGE_Y, gh = GAUGE_H;
        if (gaugeId >= 0) {
            boolean alive = false;
            for (Touch t : touches) if (t.key == gaugeId && t.down) alive = true;
            if (!alive) gaugeId = -1;
        }
        for (Touch t : touches) if (t.fresh && t.x > gx - 14 && t.y > gy - 12 && t.y < gy + gh + 6 && gaugeId < 0) gaugeId = t.key;
        // ---- Buttons. A tap that starts and ends between two frames still counts.
        int btn = 0;
        for (Touch t : touches) {
            if (!t.down && !t.fresh || t.key == gaugeId || t.key == stickId) continue;
            float[] p = t.btn >= 0 ? place(t.btn) : null;
            boolean keeps = p != null && (t.x - p[0]) * (t.x - p[0]) + (t.y - p[1]) * (t.y - p[1]) < p[2] * p[2] * 2.9f;
            if (!keeps) t.btn = buttonAt(t, t.fresh ? 8 : 0);
            if (t.btn >= 0) btn |= BUTTON_BIT[t.btn];
        }
        for (Touch t : touches) if (t.key == gaugeId && t.down) {
            throttleSet = V3.clamp(1 - (t.y - gy - gh * .14f) / (gh * .86f), 0, 1);
            if (t.y < gy + gh * .05f) btn |= World.BTN_BOOST; // Well past full, so full throttle doesn't burn boost by accident.
        }
        // ---- Boost: hold it, or tap once and it runs until the tank is empty or you tap again.
        boolean bd = (btn & World.BTN_BOOST) != 0;
        if (bd && !boostDown) { boostT = 0; boostIgnore = boostLatch; boostLatch = false; }
        if (bd) boostT += dt;
        if (!bd && boostDown && boostT < .25f && !boostIgnore) boostLatch = true;
        boostDown = bd;
        if (!me.alive || me.fuel < .02f) boostLatch = false;
        if (boostIgnore && bd) btn &= ~World.BTN_BOOST; else if (boostLatch) btn |= World.BTN_BOOST;
        // ---- Steering
        float pitch = 0, roll = 0;
        if (useTilt) {
            stickId = -1;
            float[] tl = plat.tilt();
            pitch = shapeTilt(tl[0]); roll = shapeTilt(tl[1]);
            if (plat.consumeShake() && prefs.shakeRoll) btn |= World.BTN_EVADE; // Shaking the phone breaks missile locks.
        } else {
            float R = stickTravel();
            for (Touch t : touches) { // A resting thumb trembles by a unit or so. That isn't moving.
                t.still += dt;
                if (Math.abs(t.x - t.mx) + Math.abs(t.y - t.my) > 4) { t.mx = t.x; t.my = t.y; t.still = 0; t.moved = true; }
            }
            boolean idle = false, unused = false;
            if (stickId >= 0) {
                boolean alive = false;
                for (Touch t : touches) if (t.key == stickId && t.down) { alive = true; stickX = t.x; stickY = t.y; idle = t.still > .4f; unused = !t.moved; }
                if (!alive) stickId = -1;
            }
            // Any finger that went down on the left part of the screen steers, even one already resting there. If a
            // palm got there first and just lies still, the next thumb takes over. On an upgrade card, up by the
            // buttons or right at the edge, where palms rest, only a drag steers.
            for (Touch t : touches) if (t.down && t.btn < 0 && t.key != gaugeId && t.key != stickId && t.sx < W * .5f) {
                boolean odd = t.sy <= 66 || app.hud.onCards(t.sx, t.sy), edge = t.sx < EDGE || t.sy > H - EDGE;
                float went = Math.abs(t.x - t.sx) + Math.abs(t.y - t.sy);
                boolean moving = t.moved && t.still < .1f && went > (odd ? 12 : 6);
                if (stickId >= 0 ? !(moving && (idle || unused) || t.fresh && idle && unused && !odd && !edge) : (odd || edge) && !moving) continue;
                if (odd) t.taken = true;
                stickId = t.key; stickX = t.x; stickY = t.y;
                // It always starts centered under the thumb, so touching down never jerks the ship.
                stickCX = Math.max(EDGE, t.fresh || moving ? t.sx : t.x); stickCY = V3.clamp(t.fresh || moving ? t.sy : t.y, EDGE, H - EDGE);
                break;
            }
            if (stickId >= 0) {
                float[] v = stick(stickX, stickY, R);
                roll = v[0]; pitch = v[1];
            }
        }
        if (useTilt ? prefs.tiltInvY : prefs.stickInvY) pitch = -pitch;
        if (useTilt ? prefs.tiltInvX : prefs.stickInvX) roll = -roll;
        in.pitch = pitch; in.roll = roll; in.throttle = throttleSet;
        if (app.debugThrottle >= 0) { in.pitch = 0; in.roll = 0; in.throttle = Math.min(1, app.debugThrottle); btn = app.debugThrottle > 1 ? World.BTN_BOOST : 0; }
        if (orderTap) { orderTap = false; btn |= World.BTN_ORDER; }
        // Cooked off guns: the first fresh tap is the one try at the reset. A tap straight after they quit, thumb still
        // hammering the button, doesn't count. This phone judges it, against the needle it shows.
        boolean fire = (btn & World.BTN_FIRE) != 0;
        if (me.ventT <= 0 || !me.alive) resetTry = 0;
        else if (fire && !fireDown && resetTry == 0 && World.ventAge(me) > .3f) {
            resetTry = World.canReset(me) ? 1 : 2;
            if (resetTry == 1) { btn |= World.BTN_RESET; resetFlash = .5f; synth.play(Synth.S_RESET, .9f); buzz(35); if (prefs.resets < 3) { prefs.resets++; save(); } }
            else synth.play(Synth.S_DENY, .6f);
        }
        fireDown = fire;
        // Brief taps of edge buttons must survive until the next network send, even if a packet is lost.
        int edge = btn & (World.BTN_MISSILE | World.BTN_EVADE | World.BTN_CLOAK | World.BTN_BATTERY | World.BTN_ORDER | World.BTN_RESET);
        if (edge != 0) { latch |= edge; latchT = app.net.client != null ? .12f : .05f; }
        else if (latchT > 0) { latchT -= dt; if (latchT <= 0) latch = 0; }
        in.buttons = btn | latch;
    }

    boolean fireDown, heardVent; int resetTry; float resetFlash; // resetTry: 1 hit, 2 missed.

    private static final float EDGE = 18; // The closest the stick's center comes to the edge of the screen.

    /** How far the thumb travels for full deflection. Sensitivity shortens it; it never caps the turn. */
    float stickTravel() { return V3.clamp(52 / prefs.sensitivity, 30, 104); }

    /**
     * Turns the thumb's place into {roll, pitch}. Near an edge of the screen the travel to that side shrinks to the
     * room there is, so a full turn is always in reach. The base follows a thumb that slides past the rim, so
     * reversing answers at once. Diagonals reach full deflection on both axes at the rim, like any other direction.
     */
    float[] stick(float x, float y, float R) {
        float H = ui.h, dx = x - stickCX, dy = y - stickCY;
        float rx = dx < 0 ? V3.clamp(stickCX - 6, 12, R) : R, ry = dy < 0 ? R : V3.clamp(H - 6 - stickCY, 12, R);
        float u = dx / rx, v = dy / ry, len = (float) Math.sqrt(u * u + v * v);
        if (len > 1) {
            stickCX = Math.max(EDGE, x - dx / len); stickCY = V3.clamp(y - dy / len, EDGE, H - EDGE);
            u /= len; v /= len; len = 1;
        }
        if (len < .08f) return new float[]{0, 0};
        float a = (len - .08f) / .92f;
        a *= .55f + .45f * a; // Fine aim near the middle, full turn at the rim.
        float big = Math.max(Math.abs(u), Math.abs(v)), k = a / big;
        // A push that is nearly straight is straight: a few degrees of slant shouldn't climb or dive.
        return new float[]{square(u, big) * k, square(v, big) * k};
    }
    private static float square(float v, float big) {
        float r = Math.abs(v) / big, lean = .12f;
        return r <= lean ? 0 : Math.signum(v) * big * (r - lean) / (1 - lean);
    }

    /** Small dead zone and a gentle curve: fine aim near center, full stick at about 18 degrees. */
    private float shapeTilt(float rad) {
        float full = .31f / prefs.sensitivity, dead = .02f; // Players in StarPagga footage steer with 10 to 15 degrees.
        float a = Math.abs(rad);
        if (a < dead) return 0;
        float v = Math.min(1, (a - dead) / (full - dead));
        v = v * (.45f + .55f * v);
        return rad < 0 ? -v : v;
    }
}
