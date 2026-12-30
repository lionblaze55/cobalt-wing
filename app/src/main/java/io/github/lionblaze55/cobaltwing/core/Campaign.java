package io.github.lionblaze55.cobaltwing.core;

/** Missions: their waves, their goals and what is said over the radio. */
final class Campaign {
    private final World world;
    private int tipIdx;

    Campaign(World world) {
        this.world = world;
    }

    void rules() {
        Mission m = world.mission;
        boolean humanAlive = false, humanLeft = false;
        for (Ship s : world.ships) {
            if (s.human) {
                if (s.alive) {
                    humanAlive = true;
                }
                if (s.lives != 0) {
                    humanLeft = true;
                }
            }
        }
        if (!humanAlive && !humanLeft) {
            world.state = World.TEAM1_WON;
            return;
        }
        if (m.tips != null && tipIdx < m.tips.length && world.time > 6 + tipIdx * 9) {
            world.comm("VARGA: " + m.tips[tipIdx++]);
        }
        if (m.objective == Mission.FREE) {
            return;
        }
        boolean wavesDone = world.wave >= m.waves.length && world.enemiesAlive() == 0;
        if (world.enemiesAlive() == 0 && world.wave < m.waves.length) {
            world.waveDelay -= World.DT;
            if (world.waveDelay <= 0) {
                int[] w = m.waves[world.wave];
                world.wave++;
                world.waveDelay = 5;
                Ship best = null;
                // To teach what a lock on you sounds like
                for (int i = 0; i < w[0]; i++) {
                    best = world.spawner.spawnEnemy(ShipClass.DRONE);
                    if (world.cfg.mission == Mission.DOGFIGHTING && world.wave > 1 && best != null) {
                        best.ammo = 3;
                    }
                }
                for (int i = 0; i < w[1]; i++) {
                    best = world.spawner.spawnEnemy(ShipClass.RAIDER);
                }
                for (int i = 0; i < w[2]; i++) {
                    best = world.spawner.spawnEnemy(ShipClass.HUNTER);
                }
                // From the fifth mission on, the last wave is led by an ace.
                if (world.cfg.twist == Daily.ACES) {
                    world.spawner.makeAce(best);
                } else if (world.wave == m.waves.length
                        && (world.cfg.custom != null || world.cfg.mission >= Mission.FIRST + 4)) {
                    world.spawner.makeAce(best);
                }
                if (world.wave > 1) {
                    world.comm("VARGA: More contacts inbound.");
                }
            }
        }
        if (m.objective == Mission.TRAINING) {
            for (int i = world.spawner.firstEnemyPool;
                    i < world.spawner.firstEnemyPool + world.spawner.enemyPool;
                    i++) {
                Ship s = world.ships.get(i);
                if (s.alive) {
                    s.in.buttons = 0;
                    s.aim = 0;
                }
            }
        }
        switch (m.objective) {
            case Mission.DEFEND -> {
                int left = 0;
                for (Body b : world.bodies) {
                    if (b.kind == Body.TRANSPORT && b.alive) {
                        left++;
                        if (b.pos.x > world.env.arena * .9f) {
                            b.vel.set(0, 0, 0);
                        }
                    }
                }
                if (left == 0) {
                    world.state = World.TEAM1_WON;
                } else if (wavesDone) {
                    world.state = World.TEAM0_WON;
                }
            }
            case Mission.DESTROY -> {
                boolean any = false;
                for (Body b : world.bodies) {
                    if (b.alive && (b.kind == Body.GENERATOR || b.kind == Body.FRIGATE)) {
                        any = true;
                    }
                }
                if (!any) {
                    world.state = World.TEAM0_WON;
                }
            }
            case Mission.CAPITAL -> {
                if (!world.dreadnought.alive()) {
                    world.state = World.TEAM0_WON;
                }
            }
            case Mission.CORE_RUN -> {
                if (world.escapeT >= 0) {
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
            default -> {
                if (wavesDone) {
                    world.state = World.TEAM0_WON;
                }
            }
        }
    }
}
