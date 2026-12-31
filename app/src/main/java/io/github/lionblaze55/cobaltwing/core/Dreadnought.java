package io.github.lionblaze55.cobaltwing.core;

/** The dreadnought: its shape and guns, its slow circle around the arena, and how it breaks up. */
public final class Dreadnought {
    /** Meters per unit of the dreadnought's plans: the boxes below, its parts, and its model in render.models.Capital. */
    public static final float SCALE = 2.5f;

    /**
     * The hull as boxes, middle x, y, z and half sizes, in plan units. Bow toward -Z. Two ridges along the top leave a
     * trench down the middle, 105 meters wide, that ends at the tower. The reactor sits in front of it.
     */
    public static final float[][] BOXES = {
        // The hull: an armored belt over a belly that slopes in
        {0, -5, 0, 40, 7, 200},
        {0, -16.5f, 0, 36, 4.5f, 198},
        {0, -25.5f, 0, 31, 4.5f, 198},
        // The ridges either side of the trench
        {-30, 13, 0, 9, 11, 170},
        {30, 13, 0, 9, 11, 170},
        // The jaws ahead of the bow
        {-28, -6, -226, 10, 7, 26},
        {28, -6, -226, 10, 7, 26},
        // The tower
        {0, 14, 182, 28, 16, 14},
        {0, 45, 184, 17, 15, 11},
        // The stern wings
        {-45, -6, 143, 5.5f, 4, 54},
        {45, -6, 143, 5.5f, 4, 54},
        {-56, -6, 153, 6, 3.5f, 44},
        {56, -6, 153, 6, 3.5f, 44},
        {-66, -6, 165, 5, 3, 32},
        {66, -6, 165, 5, 3, 32},
        {-75, -6, 178, 5, 2.4f, 20},
        {75, -6, 178, 5, 2.4f, 20},
        // Their leading edges
        {-40, -6, 62, -62, -6, 114, 2.4f},
        {40, -6, 62, 62, -6, 114, 2.4f},
        {-62, -6, 114, -86, -6, 171, 1.8f},
        {62, -6, 114, 86, -6, 171, 1.8f},
        // The keel and the fin under the stern
        {0, -33, 14, 6, 3, 124},
        {0, -38, 168, 2.5f, 8, 30},
        {0, -54, 184, 2, 8, 15},
        // The spine along the trench floor
        {0, 3.2f, -31, 3.6f, 1.2f, 160},
        // The ribs over it
        {0, 30.5f, -160, 22, 2.5f, 1.2f},
        {0, 30.5f, -118, 22, 2.5f, 1.2f},
        {0, 30.5f, -76, 22, 2.5f, 1.2f},
        {0, 30.5f, -28, 22, 2.5f, 1.2f},
        {0, 30.5f, 28, 22, 2.5f, 1.2f},
        {0, 30.5f, 76, 22, 2.5f, 1.2f},
        {0, 30.5f, 108, 22, 2.5f, 1.2f},
        // The gun decks along the flanks
        {-47, -5, -52, 7, 5, 58},
        {47, -5, -52, 7, 5, 58},
        // The two lesser towers
        {-31, 33, 154, 6, 9, 9},
        {31, 33, 154, 6, 9, 9},
        // The hangar under the belly, and the gun under the bow
        {0, -38, -10, 15, 6, 42},
        {0, -21, -222, 3, 3, 26},
        // The cowls around the engines
        {-26, -14, 201, 14, 14, 4},
        {0, -14, 201, 14, 14, 4},
        {26, -14, 201, 14, 14, 4},
        // The ring behind the reactor, the pipes into it, and the tower's middle
        {0, 17, 166, 18, 18, 3},
        {0, 3.6f, 142, 6, 2, 14},
        {0, 38, 184, 20, 8, 12},
        // The front of the ridges, and the outside of the jaws
        {-30, 10, -174, 8, 8, 4},
        {30, 10, -174, 8, 8, 4},
        {-37, -7, -210, 3, 3, 18},
        {37, -7, -210, 3, 3, 18},
        // The fins on the wingtips
        {-82, 0, 185, 2.5f, 5, 12},
        {82, 0, 185, 2.5f, 5, 12},
        {-86, 9, 192, 2.5f, 5, 8},
        {86, 9, 192, 2.5f, 5, 8},
        {-81.5f, -12, 186, 2, 5, 11},
        {81.5f, -12, 186, 2, 5, 11},
        // What sticks out of it, as rods (see Hulls).
        // The tower's horns and crown
        {20f, 38f, 184f, 34f, 52f, 193f, 2f},
        {-20f, 38f, 184f, -34f, 52f, 193f, 2f},
        {34f, 52f, 193f, 44.6f, 75f, 201f, 1.4f},
        {-34f, 52f, 193f, -44.6f, 75f, 201f, 1.4f},
        {8f, 57f, 188f, 12f, 81f, 198f, 1.1f},
        {-8f, 57f, 188f, -12f, 81f, 198f, 1.1f},
        // The wingtips
        {83f, -6f, 185f, 4f, 1.6f, 14f},
        {-83f, -6f, 185f, 4f, 1.6f, 14f},
        {80f, -5f, 184f, 89.6f, 15f, 195.5f, 2.4f},
        {-80f, -5f, 184f, -89.6f, 15f, 195.5f, 2.4f},
        {80f, -7f, 185f, 85.8f, -21f, 195f, 2f},
        {-80f, -7f, 185f, -85.8f, -21f, 195f, 2f},
        // The jaws' tips, barbs and tusks
        {28f, -5f, -250f, 28f, -5f, -265f, 1.6f},
        {-28f, -5f, -250f, -28f, -5f, -265f, 1.6f},
        {37f, -4f, -206f, 51.6f, -2f, -196f, 2.2f},
        {-37f, -4f, -206f, -51.6f, -2f, -196f, 2.2f},
        {37f, -8f, -200f, 45.6f, -12.6f, -193f, 1.6f},
        {-37f, -8f, -200f, -45.6f, -12.6f, -193f, 1.6f},
        {20.5f, 2f, -196f, 19.5f, 14.5f, -194.5f, 1.5f},
        {-20.5f, 2f, -196f, -19.5f, 14.5f, -194.5f, 1.5f},
        // The mast over the tower, and the fins on the ribs
        {0, 57, 188, 0, 80, 196, 2.5f},
        {0, 80, 196, 0, 99, 202, 1.2f},
        {0, 33, -160, 0, 39.6f, -158.1f, .8f},
        {0, 33, -118, 0, 39.6f, -116.1f, .8f},
        {0, 33, -76, 0, 39.6f, -74.1f, .8f},
        {0, 33, -28, 0, 39.6f, -26.1f, .8f},
        {0, 33, 28, 0, 39.6f, 29.9f, .8f},
        {0, 33, 76, 0, 39.6f, 77.9f, .8f},
        {0, 33, 108, 0, 39.6f, 109.9f, .8f},
    };

    public static final int ENGINES = 3;
    public static final float ARRIVE = 1.4f;
    private static final float CIRCLE = 480, SPEED = 16;

    public static final float[][] TURRETS = {
        {-30, 29, -140},
        {30, 29, -140},
        {-30, 29, -50},
        {30, 29, -50},
        {-30, 29, 50},
        {30, 29, 50},
        {-30, 29, 130},
        {30, 29, 130},
        {-47, 2.5f, -84},
        {47, 2.5f, -84},
        {-47, 2.5f, -20},
        {47, 2.5f, -20},
        {0, -38, -90},
        {0, -38, 70}
    };
    public static final float GUN = 15; // How big those are, in meters

    private final World world;

    Dreadnought(World world) {
        this.world = world;
    }

    // ---- Building one ----

    /** Puts a dreadnought on its slow circle around the arena. A dormant one is only a promise until wakeCapital. */
    void add(boolean dormant, float angle) {
        final float y = height();
        for (int i = world.rocks.size() - 1; i >= 0; i--) { // Clear its lane.
            Rock r = world.rocks.get(i);
            float out = (float) Math.sqrt(r.pos.x * r.pos.x + r.pos.z * r.pos.z);
            if (out > 280 - r.radius && out < 830 + r.radius && Math.abs(r.pos.y - y) < 130 + r.radius) {
                world.rocks.remove(i);
            }
        }
        Body h = world.addBody(Body.CAPITAL, 1, 0, y, 0, 230 * SCALE, 1, "DREADNOUGHT");
        for (int i = 0; i < ENGINES; i++) {
            part(h, Body.ENGINE, -26 + 26 * i, -14, 206, 13 * SCALE, 420, "ENGINE " + (i + 1));
        }
        part(h, Body.REACTOR, 0, 17, 148, 13 * SCALE, 1300, "REACTOR").guarded = true;
        for (int i = 0; i < TURRETS.length; i++) {
            part(h, Body.TURRET, TURRETS[i][0], TURRETS[i][1], TURRETS[i][2], GUN, 70, "FLAK " + (i + 1));
        }
        place(h, angle);
        if (dormant) {
            for (Body b : world.bodies) {
                if (b == h || b.parent == h.id) {
                    b.alive = false;
                }
            }
        }
    }

    private Body part(Body h, int kind, float x, float y, float z, float r, float hp, String name) {
        Body b = world.addBody(kind, 1, 0, 0, 0, r, hp, name);
        b.parent = h.id;
        b.local.set(x * SCALE, y * SCALE, z * SCALE);
        return b;
    }

    private void place(Body h, float angle) {
        h.yaw = angle;
        h.rot.set(Quat.axis(0, 1, 0, angle));
        h.speed = SPEED;
        h.pos.set(h.rot.right().times(CIRCLE)).y = height();
        for (Body b : world.bodies) {
            if (b.parent == h.id) {
                b.pos.set(h.pos.plus(h.rot.rot(b.local)));
            }
        }
    }

    // ---- Where it is ----

    public Body hull() {
        for (Body b : world.bodies) {
            if (b.kind == Body.CAPITAL) {
                return b;
            }
        }
        return null;
    }

    boolean alive() {
        Body c = hull();
        return c != null && c.alive;
    }

    /** Roughly how far a point is from the hull's long axis. */
    static float distance(Body h, V3 p) {
        V3 q = h.rot.conj().rot(p.minus(h.pos));
        q.z -= V3.clamp(q.z, -200 * SCALE, 200 * SCALE);
        return q.len();
    }

    private float height() {
        return world.env.ground ? 260 : world.env.station ? 330 : 40;
    }

    // ---- What it does ----

    /** Moves a dreadnought and carries its parts along. Runs on clients too; the host's snapshots correct any drift. */
    void step(Body h) {
        if (h.arriveT > 0) {
            h.arriveT -= World.DT;
        }
        int engines = 0;
        for (Body b : world.bodies) {
            if (b.parent == h.id && b.kind == Body.ENGINE && b.alive) {
                engines++;
            }
        }
        float want = h.dyingT >= 0 ? 0 : SPEED * engines / ENGINES;
        h.speed += (want - h.speed) * World.DT * .4f;
        h.yaw += h.speed / CIRCLE * World.DT;
        h.rot.set(Quat.axis(0, 1, 0, h.yaw));
        h.vel.set(h.rot.forward().times(h.speed));
        h.pos.addScaled(h.vel, World.DT);
        for (Body b : world.bodies) {
            if (b.parent == h.id) {
                b.pos.set(h.pos.plus(h.rot.rot(b.local)));
                b.rot.set(h.rot);
                b.vel.set(h.vel);
                if (b.kind == Body.REACTOR) {
                    b.guarded = engines > 0;
                }
            }
        }
        if (!world.authoritative || h.dyingT < 0) {
            return;
        }
        // The reactor has gone. Fires run along the hull for a few seconds, then it breaks in two.
        float before = h.dyingT;
        h.dyingT -= World.DT;
        if ((int) (before * 3.2f) != (int) (h.dyingT * 3.2f)) {
            V3 p = h.pos.plus(h.rot.rot(
                    (world.rng.nextFloat() - .5f) * 80 * SCALE,
                    (world.rng.nextFloat() * 50 - 20) * SCALE,
                    (world.rng.nextFloat() - .5f) * 380 * SCALE));
            world.emit(Event.BOOM, -1, 90 + world.rng.nextInt(90), p.x, p.y, p.z, 0, 0, 0);
        }
        if (h.dyingT >= 0) {
            return;
        }
        h.alive = false;
        h.hp = 0;
        for (Body b : world.bodies) {
            if (b.parent == h.id) {
                b.alive = false;
            }
        }
        for (int i = -2; i <= 2; i++) {
            V3 p = h.pos.plus(h.rot.rot(0, 0, i * 80 * SCALE));
            world.emit(Event.BOOM, -1, 255, p.x, p.y, p.z, 0, 0, 0);
        }
        world.emit(Event.KILL, h.dyingBy, World.BODY_ID + h.id, h.pos.x, h.pos.y, h.pos.z, 0, 0, 0);
        world.points += 1500;
        world.comm("VARGA: Dreadnought destroyed. Outstanding.");
        for (Ship s : world.ships) {
            if (s.alive && distance(h, s.pos) < 150) {
                world.damage.hurt(s, 60, -1, true);
            }
        }
    }

    /** Brings the waiting dreadnought into a survival wave, whole again and tougher each time. */
    void wake() {
        Body h = hull();
        if (h == null) {
            return;
        }
        float tough = 1 + .2f * (world.wave / 5f - 1);
        h.dyingT = -1;
        h.alive = true;
        h.hp = 1;
        for (Body b : world.bodies) {
            if (b.parent == h.id) {
                b.alive = true;
                b.hp = Math.min(30000, b.maxHp * tough);
                b.cd = 2;
            }
        }
        // It arrives where it has the most room, not on top of anyone.
        float best = -1, at = 0, turn = world.rng.nextFloat() * 6.28f;
        for (int i = 0; i < 12; i++) {
            place(h, turn + i * .5236f);
            float room = 1e9f;
            for (Ship s : world.ships) {
                if (s.alive && s.team == 0) {
                    room = Math.min(room, distance(h, s.pos));
                }
            }
            if (room > best) {
                best = room;
                at = h.yaw;
            }
        }
        place(h, at);
        h.arriveT = ARRIVE;
        world.comm("VARGA: Dreadnought! Take out its engines and the reactor shield drops. Then hit the reactor, at the"
                + " end of the trench.");
    }
}
