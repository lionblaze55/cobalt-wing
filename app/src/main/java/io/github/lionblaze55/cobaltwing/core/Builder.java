package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.content.ShipModule;

/** Fills the arena before a match: rocks, stations, and what the mode or the mission calls for. */
final class Builder {
    private final World world;

    Builder(World world) {
        this.world = world;
    }

    // ---- The arena ----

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
            r.shape = world.rng.nextInt(4);
            r.radius = 14 + world.rng.nextFloat() * world.rng.nextFloat() * 70;
            float ySpread = world.env.ring ? 0.1f : 0.8f;
            place(r, a, ySpread);
        }
        for (int i = 0; i < world.env.girders; i++) {
            Rock r = new Rock();
            r.kind = 1;
            r.shape = world.rng.nextInt(3);
            r.radius = 18 + world.rng.nextFloat() * 22;
            place(r, a, 0.5f);
        }
    }

    /** Adds a rock somewhere with room for it, turned any way. */
    private void place(Rock r, float a, float ySpread) {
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
        r.rot.set(Quat.axis(
                        world.rng.nextFloat() - .5f,
                        world.rng.nextFloat() - .5f,
                        world.rng.nextFloat() - .5f,
                        world.rng.nextFloat() * 6)
                .normalize());
        world.rocks.add(r);
    }

    private float groundOffset(float x, float z) {
        return world.env.ground ? world.height(x, z) : 0;
    }

    // ---- What the mode needs ----

    /** Sets up what the mode is played with, once the people and bots of the roster are in. */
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

    // ---- What a mission needs ----

    /** Puts everything a mission of the campaign asks for into the arena. */
    private void mission() {
        Mission m = world.mission;
        world.objectiveText = m.goal;
        wingmen(m.wingmen);
        int most = 0; // Enemies in one wave
        for (int[] w : m.waves) {
            most = Math.max(most, w[0] + w[1] + w[2]);
        }
        world.spawner.reservePool(world.school != null ? School.DRONES : most);
        transports(m.transports);
        generators(m.generators);
        turrets(m);
        frigates(m.frigates);
        for (int i = 0; i < m.capitals; i++) {
            world.dreadnought.add(false, i * 3.1416f + 2.4f);
        }
        if (m.objective == Mission.CORE_RUN) {
            world.addBody(Body.CORE, 1, 0, 205, 0, 34, 900, "CORE").guarded = world.coreTurrets() > 0;
        }
        world.comm("VARGA: " + m.brief);
    }

    /** Who flies with you, in ships of their own. */
    private void wingmen(int count) {
        String[] names = {"VOSS", "TANAKA", "OKAFOR"};
        int[] ships = {ShipClass.TALON, ShipClass.BROADSIDE, ShipClass.BULWARK};
        for (int i = 0; i < count; i++) {
            Loadout l = new Loadout(ships[Math.min(i, 2)], Gun.PULSE, Secondary.MISSILE, ShipModule.SHIELD);
            world.addShip(names[i], 0, l, true).aim = 0.75f;
        }
    }

    /** The convoy, side by side on its way across the arena. */
    private void transports(int count) {
        for (int i = 0; i < count; i++) {
            float x = -world.env.arena * .6f, y = groundOffset(0, 0) + 40 + i * 60, z = -120 + i * 90;
            Body b = world.addBody(Body.TRANSPORT, 0, x, y, z, 32, 700, "TRANSPORT " + (i + 1));
            b.vel.set(16, 0, 0);
            b.rot.set(Quat.axis(0, 1, 0, (float) -Math.PI / 2)); // Nose first
        }
    }

    /** In a ring, on the ground if there is any. */
    private void generators(int count) {
        for (int i = 0; i < count; i++) {
            double t = i * 2 * Math.PI / Math.max(1, count);
            float out = world.env.station ? 340 : world.env.arena * .5f;
            float x = (float) Math.cos(t) * out, z = (float) Math.sin(t) * out, y = i % 2 == 0 ? 90 : -90;
            if (world.env.ground) {
                y = world.height(x, z) + 30;
            } else if (world.env.station) {
                y = 70;
            }
            world.addBody(Body.GENERATOR, 1, x, y, z, 26, 260, "GENERATOR " + (i + 1));
        }
    }

    /** In a ring too, or on the roofs of the forts around the citadel. */
    private void turrets(Mission m) {
        for (int i = 0; i < m.turrets; i++) {
            double t = (i + .5) * 2 * Math.PI / Math.max(1, m.turrets);
            float out = world.env.arena * .42f;
            float x = (float) Math.cos(t) * out, z = (float) Math.sin(t) * out;
            float y = world.env.ground ? world.height(x, z) + 12 : 20 - i * 12;
            if (world.env.station) { // Spread over the eight forts as evenly as there are guns for
                double f = Math.round(i * 8f / m.turrets) * Math.PI / 4;
                x = (float) Math.cos(f) * 260;
                z = (float) Math.sin(f) * 260;
                y = 61.5f;
            }
            // When they carry the core's shield they take more.
            float hp = world.env.station && m.objective == Mission.CORE_RUN ? 160 : 60;
            world.addBody(Body.TURRET, 1, x, y, z, 12, hp, "TURRET " + (i + 1));
        }
    }

    /** On opposite sides, drifting. */
    private void frigates(int count) {
        float a = world.env.arena;
        for (int i = 0; i < count; i++) {
            float x = a * .35f * (i == 0 ? 1 : -1), z = a * .3f * (i == 0 ? -1 : 1);
            Body b = world.addBody(Body.FRIGATE, 1, x, 40, z, 60, 900, "FRIGATE " + (i + 1));
            b.vel.set(i == 0 ? -5 : 5, 0, 3);
            b.rot.set(Quat.axis(0, 1, 0, (float) Math.atan2(-b.vel.x, -b.vel.z)));
        }
    }
}
