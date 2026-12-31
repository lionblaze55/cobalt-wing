package io.github.lionblaze55.cobaltwing.core;

/** Ships against everything solid: the edge of the zone, rocks, stations, hulls, the ground and each other. */
public final class Collisions {
    private static final float[] YARD_REACH = {
        Hulls.reach(Hulls.YARD[0]), Hulls.reach(Hulls.YARD[1]), Hulls.reach(Hulls.YARD[2])
    };

    // Between the middles of two enemies, about where their wings touch.
    private static final float RAM_REACH = 15;

    private final World world;
    private float[] zone;
    boolean ramming; // A kill right now is by ramming.

    Collisions(World world) {
        this.world = world;
    }

    // ---- Shapes ----

    /**
     * How a sphere touches one of the big things: the way out in world space and how far, as {x, y, z, depth}. Null
     * when it doesn't. Only for bodies that have solids.
     */
    public float[] hullTouch(Body h, V3 p, float r) {
        return hullTouch(h, p.x, p.y, p.z, r);
    }

    float[] hullTouch(Body h, float x, float y, float z, float r) {
        return touch(h.solids, h.reach, Dreadnought.SCALE, h.pos, h.rot, x, y, z, r);
    }

    float[] yardTouch(Rock k, V3 p, float r) {
        return yardTouch(k, p.x, p.y, p.z, r);
    }

    float[] yardTouch(Rock k, float x, float y, float z, float r) {
        float scale = k.radius * Hulls.YARD_SCALE;
        return touch(Hulls.YARD[k.shape], YARD_REACH[k.shape], scale, k.pos, k.rot, x, y, z, r);
    }

    /**
     * The solids of something at pos, turned by rot, with scale meters to a unit. This runs hundreds of times a tick, so
     * it only makes objects when they touch.
     */
    private static float[] touch(
            float[][] solids, float reach, float scale, V3 pos, Quat rot, float x, float y, float z, float r) {
        float far = reach * scale + r, dx = x - pos.x, dy = y - pos.y, dz = z - pos.z;
        if (dx * dx + dy * dy + dz * dz > far * far) {
            return null;
        }
        // Turned back into the model's own directions: Quat.rot with the opposite turn.
        float a = -rot.x, b = -rot.y, c = -rot.z, w = rot.w, unit = 1 / scale;
        float tx = 2 * (b * dz - c * dy), ty = 2 * (c * dx - a * dz), tz = 2 * (a * dy - b * dx);
        float[] t = Hulls.touch(
                solids,
                (dx + w * tx + b * tz - c * ty) * unit,
                (dy + w * ty + c * tx - a * tz) * unit,
                (dz + w * tz + a * ty - b * tx) * unit,
                r / scale);
        if (t == null) {
            return null;
        }
        V3 n = rot.rot(t[0], t[1], t[2]);
        return new float[] {n.x, n.y, n.z, t[3] * scale};
    }

    /**
     * Whether something small going from a to b runs into the solids. It moves a few meters a step, so checking the
     * middle and the end is enough.
     */
    boolean strikes(Body h, V3 a, V3 b) {
        return hullTouch(h, (a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2, 1.5f) != null
                || hullTouch(h, b, 1.5f) != null;
    }

    // ---- Rocks, hulls and the ground ----

    /** Keeps a ship out of everything solid, and out of the ground. */
    void collide(Ship s) {
        for (int i = 0; i < world.rocks.size(); i++) {
            Rock r = world.rocks.get(i);
            if (r.kind == 1) {
                float[] t = yardTouch(r, s.pos, World.SHIP_RADIUS);
                if (t != null) {
                    scrape(s, new V3(t[0], t[1], t[2]), t[3]);
                }
                continue;
            }
            float d = r.radius * .9f + World.SHIP_RADIUS;
            if (s.pos.dist2(r.pos) < d * d) {
                bounce(s, r.pos, d);
            }
        }
        for (int i = 0; i < world.bodies.size(); i++) {
            Body b = world.bodies.get(i);
            if (!b.alive) {
                continue;
            }
            if (b.solids != null) {
                // Twice, for a corner such as the one between a trench wall and its floor.
                for (int k = 0; k < 2; k++) {
                    float[] t = hullTouch(b, s.pos, World.SHIP_RADIUS);
                    if (t == null) {
                        break;
                    }
                    scrape(s, new V3(t[0], t[1], t[2]), t[3]);
                }
                continue;
            }
            float d = b.radius + World.SHIP_RADIUS;
            if (s.pos.dist2(b.pos) < d * d) {
                bounce(s, b.pos, d);
            }
        }
        if (world.env.ground) {
            float h = world.height(s.pos.x, s.pos.z) + World.SHIP_RADIUS;
            if (s.pos.y < h) {
                s.pos.y = h + 2;
                s.vel.y = Math.abs(s.vel.y) + 40;
                deflect(s, new V3(0, 1, 0), .5f);
                if (world.authoritative) {
                    world.damage.hurt(s, 30 * Math.max(.4f, s.speed / (140 * Flight.PACE)), Damage.CRASH, false);
                }
            }
        }
        float[] lim = zone();
        wall(s, s.pos.x, lim[0], 1, 0, 0);
        wall(s, s.pos.y, lim[1], 0, 1, 0);
        wall(s, s.pos.z, lim[2], 0, 0, 1);
    }

    /**
     * Touching something solid. A glancing touch slides along it and costs next to nothing. Flying straight in is a
     * crash: it stops you, and costs more the faster you went, up to everything you have at full boost.
     */
    private void scrape(Ship s, V3 n, float depth) {
        s.pos.addScaled(n, depth + .3f);
        float into = -s.vel.dot(n);
        if (into <= 0) {
            return;
        }
        boolean hard = into > .45f * s.vel.len();
        s.vel.addScaled(n, into * (hard ? 1.6f : 1.15f));
        if (hard) {
            s.speed *= .4f;
        }
        deflect(s, n, .35f);
        if (into <= 10) {
            return;
        }
        if (!hard) {
            if (world.authoritative) {
                world.damage.hurt(s, 1.5f, Damage.CRASH, false);
            }
            return;
        }
        // Still the same crash.
        if (s.crashT > 0) {
            return;
        }
        s.crashT = .6f;
        crash(s, n, 10 + into * into / 78);
    }

    /** Off a rock, seen as a ball with its middle at c. */
    private void bounce(Ship s, V3 c, float d) {
        V3 n = s.pos.minus(c).norm();
        s.pos.set(c.plus(n.times(d + 1)));
        float into = -s.vel.dot(n);
        if (into > 0) {
            s.vel.addScaled(n, into * 1.6f);
        }
        s.speed *= .6f;
        deflect(s, n, .4f);
        if (world.authoritative && into > 10) {
            world.damage.hurt(s, Math.min(40, into * .35f), Damage.CRASH, false);
        }
    }

    /**
     * Turns the nose away from something it ran into, just far enough to fly along it and never more than max. The turn
     * is spread over the next moments (see flight), and a new knock replaces the last one instead of adding to it, so
     * a ship that slides or bounces along a wall doesn't get thrown around.
     */
    private static void deflect(Ship s, V3 n, float max) {
        float into = (float) Math.asin(V3.clamp(-s.rot.forward().dot(n), -1, 1));
        // Already pointing away.
        if (into <= 0) {
            return;
        }
        float turn = Math.min(max, into + .05f), side = n.dot(s.rot.right()), up = s.fighter ? n.dot(s.rot.up()) : n.y;
        // Head on: pick a side.
        if (side * side + up * up < .1f) {
            side = side < 0 ? -1 : 1;
        }
        float l = Math.max(Math.abs(side), Math.abs(up));
        s.kickYaw = -turn * side / l;
        s.kickPitch = turn * up / l;
    }

    /** Sparks where it hit, and what it costs. Only the host decides that. */
    private void crash(Ship s, V3 n, float cost) {
        if (!world.authoritative) {
            return;
        }
        float r = World.SHIP_RADIUS;
        world.emit(Event.HIT, Event.HIT_CRASH, s.id, s.pos.x - n.x * r, s.pos.y - n.y * r, s.pos.z - n.z * r, -1, 0, 0);
        world.damage.hurt(s, cost, Damage.CRASH, false);
    }

    /** What being thrown aside does to a ship: it loses half its speed and slides for a moment. */
    static void knocked(Ship s, V3 n) {
        s.crashT = .6f;
        s.knockT = .5f;
        s.speed *= .5f;
        deflect(s, n, .6f);
    }

    // ---- The edge of the zone ----

    /**
     * The combat zone is a box around the middle of the arena: this far out along x, y and z. Its sides are solid.
     * Over ground the floor is the ground itself, and the ceiling is a little higher.
     */
    public float[] zone() {
        if (zone == null) {
            zone = new float[] {world.env.arena, world.env.arena + (world.env.ground ? 150 : 0), world.env.arena};
        }
        return zone;
    }

    /**
     * The sides of the combat zone. Flying into one throws the ship back, turns its nose and costs some hull. At a
     * shallow angle it only slides along.
     */
    private void wall(Ship s, float at, float lim, float x, float y, float z) {
        float deep = Math.abs(at) + World.SHIP_RADIUS - lim;
        if (deep <= 0) {
            return;
        }
        float in = at > 0 ? -1 : 1;
        V3 n = new V3(x * in, y * in, z * in);
        s.pos.addScaled(n, deep);
        float into = -s.vel.dot(n);
        if (into <= 0) {
            return;
        }
        boolean hard = into > .35f * s.vel.len() && into > 15;
        s.vel.addScaled(n, into * (hard ? 1.8f : 1.05f));
        deflect(s, n, hard ? .85f : .35f);
        if (!hard || s.crashT > 0) {
            return;
        }
        s.crashT = .6f;
        s.boundaryT = s.knockT = .5f;
        s.speed *= .5f;
        crash(s, n, Math.min(25, into * .2f));
    }

    boolean outside(V3 p) {
        float[] lim = zone();
        return Math.abs(p.x) > lim[0] || Math.abs(p.y) > lim[1] || Math.abs(p.z) > lim[2];
    }

    // ---- Ship against ship ----

    /**
     * Ships are solid to each other. Two enemies that fly into each other both pay the same, and more the faster they
     * closed: about half a ship at cruising speed, all of it when both are boosting. Teammates only shove each other
     * aside.
     */
    void ram() {
        for (int i = 0; i < world.ships.size(); i++) {
            for (int k = i + 1; k < world.ships.size(); k++) {
                Ship a = world.ships.get(i), b = world.ships.get(k);
                float r = a.team == b.team ? World.SHIP_RADIUS * 2 : RAM_REACH;
                if (!a.alive || !b.alive || !a.active || !b.active || a.pos.dist2(b.pos) >= r * r) {
                    continue;
                }
                V3 n = a.pos.minus(b.pos);
                float d = n.len();
                n = d > .01f ? n.times(1 / d) : a.rot.up();
                a.pos.addScaled(n, (r - d) / 2 + .05f);
                b.pos.addScaled(n, (d - r) / 2 - .05f);
                float closing = b.vel.minus(a.vel).dot(n);
                if (closing <= 0) {
                    continue;
                }
                boolean hard = a.team != b.team && closing > 40;
                a.vel.addScaled(n, closing * (hard ? .75f : .55f));
                b.vel.addScaled(n, -closing * (hard ? .75f : .55f));
                if (!hard || a.crashT > 0 && b.crashT > 0) {
                    continue;
                }
                float dmg = 10 + closing * closing / 400;
                V3 at = b.pos.plus(n.times(World.SHIP_RADIUS));
                for (int j = 0; j < 2; j++) {
                    Ship s = j == 0 ? a : b;
                    knocked(s, j == 0 ? n : n.times(-1));
                    world.emit(Event.HIT, Event.HIT_RAM, s.id, at.x, at.y, at.z, s.vel.x, s.vel.y, s.vel.z);
                }
                // Settled first: the reward for the kill mustn't save the one who also dies.
                boolean endA = doomed(a, dmg), endB = doomed(b, dmg);
                ramming = true;
                world.damage.hurt(a, endA ? 9999 : dmg, b.id, false);
                world.damage.hurt(b, endB ? 9999 : dmg, a.id, false);
                ramming = false;
            }
        }
    }

    private boolean doomed(Ship s, float d) {
        return s.hull + s.shield <= d * (world.cfg.twist == Daily.GLASS ? s.human ? 1.5f : 2 : 1);
    }
}
