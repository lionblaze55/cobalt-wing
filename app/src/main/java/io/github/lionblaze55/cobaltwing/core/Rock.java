package io.github.lionblaze55.cobaltwing.core;

/** An asteroid, or a piece of the shipyard. Neither can be destroyed. */
public final class Rock {
    public final V3 pos = new V3();
    public final Quat rot = new Quat();
    public float radius;
    /** kind: 0 an asteroid, 1 a piece of the shipyard. shape: which of the models it is. */
    public int kind, shape;
}
