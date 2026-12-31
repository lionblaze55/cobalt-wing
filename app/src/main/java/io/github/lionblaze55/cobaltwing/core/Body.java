package io.github.lionblaze55.cobaltwing.core;

/** Anything in the arena that isn't a ship, a rock or a shot: stations, generators, freighters and dreadnoughts. */
public final class Body {
    /** What it is. HULL is the citadel or a fort around it. CAPITAL is a dreadnought, ENGINE and REACTOR parts of one. */
    public static final int GENERATOR = 0,
            TURRET = 1,
            CORE = 2,
            TRANSPORT = 3,
            HULL = 4,
            FRIGATE = 5,
            CAPITAL = 6,
            ENGINE = 7,
            REACTOR = 8;

    public int id, kind, team;
    public String name;
    public final V3 pos = new V3(), vel = new V3();
    public final Quat rot = new Quat();
    public float radius, hp, maxHp;
    public boolean alive = true;
    /** Seconds until its gun fires again. */
    public float cd;
    /** A guarded reactor or core can't be hurt or locked. */
    public boolean guarded;

    /** What it is made of, for flying and shooting into it, or null if a ball of its radius will do. See Hulls. */
    float[][] solids;
    /** How far its solid parts reach from its middle. */
    float reach;

    /** Parts of a dreadnought hang off it: the id of the hull they belong to, and where on it they sit. */
    public int parent = -1;

    public final V3 local = new V3();
    /** Dreadnought hulls: heading, speed, time left once the reactor goes, and time since it broke up. */
    public float yaw, speed, dyingT = -1, deadT = 99;
    /** Who shot out the reactor. */
    int dyingBy = -1;
    /** Seconds left of its arrival, when it comes out of a jump. It only changes how it is drawn. */
    public float arriveT;

    public boolean destructible() {
        return kind != HULL && kind != CAPITAL;
    }

    public boolean targetable() {
        return alive && destructible() && !guarded;
    }
}
