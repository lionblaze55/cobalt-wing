package io.github.lionblaze55.cobaltwing.core;

/**
 * Something that happened in a match, for the picture, the sound and the other phones. x, y, z is where, and a and b say
 * more, depending on the type.
 */
public final class Event {
    /** a: who fired. b: the Gun, and the team above that (see World.applyRemoteEvent). v: the shot's speed. */
    public static final int SHOT = 0;
    /** An explosion. a: the ship it was, or -1. b: how big, up to 255. v: its speed. */
    public static final int BOOM = 1;
    /** a: one of the HIT_ kinds below. b: the ship that was hit, if any. vx: who did it. For a crash, v is its speed. */
    public static final int HIT = 2;
    /** a: who fired. b: the Secondary. */
    public static final int LAUNCH = 3;
    /** A barrel roll. a: who. b: 1 to the right, 0 to the left. */
    public static final int FLARE = 4;
    /** a: who did it, or -1. b: the ship that was lost, or a body from World.BODY_ID up. vx: 1 if it was rammed. */
    public static final int KILL = 5;

    public static final int LIGHTNING = 7;
    /** a: who. b: 0 took the enemy's flag, 1 returned their own, 2 scored. */
    public static final int FLAG = 8;
    /** a: who gave it. b: one of Orders. */
    public static final int ORDER = 9;
    /** The hill has moved. */
    public static final int HILL = 10;
    /** a: the team that won the round, ROUND_START or ROUND_DRAWN. */
    public static final int ROUND = 11;

    /** The railgun. a: who. b: 1 for a perfect shot. x, y, z is the muzzle, and v the way from there to where it stopped. */
    public static final int RAIL = 12;

    /** What was hit, and by what: a shot on something solid, a body or a ship, a missile on a ship, a crash, a ramming. */
    public static final int HIT_SOLID = 0, HIT_BODY = 1, HIT_SHIP = 2, HIT_MISSILE = 3, HIT_CRASH = 4, HIT_RAM = 5;

    public static final int ROUND_START = 2, ROUND_DRAWN = 3;

    /** Counts up from 1, so everyone can tell which events they have seen. */
    public int seq;

    public int type, a, b;
    public float x, y, z, vx, vy, vz;
}
