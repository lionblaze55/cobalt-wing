package io.github.lionblaze55.cobaltwing.core;

/** Duels: one life a round. */
public final class Duel {
    public static final float ROUND_TIME = 90;
    public static final int ROUNDS_TO_WIN = 3;

    private final World world;
    private float roundBreak = -1;

    Duel(World world) {
        this.world = world;
    }

    /** One life each a round. The last side flying takes it; when time runs out, the healthier side does. */
    void rules() {
        if (roundBreak >= 0) {
            roundBreak -= World.DT;
            if (roundBreak >= 0) {
                return;
            }
            world.bolts.clear();
            world.missiles.clear();
            world.timeLeft = ROUND_TIME;
            for (Ship s : world.ships) {
                if (s.active) {
                    world.spawner.spawn(s, true);
                }
            }
            world.emit(Event.ROUND, Event.ROUND_START, 0, 0, 0, 0, 0, 0, 0);
            return;
        }
        world.timeLeft -= World.DT;
        float[] left = new float[2];
        int[] n = new int[2];
        for (Ship s : world.ships) {
            if (s.active) {
                n[s.team]++;
                if (s.alive) {
                    left[s.team] += (s.hull + s.shield) / (s.st.hull + s.st.shield);
                }
            }
        }
        if (n[0] == 0 || n[1] == 0) {
            return;
        }
        if (left[0] > 0 && left[1] > 0 && world.timeLeft > 0) {
            return;
        }
        int won = left[0] == left[1] ? -1 : left[0] / n[0] > left[1] / n[1] ? 0 : 1;
        if (won >= 0) {
            world.score[won]++;
        }
        world.emit(Event.ROUND, won < 0 ? Event.ROUND_DRAWN : won, 0, 0, 0, 0, 0, 0, 0);
        if (won >= 0 && world.score[won] >= ROUNDS_TO_WIN) {
            world.state = won == 0 ? World.TEAM0_WON : World.TEAM1_WON;
        } else {
            roundBreak = 3.5f;
        }
    }
}
