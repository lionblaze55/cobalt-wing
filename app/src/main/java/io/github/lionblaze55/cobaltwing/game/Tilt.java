package io.github.lionblaze55.cobaltwing.game;

/**
 * Turns motion sensor readings into steering. Fed by the Android layer; kept apart from it so it can be tested on
 * any computer. Times are in nanoseconds.
 */
public final class Tilt {
    /** How the phone is held now, smoothed, and how it was held when level flight was set. In radians. */
    private volatile float rawPitch, rawRoll, neutralPitch, neutralRoll;
    /** Whether the next reading becomes level flight, and whether there has been one at all. */
    private volatile boolean needCenter = true, have;

    private long last;
    private final float[] out = new float[2];

    /** Keeps an angle between minus and plus half a turn. Without this, playing on your back flips the controls. */
    private static float wrap(float a) {
        while (a > Math.PI) {
            a -= 2 * (float) Math.PI;
        }
        while (a < -Math.PI) {
            a += 2 * (float) Math.PI;
        }
        return a;
    }

    /**
     * ux, uy, uz: which way is up, seen from the phone. turns: how many quarter turns the picture is away from how the
     * phone counts its sides, which are the numbers of Surface.ROTATION. Phones say 1 or 3 in landscape, and tablets that
     * are wider than tall say 0 or 2.
     */
    public void feed(float ux, float uy, float uz, int turns, long time) {
        float sx, sy; // The same, seen from the screen: to the right, and up.
        switch (turns) {
            case 0 -> {
                sx = ux;
                sy = uy;
            }
            case 1 -> {
                sx = -uy;
                sy = ux;
            }
            case 2 -> {
                sx = -ux;
                sy = -uy;
            }
            default -> {
                sx = uy;
                sy = -ux;
            }
        }
        // Turn the phone like a wheel. Right edge down is positive.
        float roll = (float) Math.atan2(-sx, Math.sqrt(sy * sy + uz * uz));
        // 0 is upright facing you. Larger is lying flatter.
        float pitch = (float) Math.atan2(uz, sy);
        // Light smoothing removes hand tremor. It works by time, so it feels the same whatever rate the sensor runs at.
        // A clock that jumps back, which some sensors do, must not freeze the steering.
        float gap = time > last ? Math.min(.2f, (time - last) / 1e9f) : .01f;
        float k = have ? 1 - (float) Math.exp(-gap / .022f) : 1;
        last = time;
        rawRoll += (roll - rawRoll) * k;
        rawPitch = wrap(rawPitch + wrap(pitch - rawPitch) * k);
        have = true;
        if (needCenter) {
            // However the phone is held now is level flight. A roll beyond 23 degrees is more likely a turn.
            neutralPitch = pitch;
            neutralRoll = Math.abs(roll) < .4f ? roll : 0;
            rawPitch = pitch;
            rawRoll = roll;
            needCenter = false;
        }
    }

    /** The readings stop here. Until there are new ones it steers straight, not the way the phone was held before. */
    public void rest() {
        have = false;
    }

    public void center() {
        needCenter = true;
    }

    /** {pitch, roll} away from neutral, in radians. The top edge toward you climbs. */
    public float[] read() {
        out[0] = have ? wrap(neutralPitch - rawPitch) : 0;
        out[1] = have ? rawRoll - neutralRoll : 0;
        return out;
    }

    // ---- Shaking ----

    /** The last jolt, when it was, and when the last shake was. Times are in nanoseconds. */
    private float jx, jy, jz;

    private long joltAt = Long.MIN_VALUE / 2, shakenAt = Long.MIN_VALUE / 2;
    private volatile boolean shaken;
    /** Jolts before this moment don't count. */
    private volatile long quietUntil = Long.MIN_VALUE / 2;

    /** The game is about to vibrate the phone until then. What the sensor feels meanwhile is not a shake. */
    public void deafUntil(long time) {
        quietUntil = Math.max(quietUntil, time);
        joltAt = Long.MIN_VALUE / 2;
    }

    /**
     * Acceleration without gravity. A shake is two sharp jolts in opposite directions within a third of a second:
     * one jolt alone is just someone steering hard. The phone's own vibration also swings back and forth, but far
     * faster than a hand can, so a reversal within 45 ms means the motor is running and nothing counts for a while.
     */
    public void jolt(float x, float y, float z, long time) {
        if (x * x + y * y + z * z < 15f * 15f || time < quietUntil) {
            return;
        }
        boolean turned = x * jx + y * jy + z * jz < 0;
        if (turned && time - joltAt < 45000000L) {
            quietUntil = time + 200000000L;
            joltAt = Long.MIN_VALUE / 2;
            return;
        }
        boolean back = turned && time - joltAt < 330000000L;
        jx = x;
        jy = y;
        jz = z;
        joltAt = time;
        if (back && time - shakenAt > 900000000L) {
            shakenAt = time;
            shaken = true;
        }
    }

    /** True once after a shake. An old one, from a menu, doesn't count. */
    public boolean takeShake(long now) {
        if (!shaken) {
            return false;
        }
        shaken = false;
        return now - shakenAt < 400000000L;
    }
}
