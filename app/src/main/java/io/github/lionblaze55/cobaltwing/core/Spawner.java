package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Difficulty;
import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;

/** Puts ships into the arena, at the start, after a loss and wave by wave. */
public final class Spawner {
    public static final String[] ACES = {"BANE", "HAVOC", "CINDER", "ARGUS", "JINX", "DUSK", "FLINT", "KNAVE"};

    private final World world;
    int firstEnemyPool = 0, enemyPool = 0;

    Spawner(World world) {
        this.world = world;
    }

    /** Makes room for n enemies at once. The same ships come back as others, wave after wave. */
    void reservePool(int n) {
        firstEnemyPool = world.ships.size();
        enemyPool = n;
        for (int i = 0; i < n; i++) {
            Ship s = world.addShip(
                    "HOLLOW " + (i + 1), 1, new Loadout(ShipClass.DRONE, Gun.PULSE, Secondary.MISSILE), true);
            s.active = false;
        }
    }

    /** Brings a ship in on its own side, whole and fully loaded. first is false when it comes back. */
    public void spawn(Ship s, boolean first) {
        float a = world.env.arena * (world.cfg.mode == World.MODE_DUEL ? .26f : .48f); // Duels start closer.
        float side = s.team == 0 ? 1 : -1;
        float z = side * a + (world.rng.nextFloat() - .5f) * 100;
        float x = (s.id % 6 - 2.5f) * 45 + (world.rng.nextFloat() - .5f) * 16;
        float y = (s.id % 3) * 30 - 30 + (world.rng.nextFloat() - .5f) * 16;
        if (world.env.ground) {
            y = world.height(x, z) + 170 + (s.id % 3) * 30;
        } else if (world.env.station) {
            y = 80 + y;
        }
        s.pos.set(x, y, z);
        Body big = world.dreadnought.hull();
        // Clear of a dreadnought
        for (int i = 0; i < 8 && big != null && big.alive && Dreadnought.distance(big, s.pos) < 260; i++) {
            s.pos.y += s.pos.y >= big.pos.y || world.env.ground ? 70 : -70;
        }
        s.netPos.set(s.pos);
        s.forget();
        s.yaw = side > 0 ? 0 : (float) Math.PI; // Team 0 faces -Z toward the enemy.
        s.pitch = 0;
        s.bank = 0;
        s.over = s.overRate = 0;
        s.kickYaw = s.kickPitch = 0;
        s.rot.set(Quat.yawPitchBank(s.yaw, 0, 0));
        s.netRot.set(s.rot);
        s.speed = s.st.speed * .7f;
        s.vel.set(s.rot.forward().times(s.speed));
        s.netVel.set(s.vel);
        s.hull = s.st.hull;
        s.shield = s.st.shield;
        s.ammo = s.st.ammo;
        s.evades = s.st.evades;
        s.batteries = s.st.batteries;
        s.alive = true;
        s.fuel = 1;
        s.cloakT = 0;
        s.cloakCd = 0;
        s.lockT = 0;
        s.target = -1;
        s.boundaryT = s.knockT = 0;
        s.throttle = .7f;
        s.in.missileAsk = s.in.evadeAsk = 9;
        s.reload = 0;
        s.heat = s.ventT = s.coolT = s.charge = 0;
        s.hunter = -1;
        s.calmT = Difficulty.ALL[world.cfg.difficulty].calm * .6f;
        s.lockHeld = 0;
        s.rollT = 0;
        s.evadeRegen = 0;
        s.streak = 0;
        s.streakT = 0;
        s.killsThisLife = 0;
        s.ace = false;
        s.jinkT = 0;
        s.breakT = 0;
        s.chasedT = 0;
        s.in.throttle = .7f;
    }

    /** Brings in one of the pool as a given class of ship. Null if all of them are flying. */
    Ship spawnEnemy(int cls) {
        for (int i = firstEnemyPool; i < firstEnemyPool + enemyPool; i++) {
            Ship s = world.ships.get(i);
            if (!s.alive && s.respawnT <= 0) {
                s.setLoadout(new Loadout(cls, Gun.PULSE, Secondary.MISSILE));
                s.active = true;
                s.lives = 0;
                s.aim = Difficulty.ALL[world.cfg.difficulty].aim;
                spawn(s, false);
                if (world.cfg.mode == World.MODE_SURVIVAL && world.wave > 6) {
                    // Upgraded pilots need tougher company.
                    s.aim = Math.min(1.15f, s.aim + .02f * (world.wave - 6));
                    s.hull *= 1 + .06f * (world.wave - 6);
                }
                return s;
            }
        }
        return null;
    }

    /** Turns an enemy into a named ace: a better shot in a tougher ship. */
    void makeAce(Ship s) {
        if (s == null) {
            return;
        }
        s.ace = true;
        s.aim = Math.min(1.2f, s.aim + .25f);
        s.hull = s.st.hull * 1.7f;
        world.comm("VARGA: Ace on the field: " + ACES[s.id % ACES.length] + ". Watch yourself.");
    }
}
