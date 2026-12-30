package io.github.lionblaze55.cobaltwing.core;

// ---- Entities -------------------------------------------------------------------------
/** What a pilot is doing with the controls, whether that is a thumb, a tilted phone, another phone or a Bot. */
public final class Input {
    public static final int FIRE = 1,
            MISSILE = 2,
            ROLL = 4,
            BOOST = 8,
            CLOAK = 16,
            BATTERY = 32,
            ORDER = 64,
            RESET = 128;
    public float pitch, roll, throttle = 0.7f;
    public int buttons, prev;

    /** The survival upgrade picked (1 to 3), and the wave it was offered after. */
    public int pick, pickWave;

    /** How long ago the missile and roll buttons were pressed. A press just too early still counts. */
    float missileAsk = 9, evadeAsk = 9;

    public boolean pressed(int b) {
        return (buttons & b) != 0 && (prev & b) == 0;
    }

    public boolean held(int b) {
        return (buttons & b) != 0;
    }
}
