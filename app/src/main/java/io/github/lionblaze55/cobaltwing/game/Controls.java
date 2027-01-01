package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Lesson.Tool;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.Weapons;
import io.github.lionblaze55.cobaltwing.game.Touches.Touch;
import io.github.lionblaze55.cobaltwing.sound.Sound;

/** Turns fingers and tilt into what the ship should do. */
final class Controls extends Part {
    /** The throttle at the right edge: its top and its height. */
    static final float GAUGE_Y = 86, GAUGE_H = 148;
    // The round buttons, and what each of them presses.
    static final int B_GUN = 0, B_MSL = 1, B_ROLL = 2, B_BOOST = 3, B_CLOAK = 4, B_CELL = 5, B_COUNT = 6;
    private static final int[] BUTTON_BIT = {
        Input.FIRE, Input.MISSILE, Input.ROLL, Input.BOOST, Input.CLOAK, Input.BATTERY
    };
    /** Buttons that act once per press. */
    private static final int ONCE =
            Input.MISSILE | Input.ROLL | Input.CLOAK | Input.BATTERY | Input.ORDER | Input.RESET;

    final Stick stick = new Stick(app);
    /** Where the thumb left the throttle, from 0 to 1. */
    float throttleSet = .7f;
    /** Set when WING is tapped. */
    boolean orderTap;

    /** Boost runs on its own after a tap. */
    boolean boostLatch;
    /** Whether BOOST was down last frame, and whether this press only ends what the last tap started. */
    private boolean boostDown, boostIgnore;
    /** How long it has been down. A short press is a tap. */
    private float boostT;

    /** The one try at resetting guns that cooked off: 0 not used yet, 1 hit, 2 missed. */
    int resetTry;
    /** Counts down while RESET shows. */
    float resetFlash;

    private boolean fireDown;

    // Taps are held a moment longer than they last, so that no step of the match and no packet misses them.
    private int latch;
    private float latchT;

    Controls(App a) {
        super(a);
    }

    @Override
    void begin() {
        throttleSet = .7f;
        boostLatch = orderTap = false;
        latch = 0;
    }

    // ---- Once a frame ----

    /** Turns touches and tilt into the controls of the player's ship. */
    void readControls(float dt) {
        int buttons = gauge() | buttons();
        Input in = me.in;
        if (tilting()) {
            stick.release();
            float[] tilt = plat.tilt();
            in.pitch = shapeTilt(tilt[0]) * (prefs.tiltInvY ? -1 : 1);
            in.roll = shapeTilt(tilt[1]) * (prefs.tiltInvX ? -1 : 1);
            // Shaking the phone breaks missile locks.
            if (plat.consumeShake() && prefs.shakeRoll) {
                buttons |= app.coach.has(Tool.ROLL) ? Input.ROLL : 0;
            }
        } else {
            stick.update();
            in.pitch = stick.pitch * (prefs.stickInvY ? -1 : 1);
            in.roll = stick.roll * (prefs.stickInvX ? -1 : 1);
        }
        in.throttle = throttleSet;
        // The first lessons are about an interceptor.
        boolean fighter = prefs.fighter && !(app.coach.on() && world.school.basics());
        in.flight = fighter ? Input.FIGHTER : Input.INTERCEPTOR;
        buttons = boost(buttons, dt);
        if (app.debug.throttle >= 0) {
            in.pitch = 0;
            in.roll = 0;
            in.throttle = Math.min(1, app.debug.throttle);
            buttons = app.debug.throttle > 1 ? Input.BOOST : 0;
        }
        if (orderTap) {
            orderTap = false;
            buttons |= Input.ORDER;
        }
        in.buttons = hold(gunReset(buttons), dt);
    }

    /** Small dead zone and a gentle curve: fine aim near center, full stick at about 18 degrees. */
    private float shapeTilt(float rad) {
        // Players in StarPagga footage steer with 10 to 15 degrees.
        float full = .31f / prefs.sensitivity, dead = .02f;
        float a = Math.abs(rad);
        if (a < dead) {
            return 0;
        }
        float v = Math.min(1, (a - dead) / (full - dead));
        v = v * (.45f + .55f * v);
        return rad < 0 ? -v : v;
    }

    /** Changes between interceptor and fighter. The next flight starts that way too. */
    void changeFlight() {
        prefs.fighter = !prefs.fighter;
        save();
        synth.play(Sound.FLIGHT, .55f, 0, prefs.fighter ? 1 : .8f);
        app.hud.status(prefs.fighter ? "FIGHTER: ROLL AND PULL" : "INTERCEPTOR: BANK TO TURN", 1.6f);
    }

    // ---- Buttons ----

    /**
     * The flight buttons. A finger belongs to the button it pressed until it is well clear of it, so a drifting thumb
     * doesn't stop firing, and a finger on the stick or the gauge never sets one off. A tap that starts and ends between
     * two frames still counts.
     */
    private int buttons() {
        int buttons = 0;
        for (Touch t : touches) {
            if (!t.down && !t.fresh || t.job != Touch.Job.NONE) {
                continue;
            }
            if (t.button < 0 || distance(t, t.button) > 1.7f) {
                t.button = buttonAt(t, t.fresh ? 8 : 0);
            }
            if (t.button >= 0) {
                buttons |= BUTTON_BIT[t.button];
            }
        }
        return buttons;
    }

    /** The button under a finger, or slack units away from it, or -1. */
    private int buttonAt(Touch t, float slack) {
        int best = -1;
        for (int b = 0; b < B_COUNT; b++) {
            float[] p = place(b);
            if (p != null && distance(t, b) < 1 + slack / p[2] && (best < 0 || distance(t, b) < distance(t, best))) {
                best = b;
            }
        }
        return best;
    }

    /** How far a finger is from the middle of a button, where 1 is its edge. */
    private float distance(Touch t, int button) {
        float[] p = place(button);
        return p == null ? 9 : (float) Math.hypot(t.x - p[0], t.y - p[1]) / p[2];
    }

    /** Where a button is, as {x, y, radius}, or null if this ship doesn't have it or a tutorial hasn't come to it. */
    float[] place(int button) {
        if (app.coach.on() && !taught(button)) {
            return null;
        }
        float w = ui.w, h = ui.h;
        // With tilt, the left thumb is free: missiles go bottom left, as in the original, with boost above, so both
        // work while the right thumb fires. The stick needs the left thumb, so there they sit on the right.
        boolean tilt = tilting();
        return switch (button) {
            case B_GUN -> new float[] {w - 74, h - 70, 50};
            case B_MSL -> tilt ? new float[] {62, h - 62, 46} : new float[] {w - 170, h - 48, 35};
            case B_BOOST -> tilt ? new float[] {54, h - 146, 30} : new float[] {w - 98, h - 150, 28};
            case B_ROLL -> new float[] {w - 158, h - 134, 30};
            case B_CLOAK -> me.st.cloak ? new float[] {w - 228, h - 104, 25} : null;
            default -> me.st.batteries > 0 ? new float[] {w - 228, h - 158, 25} : null;
        };
    }

    private boolean taught(int button) {
        return switch (button) {
            case B_GUN -> app.coach.has(Tool.GUN);
            case B_MSL -> app.coach.has(Tool.MISSILE);
            case B_ROLL -> app.coach.has(Tool.ROLL);
            case B_BOOST -> app.coach.has(Tool.BOOST);
            default -> false;
        };
    }

    // ---- What they do ----

    /** The speed gauge. A finger that lands on it stays with it. Pulling it well past full boosts. */
    private int gauge() {
        int buttons = 0;
        if (!app.coach.has(Tool.THROTTLE)) {
            return 0;
        }
        for (Touch t : touches) {
            if (t.fresh && t.x > ui.w - 58 && t.y > GAUGE_Y - 12 && t.y < GAUGE_Y + GAUGE_H + 6) {
                t.job = Touch.Job.GAUGE;
            }
            if (t.job == Touch.Job.GAUGE && t.down) {
                throttleSet = V3.clamp(1 - (t.y - GAUGE_Y - GAUGE_H * .14f) / (GAUGE_H * .86f), 0, 1);
                if (t.y < GAUGE_Y + GAUGE_H * .05f && app.coach.has(Tool.BOOST)) {
                    buttons = Input.BOOST;
                }
            }
        }
        return buttons;
    }

    /** Hold boost, or tap it once and it runs until the tank is empty or you tap again. */
    private int boost(int buttons, float dt) {
        boolean down = (buttons & Input.BOOST) != 0;
        if (down && !boostDown) {
            boostT = 0;
            boostIgnore = boostLatch;
            boostLatch = false;
        }
        if (down) {
            boostT += dt;
        }
        if (!down && boostDown && boostT < .25f && !boostIgnore) {
            boostLatch = true;
        }
        boostDown = down;
        if (!me.alive || me.fuel < .02f) {
            boostLatch = false;
        }
        if (boostIgnore && down) {
            return buttons & ~Input.BOOST;
        }
        return boostLatch ? buttons | Input.BOOST : buttons;
    }

    /**
     * Cooked off guns: the first fresh tap is the one try at the reset. A tap straight after they quit, thumb still
     * hammering the button, doesn't count. This phone judges it, against the needle it shows.
     */
    private int gunReset(int buttons) {
        boolean fire = (buttons & Input.FIRE) != 0, tap = fire && !fireDown;
        fireDown = fire;
        if (me.ventT <= 0 || !me.alive) {
            resetTry = 0;
        } else if (tap && resetTry == 0 && Weapons.ventAge(me) > .3f) {
            resetTry = Weapons.canReset(me) ? 1 : 2;
            if (resetTry == 2) {
                synth.play(Sound.DENY, .6f);
                return buttons;
            }
            resetFlash = .5f;
            synth.play(Sound.RESET, .9f);
            buzz(35);
            if (prefs.resets < 3) {
                prefs.resets++;
                save();
            }
            return buttons | Input.RESET;
        }
        return buttons;
    }

    /** Brief taps must survive until the next network send, even if a packet is lost. */
    private int hold(int buttons, float dt) {
        int taps = buttons & ONCE;
        // The railgun fires when the thumb lifts, to the frame.
        if (me.loadout.secondary == Secondary.RAIL) {
            taps &= ~Input.MISSILE;
        }
        if (taps != 0) {
            latch |= taps;
            latchT = app.net.client != null ? .12f : .05f;
        } else if (latchT > 0) {
            latchT -= dt;
            if (latchT <= 0) {
                latch = 0;
            }
        }
        return buttons | latch;
    }
}
