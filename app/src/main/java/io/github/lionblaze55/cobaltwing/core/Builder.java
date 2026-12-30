package io.github.lionblaze55.cobaltwing.core;

/** Fills the arena before a match: rocks, stations, and what the mode or the mission calls for. */
final class Builder {
    private final World world;

    Builder(World world) {
        this.world = world;
    }

    void environment() {
        float a = world.env.arena;
        // Bodies come first so rocks can keep clear of them.
        if (world.env.station) {
            world.addBody(Body.HULL, 1, 0, 0, 0, 170, 1, "CITADEL");
            for (int i = 0; i < 8; i++) {
                double t = i * Math.PI / 4;
                world.addBody(Body.HULL, 1, (float) Math.cos(t) * 260, 0, (float) Math.sin(t) * 260, 55, 1, "RING");
            }
        }
        for (int i = 0; i < world.env.rocks; i++) {
            Rock r = new Rock();
            r.kind = 0;
            r.shape = world.rng.nextInt(4);
            r.radius = 14 + world.rng.nextFloat() * world.rng.nextFloat() * 70;
            float ySpread = world.env.ring ? 0.1f : 0.8f;
            placeClear(r, a, ySpread);
            r.rot.set(Quat.axis(
                            world.rng.nextFloat() - .5f,
                            world.rng.nextFloat() - .5f,
                            world.rng.nextFloat() - .5f,
                            world.rng.nextFloat() * 6)
                    .normalize());
            world.rocks.add(r);
        }
        for (int i = 0; i < world.env.girders; i++) {
            Rock r = new Rock();
            r.kind = 1;
            r.shape = world.rng.nextInt(3);
            r.radius = 18 + world.rng.nextFloat() * 22;
            placeClear(r, a, 0.5f);
            r.rot.set(Quat.axis(
                            world.rng.nextFloat() - .5f,
                            world.rng.nextFloat() - .5f,
                            world.rng.nextFloat() - .5f,
                            world.rng.nextFloat() * 6)
                    .normalize());
            world.rocks.add(r);
        }
    }

    private void placeClear(Rock r, float a, float ySpread) {
        for (int t = 0; t < 12; t++) {
            r.pos.set(
                    (world.rng.nextFloat() * 2 - 1) * a * .92f,
                    (world.rng.nextFloat() * 2 - 1) * a * ySpread,
                    (world.rng.nextFloat() * 2 - 1) * a * .92f);
            if (Math.abs(r.pos.z) < 220 && Math.abs(r.pos.x) < 220 && !world.env.station) {
                continue;
            }
            boolean clear = true;
            for (Body b : world.bodies) {
                if (b.pos.dist(r.pos) < b.radius + r.radius + 40) {
                    clear = false;
                }
            }
            if (clear) {
                break;
            }
        }
    }

    void mode(int fixed) {
        switch (world.cfg.mode) {
            case World.MODE_CAMPAIGN -> mission();
            case World.MODE_SURVIVAL -> {
                world.objectiveText = "Survive the waves together";
                world.spawner.reservePool(14);
                world.dreadnought.add(true, 0); // Waits out of sight for every fifth wave.
            }
            case World.MODE_CTF -> {
                float d = world.env.arena * .62f;
                world.flags.base[0].set(0, groundOffset(0, d) + 70, d);
                world.flags.base[1].set(0, groundOffset(0, -d) + 70, -d);
                world.flags.pos[0].set(world.flags.base[0]);
                world.flags.pos[1].set(world.flags.base[1]);
                world.objectiveText = "Bring their flag to your base";
            }
            case World.MODE_KOTH -> world.objectiveText = "Hold the hill alone to score";
            case World.MODE_DUEL -> world.objectiveText = "One life a round. First to three.";
            default -> world.objectiveText = "Most kills wins";
        }
    }

    private float groundOffset(float x, float z) {
        return world.env.ground ? world.height(x, z) : 0;
    }

    private void mission() {
        Mission m = world.mission;
        world.objectiveText = m.goal;
        int max = 0;
        for (int[] w : m.waves) {
            max = Math.max(max, w[0] + w[1] + w[2]);
        }
        String[] wing = {"VOSS", "TANAKA", "OKAFOR"};
        for (int i = 0; i < m.wingmen; i++) {
            Ship s = world.addShip(
                    wing[i],
                    0,
                    new Loadout(
                            i == 0 ? ShipClass.TALON : i == 1 ? ShipClass.BROADSIDE : ShipClass.BULWARK,
                            Gun.PULSE,
                            Secondary.MISSILE,
                            ShipModule.SHIELD),
                    true);
            s.aim = 0.75f;
        }
        world.spawner.reservePool(max);
        float a = world.env.arena;
        for (int i = 0; i < m.transports; i++) {
            Body b = world.addBody(
                    Body.TRANSPORT,
                    0,
                    -a * .6f,
                    groundOffset(0, 0) + 40 + i * 60,
                    -120 + i * 90,
                    32,
                    700,
                    "TRANSPORT " + (i + 1));
            // Nose first
            b.vel.set(16, 0, 0);
            b.rot.set(Quat.axis(0, 1, 0, (float) -Math.PI / 2));
        }
        for (int i = 0; i < m.generators; i++) {
            double t = i * 2 * Math.PI / Math.max(1, m.generators);
            float rr = world.env.station ? 340 : a * .5f;
            float x = (float) Math.cos(t) * rr, z = (float) Math.sin(t) * rr;
            float y = world.env.ground ? world.height(x, z) + 30 : (world.env.station ? 70 : (i % 2 == 0 ? 90 : -90));
            world.addBody(Body.GENERATOR, 1, x, y, z, 26, 260, "GENERATOR " + (i + 1));
        }
        for (int i = 0; i < m.turrets; i++) {
            double t = (i + .5) * 2 * Math.PI / Math.max(1, m.turrets);
            float rr = a * .42f;
            float x = (float) Math.cos(t) * rr, z = (float) Math.sin(t) * rr;
            float y = world.env.ground ? world.height(x, z) + 12 : 20 - i * 12;
            float hp = 60;
            if (world.env.station) {
                // On the roofs of the forts around the citadel, spread as evenly as there are guns for.
                double f = Math.round(i * 8f / m.turrets) * Math.PI / 4;
                x = (float) Math.cos(f) * 260;
                z = (float) Math.sin(f) * 260;
                y = 61.5f;
                // These carry the core's shield.
                if (m.objective == Mission.CORE_RUN) {
                    hp = 160;
                }
            }
            world.addBody(Body.TURRET, 1, x, y, z, 12, hp, "TURRET " + (i + 1));
        }
        for (int i = 0; i < m.frigates; i++) {
            Body b = world.addBody(
                    Body.FRIGATE,
                    1,
                    a * .35f * (i == 0 ? 1 : -1),
                    40,
                    a * .3f * (i == 0 ? -1 : 1),
                    60,
                    900,
                    "FRIGATE " + (i + 1));
            b.vel.set(i == 0 ? -5 : 5, 0, 3);
            b.rot.set(Quat.axis(0, 1, 0, (float) Math.atan2(-b.vel.x, -b.vel.z)));
        }
        for (int i = 0; i < m.capitals; i++) {
            world.dreadnought.add(false, i * 3.1416f + 2.4f);
        }
        if (m.objective == Mission.CORE_RUN) {
            world.addBody(Body.CORE, 1, 0, 205, 0, 34, 900, "CORE").guarded = world.coreTurrets() > 0;
        }
        world.comm("VARGA: " + m.brief);
    }
}
