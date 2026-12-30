package io.github.lionblaze55.cobaltwing.core;

/** What hangs under the wings: missiles and torpedoes. */
public final class Secondary {
    public static final int MISSILE = 0, ANTIMATTER = 1, TORPEDO = 2;

    public static final Secondary[] ALL = {
        new Secondary("HOMING MISSILE", "Locks in under a second inside the ring. 4 per pylon, 10 s to reload.")
                .rack(4, 10)
                .warhead(32, 0)
                .lock(.8f),
        new Secondary("ANTI-MATTER MISSILE", "Huge hit, slower lock. 2 per pylon, 20 s to reload.")
                .rack(2, 20)
                .warhead(110, 26)
                .lock(1.6f),
        new Secondary("FUSION TORPEDO", "Unguided blast for big targets. 2 per pylon, 15 s to reload.")
                .rack(2, 15)
                .warhead(240, 60),
    };

    public final String name, info;
    /** How many hang on each pylon. */
    public int perPylon;
    /** Seconds until a used one is back on its rack. They come back one at a time. */
    public float reload;
    /** Damage, and how far the blast reaches. */
    public float damage, blast;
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

    private Secondary lock(float seconds) {
        lock = seconds;
        return this;
    }
}
