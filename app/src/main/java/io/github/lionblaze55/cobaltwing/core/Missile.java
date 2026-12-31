package io.github.lionblaze55.cobaltwing.core;

/** A missile or torpedo in flight. */
public final class Missile {
    /** target is a ship, a body from World.BODY_ID up, or -1 for nothing. kind is the Secondary it is. */
    public int id, target, owner, team, kind;

    public final V3 pos = new V3(), vel = new V3();
    /** In multiplayer, where the host last said it is. */
    public final V3 netPos = new V3();
    /** Seconds until it burns out, what it does if it hits, and how far that reaches. */
    public float life, dmg, blast;
    /** The ship it hit, or -1. Its blast then only hurts the others. */
    int struck = -1;
}
