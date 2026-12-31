package io.github.lionblaze55.cobaltwing.content;

/** The guns a ship can carry. */
public final class Gun {
    public static final int PULSE = 0, BEAM = 1, SCATTER = 2, LANCE = 3;

    public static final Gun[] ALL = {
        new Gun("PULSE CANNON", "Fast all-rounder. Slow to overheat.")
                .shots(9, 8, 460, 1.68f)
                .heat(3.4f, 2.6f, 3)
                .reset(1.2f, .4f)
                .assist(.5f),
        // Nearly instant, so it needs less help with the aim.
        new Gun("BEAM LASER", "Heavy, near-instant bolts. Runs hot, tight reset.")
                .shots(26, 3, 950, 1)
                .heat(3, 3.2f, 3.8f)
                .reset(1.6f, .3f)
                .assist(.2f),
        new Gun("SCATTER GUN", "Three bolts per shot. Overheats and cools fast.")
                .shots(6, 5, 400, 1.1f)
                .bolts(3)
                .heat(2.4f, 1.7f, 2.4f)
                .reset(.9f, .4f)
                .assist(.5f),
        // For one good shot at a time, from far away. The aim is up to the pilot.
        new Gun(
                        "LANCE LASER",
                        "One heavy shot at a time, from far away. Almost no aim assist. Four shots, then it must cool.")
                .shots(85, .5f, 2000, .8f)
                .heat(6.4f, 3.5f, 3.6f)
                .reset(1.4f, .3f)
                .assist(.12f)
                .margin(2),
    };

    /** Seconds after the last shot before a gun starts to cool. */
    public static final float COOL_WAIT = .4f;

    /** A touch screen reports a tap a little late. */
    public static final float RESET_LATE = .06f;

    /** Gun assist is at its full strength within this many degrees of a perfect shot, and gone at ASSIST_FAR. */
    public static final float ASSIST_NEAR = 3, ASSIST_FAR = 6;

    public final String name, info;

    /** Damage per bolt, shots a second, meters a second, and the seconds a bolt lasts. */
    public float damage, rate, speed, life;

    /** How many bolts leave with each shot. */
    public int bolts = 1;

    /** Seconds of steady fire until it cooks off, seconds to cool from full, and seconds it is out for afterwards. */
    public float heat, cool, vent;

    /**
     * A tap on the trigger this many seconds after cooking off clears it at once, and for how long that window is open.
     */
    public float resetAt, resetFor;

    /**
     * Gun assist for people. A shot fired close to where it would have to go to meet an enemy bends this much of the
     * way there. It moves the shot, never the ship.
     */
    public float assist;

    /** How far past a ship's edge a person's shot still counts, in meters. */
    public float margin = 5;

    private Gun(String name, String info) {
        this.name = name;
        this.info = info;
    }

    private Gun shots(float damage, float rate, float speed, float life) {
        this.damage = damage;
        this.rate = rate;
        this.speed = speed;
        this.life = life;
        return this;
    }

    private Gun bolts(int n) {
        bolts = n;
        return this;
    }

    private Gun heat(float heat, float cool, float vent) {
        this.heat = heat;
        this.cool = cool;
        this.vent = vent;
        return this;
    }

    private Gun reset(float at, float window) {
        resetAt = at;
        resetFor = window;
        return this;
    }

    private Gun margin(float meters) {
        margin = meters;
        return this;
    }

    private Gun assist(float assist) {
        this.assist = assist;
        return this;
    }
}
