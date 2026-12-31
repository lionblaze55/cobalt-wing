package io.github.lionblaze55.cobaltwing.sound;

/**
 * The sound effects. How each one is made, and when it is meant to be heard, is in tools/sounds/SoundRecipes.java. The
 * build renders them all into one file, which the game loads when it starts.
 */
public enum Sound {
    PULSE,
    BEAM,
    SCATTER,
    BOOM(3, .34f, .05f, 1),
    BIG_BOOM(2, .34f, .05f, 1),
    HIT,
    LAUNCH(3, .26f, .05f, 1),
    ROLL(3, .26f, .05f, 1),
    LOCK(.7f),
    LOCKED(.7f),
    WARN(.7f),
    CLICK(1),
    THUNDER(1, .34f, .05f, 1),
    ENEMY,
    BOOST,
    TICK(1, .04f, .04f, 1),
    KILL(1, .2f, 0, .7f),
    SHIELD_HIT,
    TICK_HULL(1, .04f, .04f, 1),
    POP(3, .34f, .05f, 1),
    TORP(3, .26f, .05f, 1),
    BOOST_END,
    DENY(.7f),
    CONFIRM(1),
    RADIO(1),
    EDGE(.7f),
    AWARD(1, .25f, 0, .7f),
    SHIELD_DOWN,
    SHIELD_UP(3, .18f, .05f, .75f),
    CELL,
    CLOAK(1, .18f, .05f, 1),
    SPAWN(1, .18f, .05f, .75f),
    DEATH(1, .34f, .05f, 1),
    ALARM(.7f),
    BUMP,
    WHIZ,
    PAINT(.7f),
    PAINTED(.7f),
    COOKOFF,
    RESET,
    VENTED,
    FLIGHT(1, .1f, 0, .8f),
    COIL(1, .08f, 0, .6f),
    CHARGED(1, .15f, 0, .7f),
    RAIL(3, .34f, .03f, 1),
    LANCE(3, .26f, .03f, 1);

    /** How many takes there are to pick from, so that repeats don't sound like a machine. */
    public final int takes;
    /** How much goes to the reverb, how far the pitch wanders from one play to the next, and a trim to the level. */
    final float send, jitter, level;

    Sound(int takes, float send, float jitter, float level) {
        this.takes = takes;
        this.send = send;
        this.jitter = jitter;
        this.level = level;
    }

    /** The usual: three takes, a little reverb, and a pitch that moves around. */
    Sound() {
        this(3, .18f, .05f, 1);
    }

    /**
     * A signal: one take, dry, always the same pitch, so it reads the same every time. Steady tones sound louder than
     * bangs of the same height, so most are turned down.
     */
    Sound(float level) {
        this(1, .04f, 0, level);
    }
}
