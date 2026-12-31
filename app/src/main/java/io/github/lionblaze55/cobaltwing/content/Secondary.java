package io.github.lionblaze55.cobaltwing.content;

/** What hangs under the wings: missiles, torpedoes and the railgun. */
public final class Secondary {
    public static final int MISSILE = 0, ANTIMATTER = 1, TORPEDO = 2, RAIL = 3;

    public static final Secondary[] ALL = {
        new Secondary("HOMING MISSILE", "Locks in under a second inside the ring. 4 per pylon, 10 s to reload.")
                .rack(4, 10)
                .warhead(32, 0)
                .lock(.8f),
        new Secondary("ANTI-MATTER MISSILE", "Huge hit, slower lock. 2 per pylon, 25 s to reload.")
                .rack(2, 25)
                .warhead(110, 26)
                .lock(1.6f),
        new Secondary(
                        "SIEGE TORPEDO",
                        "Slow and unguided. Double damage to stations, turrets and dreadnoughts. 2 per pylon.")
                .rack(2, 15)
                .warhead(240, 60)
                .siege(2),
        new Secondary(
                        "RAILGUN",
                        "Hold to charge, let go to fire. Hits at once and goes through ships. 2 per pylon, 12 s.")
                .rack(2, 12)
                .warhead(120, 0),
    };

    /**
     * The railgun: seconds to charge, how long the moment for a perfect shot lasts after that, and how much harder one
     * hits. It reaches this far, and has to pass this close to a ship.
     */
    public static final float CHARGE = 1, PERFECT_FOR = .5f, PERFECT = 1.5f, RAIL_RANGE = 1600, RAIL_WIDTH = 9;

    /** The aim help: a person's slug turns at most this many degrees, if that is enough to hit the marked enemy. */
    public static final float RAIL_PULL = .5f;

    public final String name, info;
    /** How many hang on each pylon. */
    public int perPylon;
    /** Seconds until a used one is back on its rack. They come back one at a time. */
    public float reload;
    /** Damage, and how far the blast reaches. */
    public float damage, blast;
    /** How much harder it hits things that aren't ships. */
    public float siege = 1;
    /** Seconds to lock on, or 0 if it flies unguided. */
    public float lock;

    private Secondary(String name, String info) {
        this.name = name;
        this.info = info;
    }

    private Secondary rack(int perPylon, float reload) {
        this.perPylon = perPylon;
        this.reload = reload;
        return this;
    }

    private Secondary warhead(float damage, float blast) {
        this.damage = damage;
        this.blast = blast;
        return this;
    }

    private Secondary siege(float times) {
        siege = times;
        return this;
    }

    private Secondary lock(float seconds) {
        lock = seconds;
        return this;
    }
}
