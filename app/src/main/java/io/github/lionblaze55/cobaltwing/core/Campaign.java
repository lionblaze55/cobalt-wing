package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.content.ShipClass;

/** Missions: their waves, their goals and what is said over the radio. */
final class Campaign {
    private final World world;
    private int tipIdx;

    Campaign(World world) {
        this.world = world;
    }

    /** Whether the mission is won or lost, and what comes next in it. */
    void rules() {
        Mission m = world.mission;
        if (squadronLost()) {
            world.state = World.TEAM1_WON;
            return;
        }
        if (m.tips != null && tipIdx < m.tips.length && world.time > 6 + tipIdx * 9) {
            world.comm("VARGA: " + m.tips[tipIdx++]);
        }
        if (m.objective == Mission.FREE) {
            return;
        }
        // Looked at first: the wave that starts now is not over yet.
        boolean clear = world.enemiesAlive() == 0, wavesDone = clear && world.wave >= m.waves.length;
        if (clear && !wavesDone) {
            world.waveDelay -= World.DT;
            if (world.waveDelay <= 0) {
                nextWave(m);
            }
        }
        switch (m.objective) {
            case Mission.TRAINING -> {
                holdFire();
                end(wavesDone, false);
            }
            case Mission.DEFEND -> {
                int left = transportsLeft();
                end(left > 0 && wavesDone, left == 0);
            }
            case Mission.DESTROY -> end(!targetsLeft(), false);
            case Mission.CAPITAL -> end(!world.dreadnought.alive(), false);
            case Mission.CORE_RUN -> escape();
            default -> end(wavesDone, false);
        }
    }

    private void end(boolean won, boolean lost) {
        if (won) {
            world.state = World.TEAM0_WON;
        } else if (lost) {
            world.state = World.TEAM1_WON;
        }
    }

    /** Whether every person is down with no ships left. */
    private boolean squadronLost() {
        for (Ship s : world.ships) {
            if (s.human && (s.alive || s.lives != 0)) {
                return false;
            }
        }
        return true;
    }

    /** Brings in the next wave, if there is one left. */
    private void nextWave(Mission m) {
        int[] w = m.waves[world.wave];
        world.wave++;
        world.waveDelay = 5;
        Ship last = null;
        for (int i = 0; i < w[0]; i++) {
            last = world.spawner.spawnEnemy(ShipClass.DRONE);
            // To teach what a lock on you sounds like
            if (world.cfg.mission == Mission.DOGFIGHTING && world.wave > 1 && last != null) {
                last.ammo = 3;
            }
        }
        for (int i = 0; i < w[1]; i++) {
            last = world.spawner.spawnEnemy(ShipClass.RAIDER);
        }
        for (int i = 0; i < w[2]; i++) {
            last = world.spawner.spawnEnemy(ShipClass.HUNTER);
        }
        // From the fifth mission on, the last wave is led by an ace.
        boolean finale =
                world.wave == m.waves.length && (world.cfg.custom != null || world.cfg.mission >= Mission.FIRST + 4);
        if (finale || world.cfg.twist == Daily.ACES) {
            world.spawner.makeAce(last);
        }
        if (world.wave > 1) {
            world.comm("VARGA: More contacts inbound.");
        }
    }

    /** Practice drones never shoot. */
    private void holdFire() {
        int first = world.spawner.firstEnemyPool;
        for (int i = first; i < first + world.spawner.enemyPool; i++) {
            Ship s = world.ships.get(i);
            if (s.alive) {
                s.in.buttons = 0;
                s.aim = 0;
            }
        }
    }

    /** Counts them, and stops the ones that have arrived. */
    private int transportsLeft() {
        int left = 0;
        for (Body b : world.bodies) {
            if (b.kind == Body.TRANSPORT && b.alive) {
                left++;
                if (b.pos.x > world.env.arena * .9f) {
                    b.vel.set(0, 0, 0);
                }
            }
        }
        return left;
    }

    private boolean targetsLeft() {
        for (Body b : world.bodies) {
            if (b.alive && (b.kind == Body.GENERATOR || b.kind == Body.FRIGATE)) {
                return true;
            }
        }
        return false;
    }

    /** Once the core is hit: get away from the citadel before it blows up. */
    private void escape() {
        if (world.escapeT < 0) {
            return;
        }
        world.escapeT -= World.DT;
        Ship h = world.human();
        if (h != null && h.alive && h.pos.len() > 1000) {
            world.state = World.TEAM0_WON;
        } else if (world.escapeT <= 0) {
            world.emit(Event.BOOM, -1, 255, 0, 200, 0, 0, 0, 0);
            for (Ship s : world.ships) {
                if (s.alive && s.pos.len() < 1000) {
                    s.lives = 0;
                    world.damage.hurt(s, 10000, -1, false);
                }
            }
            world.state = World.TEAM1_WON;
        }
    }
}
