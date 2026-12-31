package io.github.lionblaze55.cobaltwing.core;

/** What a pilot is doing with the controls, whether that is a thumb, a tilted phone, another phone or a Bot. */
public final class Input {
    /** Buttons. Several can be down at once, so each is a bit of its own. */
    public static final int FIRE = 1,
            MISSILE = 2,
            ROLL = 4,
            BOOST = 8,
            CLOAK = 16,
            BATTERY = 32,
            ORDER = 64,
            RESET = 128;
    /** The stick, from -1 to 1, and the throttle, from 0 to 1. */
    public float pitch, roll, throttle = 0.7f;
    /** The buttons that are down now, and that were a step ago. */
    public int buttons, prev;

    /** Whether to fly as an interceptor or a fighter. A pilot can change it in flight. */
    public static final int AS_SET_UP = 0, INTERCEPTOR = 1, FIGHTER = 2;

    public int flight = AS_SET_UP;

    /** The survival upgrade picked (1 to 3), and the wave it was offered after. */
    public int pick, pickWave;

    /** How long ago the missile and roll buttons were pressed. A press just too early still counts. */
    float missileAsk = 9, evadeAsk = 9;

    /**
     * From another phone: how long its railgun had charged when the thumb came up, or 0 if it gave up. Its own phone
     * times that, so that a slow connection can't spoil a perfect shot.
     */
    public float released;

    boolean wantsFighter(Loadout l) {
        return flight == AS_SET_UP ? l.fighter : flight == FIGHTER;
    }

    /** Whether it went down in this step. */
    public boolean pressed(int b) {
        return (buttons & b) != 0 && (prev & b) == 0;
    }

    public boolean held(int b) {
        return (buttons & b) != 0;
    }
}
