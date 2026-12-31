package io.github.lionblaze55.cobaltwing.content;

/** How good the computer pilots are, and how hard they press a person. */
public final class Difficulty {
    public static final int CADET = 0, PILOT = 1, ACE = 2;

    public static final Difficulty[] ALL = {
        new Difficulty("CADET").enemy(0.55f, 0.55f).press(25, 2.6f, .06f, 1),
        new Difficulty("PILOT").enemy(0.85f, 0.8f).press(16, 2, .1f, 2),
        new Difficulty("ACE").enemy(1.2f, 1f).press(9, 1.4f, .15f, 3),
    };

    /**
     * Computer pilots' missiles turn this fast from afar, in radians a second, and at chase within CHASE_CLOSE meters.
     */
    public static final float CHASE_FAR = .8f, CHASE_CLOSE = 200;

    public final String name;
    /** How much of its damage an enemy does, and how well it aims. */
    public float damage, aim;
    /**
     * Only one of them at a time may go for a missile lock on a person. After a missile, a roll or a broken lock nobody
     * tries again for this many seconds.
     */
    public float calm;
    /** Their locks take this many times as long as yours. */
    public float lock;
    /**
     * How fast their missiles turn once they are close. At .06 a hard turn often shakes them, at .15 it takes boost.
     */
    public float chase;
    /** How many of them may shoot at once. */
    public int guns;

    private Difficulty(String name) {
        this.name = name;
    }

    private Difficulty enemy(float damage, float aim) {
        this.damage = damage;
        this.aim = aim;
        return this;
    }

    private Difficulty press(float calm, float lock, float chase, int guns) {
        this.calm = calm;
        this.lock = lock;
        this.chase = chase;
        this.guns = guns;
        return this;
    }
}
