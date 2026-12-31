package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Perk;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import java.util.Random;

/** Co-op survival: waves without end, and an upgrade after each. */
public final class Survival {
    public static final float PICK_TIME = 12;

    private final World world;
    private boolean cleared;

    Survival(World world) {
        this.world = world;
    }

    void rules() {
        // The crew shares its spare ships. The run ends when the last one is lost.
        world.score[0] = 0;
        for (Ship s : world.ships) {
            if (s.team == 0) {
                world.score[0] += s.kills;
            }
        }
        world.score[1] = world.wave;
        if (world.shipsLeft() == 0) {
            world.state = World.TEAM1_WON;
            return;
        }
        if (waveClear()) {
            if (!cleared) { // The wave just ended: patch everyone up and offer the upgrades.
                cleared = true;
                world.waveDelay = world.wave == 0 ? 2 : PICK_TIME;
                if (world.wave > 0) {
                    for (Ship s : world.ships) {
                        if (s.team == 0 && s.alive) {
                            s.hull = Math.min(s.st.hull, s.hull + s.st.hull * .25f);
                        }
                    }
                }
            }
            world.waveDelay -= World.DT;
            boolean waiting = false;
            if (world.wave > 0) {
                for (Ship s : world.ships) {
                    if (s.team == 0 && s.active && s.perkWave < world.wave) {
                        int[] o = offers(s);
                        // Bots, and anyone who didn't choose, get the first.
                        if (!s.human || world.waveDelay <= 0) {
                            takePerk(s, o[0]);
                        } else if (s.in.pick >= 1 && s.in.pick <= 3 && s.in.pickWave == world.wave) {
                            takePerk(s, o[s.in.pick - 1]);
                        } else {
                            waiting = true;
                        }
                    }
                }
            }
            if (!waiting) {
                world.waveDelay = Math.min(world.waveDelay, 2);
            }
            if (world.waveDelay <= 0) {
                world.wave++;
                cleared = false;
                boolean big = world.wave % 5 == 0;
                int n = Math.min(world.spawner.enemyPool, big ? 1 + world.wave / 3 : 2 + world.wave);
                if (big) {
                    world.dreadnought.wake();
                }
                Ship last = null;
                for (int i = 0; i < n; i++) {
                    last = world.spawner.spawnEnemy(
                            world.wave > 6 && i % 2 == 0
                                    ? ShipClass.HUNTER
                                    : world.wave > 2 && i % 2 == 0 ? ShipClass.RAIDER : ShipClass.DRONE);
                }
                if (world.wave >= 3 && world.wave % 3 == 0) {
                    world.spawner.makeAce(last);
                }
            }
        }
    }

    public boolean waveClear() {
        return world.enemiesAlive() == 0 && !world.dreadnought.alive();
    }

    /** True while a pilot has a survival upgrade waiting to be picked. */
    public boolean perkOpen(Ship s) {
        return world.cfg.mode == World.MODE_SURVIVAL
                && world.state == World.RUNNING
                && world.wave > 0
                && s.perkWave < world.wave
                && s.team == 0
                && waveClear();
    }

    /**
     * The three upgrades offered to a pilot after this wave. Worked out from the match seed, so a client shows the
     * same three as the host without being told.
     */
    public int[] offers(Ship s) {
        Random r = new Random(world.cfg.seed * 31 + s.id * 977 + world.wave * 7177L);
        r.nextInt();
        int[] out = new int[3];
        boolean[] used = new boolean[Perk.ALL.length];
        for (int i = 0; i < 3; i++) {
            int k = r.nextInt(Perk.ALL.length);
            for (int t = 0; t < Perk.ALL.length && (used[k] || s.perks[k] >= Perk.ALL[k].max()); t++) {
                k = (k + 1) % Perk.ALL.length;
            }
            used[k] = true;
            out[i] = k;
        }
        return out;
    }

    /** Gives a ship one upgrade, and at once what it adds. */
    private void takePerk(Ship s, int k) {
        s.perkWave = world.wave;
        float hull = s.st.hull, shield = s.st.shield;
        int ammo = s.st.ammo;
        if (s.perks[k] < Perk.ALL[k].max()) {
            s.perks[k]++;
        }
        s.refit();
        s.hull += s.st.hull - hull;
        s.shield += s.st.shield - shield;
        s.ammo += s.st.ammo - ammo;
        if (k == Perk.PLATING) {
            s.hull = s.st.hull;
        }
        if (k == Perk.MAGAZINE) {
            s.ammo = s.st.ammo;
        }
    }
}
