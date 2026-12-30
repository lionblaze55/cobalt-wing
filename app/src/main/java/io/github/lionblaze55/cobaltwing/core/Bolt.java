package io.github.lionblaze55.cobaltwing.core;

/** A shot from a gun, on its way. */
public final class Bolt {
    public final V3 pos = new V3(), vel = new V3();
    /** Seconds until it fades, and what it does if it hits. */
    public float life, dmg;
    /** Who fired it, and with which Gun. */
    public int team, owner, kind;
}
