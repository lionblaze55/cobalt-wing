package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Difficulty;
import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.content.ShipModule;

/**
 * Who is in whose sights: missile locks, the aim box, the help for people's guns, and how hard computer pilots may
 * press a person.
 */
public final class Targeting {
    /**
     * Lock cone half-angle. StarPagga locks anything inside its big reticle ring, about a quarter of the screen height
     * in radius.
     */
    public static final float LOCK_CONE_DEG = 15.5f;

    public static final float LOCK_CONE = (float) Math.cos(Math.toRadians(LOCK_CONE_DEG));
    private static final float BEND_FOR = 1;
    /** Below this part of its full strength the soft lock is off. */
    private static final float WORTH = .2f;
    /** See blocked. */
    private static final float LOOSE = .8f, ALL = 1;

    private final World world;

    Targeting(World world) {
        this.world = world;
    }

    // ---- Locking on ----

    /** Picks the enemy closest to the nose and winds up the missile lock while it stays near the crosshair. */
    void updateLock(Ship s, float dt) {
        int best = nearestTheNose(s);
        if (best != s.target) {
            s.lockT = 0;
        }
        s.target = best;
        float need = Secondary.ALL[s.loadout.secondary].lock * s.st.lockScale;
        if (best >= 0 && need > 0 && s.ammo > 0) {
            windUp(s, need, dt);
        } else {
            s.lockT = 0;
        }
        s.lockHeld = s.lockT >= 1 ? s.lockHeld + dt : 0;
    }

    /** The enemy closest to where the nose points, within reach. An id as in pos, or -1. */
    private int nearestTheNose(Ship s) {
        V3 f = s.rot.forward();
        int best = -1;
        float bestDot = .86f;
        for (int i = 0; i < world.ships.size(); i++) {
            Ship o = world.ships.get(i);
            if (!o.alive || o.team == s.team || o.cloaked()) {
                continue;
            }
            float d2 = o.pos.dist2(s.pos);
            if (d2 > 1500 * 1500) {
                continue;
            }
            float dot = s.pos.aim(o.pos, f);
            // People aim ahead of a target, at the box, which can bring the nose closer to someone else. It still
            // counts. Not with a railgun, which needs no lead.
            if (!s.bot && s.charge <= 0 && d2 < 800 * 800) {
                V3 at = intercept(s, o.id);
                if (at != null) {
                    dot = Math.max(dot, s.pos.aim(at, f));
                }
            }
            dot = preferred(s, o.id, dot, bestDot);
            if (dot > bestDot) {
                bestDot = dot;
                best = o.id;
            }
        }
        for (int i = 0; i < world.bodies.size(); i++) {
            Body b = world.bodies.get(i);
            if (b.team == s.team || !b.targetable() || b.pos.dist2(s.pos) > 2000 * 2000) {
                continue;
            }
            // The big parts of a dreadnought come before its many turrets.
            float dot = s.pos.aim(b.pos, f) - (b.parent >= 0 && b.kind == Body.TURRET ? .015f : 0);
            dot = preferred(s, World.BODY_ID + b.id, dot, bestDot);
            if (dot > bestDot) {
                bestDot = dot;
                best = World.BODY_ID + b.id;
            }
        }
        return best;
    }

    /** Sticks with the target it has, and for people puts anyone in the open first. */
    private float preferred(Ship s, int target, float dot, float toBeat) {
        if (target == s.target) {
            dot += s.charge > 0 ? .0003f : .03f; // A railgun goes for whoever it points at.
        }
        return dot > toBeat && !s.bot && hidden(s, target) ? dot - .08f : dot;
    }

    /** need: the seconds it takes. */
    private void windUp(Ship s, float need, float dt) {
        V3 at = pos(s.target);
        Ship o = s.target < World.BODY_ID ? world.ships.get(s.target) : null,
                prey = s.bot && o != null && o.human ? o : null;
        if (prey != null) {
            need *= Difficulty.ALL[world.skill(s)].lock;
        }
        // Timed from StarPagga footage: brackets close on a target inside the ring in roughly 0.5 to 1 second.
        boolean inside = s.pos.aim(at, s.rot.forward()) > LOCK_CONE && at.dist(s.pos) < 1300;
        // Looking for what is in the way is slow, so only when it matters.
        if ((inside || s.lockT > 0) && hidden(s, s.target)) { // Something came between: the lock is gone.
            s.lockT = 0;
        } else if (inside && (prey == null || mayHunt(s, prey))) {
            s.lockT = Math.min(1, s.lockT + dt / need);
        } else {
            // Brackets fall away quickly, as in the original footage.
            s.lockT = Math.max(0, s.lockT - dt * 3);
        }
    }

    // ---- How hard computer pilots press a person ----

    // Left to themselves, every computer pilot in range would lock on to the same person at once, and again the moment
    // they shook one off. These make them take turns.
    /** Whether a computer pilot may go for a lock on a person. The first to ask when things are calm gets to. */
    private boolean mayHunt(Ship s, Ship prey) {
        if (prey.hunter == s.id) {
            return true;
        }
        if (prey.hunter >= 0 || prey.calmT > 0 || s.pos.dist(prey.pos) > 950) {
            return false;
        }
        for (Missile m : world.missiles) {
            if (m.target == prey.id) {
                return false;
            }
        }
        prey.hunter = s.id;
        prey.huntT = 0;
        prey.huntPeak = 0;
        return true;
    }

    /** Nobody goes for a lock on this person for a while: part of the full time for the difficulty. */
    void calm(Ship prey, float part) {
        int l = world.skill(prey.hunter >= 0 ? world.ships.get(prey.hunter) : null);
        prey.hunter = -1;
        prey.calmT = Math.max(prey.calmT, part * Difficulty.ALL[l].calm);
    }

    /** Follows the one computer pilot that is locking on to a person, and gives a break once it is over. */
    void watchHunter(Ship prey, float dt) {
        if (prey.calmT > 0) {
            prey.calmT -= dt;
        }
        if (prey.hunter < 0) {
            return;
        }
        Ship h = world.ships.get(prey.hunter);
        prey.huntT += dt;
        prey.huntPeak = Math.max(prey.huntPeak, h.lockT);
        boolean lost = !h.alive
                || !h.active
                || h.team == prey.team
                || h.target != prey.id
                || h.lockT <= 0 && prey.huntT > .3f
                || h.lockHeld > 3;
        // Shaking one off early earns less of a break than a missile does.
        if (lost) {
            h.lockT = 0;
            calm(prey, prey.huntPeak > .3f ? .6f : .12f);
        }
    }

    /** Whether a computer pilot may shoot at a person now: only the closest few do. */
    boolean mayShoot(Ship s, Ship prey) {
        float d = s.pos.dist2(prey.pos);
        int closer = 0;
        for (Ship o : world.ships) {
            if (o != s
                    && o.bot
                    && o.alive
                    && o.active
                    && o.team == s.team
                    && o.goal == prey.id
                    && o.pos.dist2(prey.pos) < d) {
                closer++;
            }
        }
        return closer < Difficulty.ALL[world.skill(s)].guns;
    }

    /** The enemy closest to a missile lock on s, or null. Its lockT says how close: 1 means it can fire. */
    public Ship lockingOn(Ship s) {
        Ship worst = null;
        for (int i = 0; i < world.ships.size(); i++) {
            Ship o = world.ships.get(i);
            if (o.alive
                    && o.active
                    && o.team != s.team
                    && o.target == s.id
                    && o.ammo > 0
                    && o.lockT > .1f
                    && Secondary.ALL[o.loadout.secondary].lock > 0
                    && (worst == null || o.lockT > worst.lockT)) {
                worst = o;
            }
        }
        return worst;
    }

    // ---- Anything that can be a target ----

    /** Where a target is. A target is the id of a ship, or BODY_ID plus the id of anything else. */
    public V3 pos(int t) {
        if (t >= World.BODY_ID) {
            return world.bodies.get(t - World.BODY_ID).pos;
        }
        return world.ships.get(t).pos;
    }

    public V3 vel(int t) {
        if (t >= World.BODY_ID) {
            return world.bodies.get(t - World.BODY_ID).vel;
        }
        return world.ships.get(t).vel;
    }

    public boolean alive(int t) {
        if (t < 0) {
            return false;
        }
        if (t >= World.BODY_ID) {
            int i = t - World.BODY_ID;
            return i < world.bodies.size() && world.bodies.get(i).alive;
        }
        return t < world.ships.size() && world.ships.get(t).alive;
    }

    // ---- What is in the way ----

    /**
     * Whether a hull, a rock or a hill stands between a ship's guns and a spot next to its target. edge is how much of a
     * rock counts: LOOSE for locks, which shouldn't flicker as a rock's edge slides by, and ALL for whether a shot gets
     * past.
     */
    private boolean blocked(Ship s, int target, V3 at, float edge) {
        V3 way = at.minus(s.pos);
        float d = way.len(),
                stop = d - (target >= World.BODY_ID ? world.bodies.get(target - World.BODY_ID).radius : 0) - 4;
        if (stop < 1) {
            return false;
        }
        way = way.times(1 / d);
        V3 end = s.pos.plus(way.times(stop));
        for (Body b : world.bodies) {
            if (b.alive
                    && b.solids != null
                    && World.BODY_ID + b.id != target
                    && V3.segDist2(s.pos, end, b.pos) < 700 * 700) {
                float mid = s.pos.along(way, b.pos), reach = b.reach * Dreadnought.SCALE + 3; // Only while near it.
                for (float k = 6 * Math.max(1, (int) ((mid - reach) / 6)); k <= Math.min(stop, mid + reach); k += 6) {
                    if (world.collisions.hullTouch(
                                    b, s.pos.x + way.x * k, s.pos.y + way.y * k, s.pos.z + way.z * k, 1.5f)
                            != null) {
                        return true;
                    }
                }
            }
        }
        for (Body b : world.bodies) {
            if (b.alive
                    && b.solids == null
                    && b.kind != Body.CAPITAL
                    && b.radius > 14
                    && World.BODY_ID + b.id != target
                    && V3.segDist2(s.pos, end, b.pos) < b.radius * b.radius * edge) {
                return true;
            }
        }
        for (Rock r : world.rocks) {
            if (r.kind != 1) {
                if (V3.segDist2(s.pos, end, r.pos) < r.radius * r.radius * edge) {
                    return true;
                }
            } else if (V3.segDist2(s.pos, end, r.pos)
                    < 4 * r.radius * r.radius) { // Its beams are thin: look closely, but only near it.
                float mid = s.pos.along(way, r.pos), reach = 2 * r.radius;
                for (float k = Math.max(2, mid - reach); k <= Math.min(stop, mid + reach); k += 2) {
                    if (world.collisions.yardTouch(r, s.pos.x + way.x * k, s.pos.y + way.y * k, s.pos.z + way.z * k, 1)
                            != null) {
                        return true;
                    }
                }
            }
        }
        if (world.env.ground) {
            for (float k = 20; k < stop; k += 20) {
                if (s.pos.y + way.y * k < world.height(s.pos.x + way.x * k, s.pos.z + way.z * k)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether something solid stands between a ship and its target. No lock of any kind works through that. */
    public boolean hidden(Ship s, int target) {
        return blocked(s, target, pos(target), LOOSE);
    }

    // ---- Aim: the guns ----

    /**
     * Where to point so that a shot fired now meets the target: a spot in space, or null if it can't catch up. Shots
     * carry the ship's own speed, so only the difference between the two matters.
     */
    public V3 intercept(Ship s, int target) {
        V3 r = (target < World.BODY_ID ? world.ships.get(target).seenBy(s) : pos(target)).minus(s.pos),
                v = vel(target).minus(s.vel);
        float sp = Gun.ALL[s.loadout.gun].speed, a = v.dot(v) - sp * sp, b = 2 * r.dot(v), c = r.dot(r);
        if (a > -1) {
            return null;
        }
        float t = (-b - (float) Math.sqrt(b * b - 4 * a * c)) / (2 * a);
        V3 at = r.plus(v.times(t));
        if (target < World.BODY_ID) {
            // A turning target: follow its arc, for as long as a turn is likely to last.
            Ship o = world.ships.get(target);
            float speed = o.vel.len();
            if (speed > 5) {
                V3 ahead = o.vel.times(1 / speed), side = o.bend.minus(ahead.times(o.bend.dot(ahead)));
                float pull = side.len(), rate = pull / speed;
                if (rate > .05f) {
                    side = side.times(1 / pull);
                    for (int i = 0; i < 4; i++) {
                        float h = Math.min(t, BEND_FOR),
                                si = (float) Math.sin(rate * h),
                                co = (float) Math.cos(rate * h);
                        float along = speed * (si / rate + (t - h) * co),
                                over = speed * ((1 - co) / rate + (t - h) * si);
                        at = r.plus(ahead.times(along)).plus(side.times(over)).minus(s.vel.times(t));
                        t = at.len() / sp;
                    }
                }
            }
        }
        return s.pos.plus(at);
    }

    /** Which way to fly at a given speed to meet something on a steady course. */
    static V3 lead(V3 from, float speed, V3 at, V3 vel) {
        V3 r = at.minus(from);
        float a = vel.dot(vel) - speed * speed, b = 2 * r.dot(vel), c = r.dot(r);
        if (a > -1) {
            return r.norm();
        }
        float t = (-b - (float) Math.sqrt(b * b - 4 * a * c)) / (2 * a);
        return r.plus(vel.times(t)).norm();
    }

    /**
     * Whether a shot fired now hits, as long as the target flies on the way it does. The box is green then. The soft lock
     * alone doesn't promise that: far away, a shot that bends toward the target can still pass it by.
     */
    public boolean onCourse(Ship s, int target) {
        V3 at = intercept(s, target);
        if (at == null) {
            return false;
        }
        Gun gun = Gun.ALL[s.loadout.gun];
        float pull = bendsTo(target) ? assist(s, target) : 0;
        if (pull < gun.assist * WORTH) {
            pull = 0;
        }
        if (at.dist(s.pos) > gun.speed * gun.life) {
            return false;
        }
        // The barrels take turns, so it has to be right for all of them.
        for (float[] end : ShipClass.ALL[s.loadout.ship].muzzles) {
            V3 from = s.pos.plus(s.rot.rot(end[0], end[1], end[2]));
            if (!meets(target, from, bent(s, from, at, pull), at, World.SHIP_RADIUS + gun.margin)) {
                return false;
            }
        }
        return !hidden(s, target) && !blocked(s, target, at, ALL);
    }

    /**
     * Whether a shot from a place hits a target that is at another place by then. way is the shot's direction, and width
     * is how close to a ship it has to pass.
     */
    private boolean meets(int target, V3 from, V3 way, V3 at, float width) {
        V3 to = at.minus(from);
        float far = to.dot(way), miss = to.minus(way.times(far)).len();
        if (far <= 0) {
            return false;
        }
        if (target < World.BODY_ID) {
            return miss < width;
        }
        Body b = world.bodies.get(target - World.BODY_ID);
        if (b.solids == null) {
            return miss < b.radius;
        }
        return miss < b.reach && strikesHull(b, from.plus(b.pos).minus(at), way, far);
    }

    /** Whether a line meets the hull of something that isn't simply a ball. far is where it passes closest to it. */
    private boolean strikesHull(Body b, V3 from, V3 way, float far) {
        for (float k = Math.max(0, far - b.reach); k < far + b.reach; k += 4) {
            if (world.collisions.hullTouch(b, from.x + way.x * k, from.y + way.y * k, from.z + way.z * k, 1.5f)
                    != null) {
                return true;
            }
        }
        return false;
    }

    // ---- Aim: the railgun ----

    /** Where a slug starts. */
    static V3 railMuzzle(Ship s) {
        return s.pos.plus(s.rot.rot(0, -.8f, -6));
    }

    /** The way a slug would leave the ship now: straight ahead, or for people a touch closer to the marked enemy. */
    V3 railWay(Ship s) {
        V3 ahead = s.rot.forward(), from = railMuzzle(s);
        if (s.bot || s.target >= World.BODY_ID || !alive(s.target)) {
            return ahead;
        }
        V3 at = world.ships.get(s.target).seenBy(s), to = at.minus(from).norm();
        if (ahead.dot(to) < .99f || meets(s.target, from, ahead, at, Secondary.RAIL_WIDTH)) {
            return ahead; // Nowhere near, or a hit already.
        }
        double off = Math.acos(ahead.dot(to)), most = Math.toRadians(Secondary.RAIL_PULL);
        V3 way = off <= most
                ? to
                : ahead.plus(to.minus(ahead).times((float) (most / off))).norm();
        return meets(s.target, from, way, at, Secondary.RAIL_WIDTH) && !hidden(s, s.target) ? way : ahead;
    }

    /** Whether a slug fired now hits. The box is green then. */
    public boolean railOnCourse(Ship s, int target) {
        V3 from = railMuzzle(s),
                way = railWay(s),
                at = target < World.BODY_ID ? world.ships.get(target).seenBy(s) : pos(target);
        float far = from.along(way, at);
        return far < Secondary.RAIL_RANGE
                && meets(target, from, way, at, Secondary.RAIL_WIDTH)
                && !blocked(s, target, from.plus(way.times(far)), ALL);
    }

    // ---- Aim: the guns' soft lock ----

    /**
     * Whether the soft lock is on: shots bend toward this target, and nothing is in the way. Missiles have no say in
     * it.
     */
    public boolean softLock(Ship s, int target) {
        if (assist(s, target) < Gun.ALL[s.loadout.gun].assist * WORTH) {
            return false;
        }
        return !hidden(s, target) && !blocked(s, target, intercept(s, target), LOOSE);
    }

    /** How strongly the gun assist would pull a shot toward a target, 0 to ASSIST. */
    public float assist(Ship s, int target) {
        if (s.bot) {
            return 0;
        }
        V3 at = intercept(s, target);
        if (at == null) {
            return 0;
        }
        V3 to = at.minus(s.pos);
        float d = to.len();
        if (d < 1 || d > Gun.ALL[s.loadout.gun].speed * Gun.ALL[s.loadout.gun].life) {
            return 0;
        }
        float off = (float) Math.toDegrees(Math.acos(V3.clamp(to.dot(s.rot.forward()) / d, -1, 1)));
        if (s.loadout.has(ShipModule.COMPUTER)) {
            off *= .7f;
        }
        return Gun.ALL[s.loadout.gun].assist
                * V3.clamp((Gun.ASSIST_FAR - off) / (Gun.ASSIST_FAR - Gun.ASSIST_NEAR), 0, 1);
    }

    /** The way a shot leaves the ship: straight ahead, or bent a little toward the enemy it nearly points at. */
    V3 assisted(Ship s, V3 from) {
        V3 f = s.rot.forward();
        if (s.bot) {
            return f;
        }
        int best = -1;
        float pull = 0;
        // The one with the box comes first.
        if (alive(s.target) && bendsTo(s.target)) {
            pull = softLock(s, s.target) ? assist(s, s.target) : 0;
            if (pull > 0) {
                best = s.target;
            }
        }
        if (best < 0) {
            for (Ship o : world.ships) {
                if (o.alive && o.active && o.team != s.team && !o.cloaked()) {
                    float k = assist(s, o.id);
                    if (k > pull && softLock(s, o.id)) {
                        pull = k;
                        best = o.id;
                    }
                }
            }
        }
        if (best < 0) {
            for (Body b : world.bodies) {
                if (b.team != s.team && b.targetable() && b.radius < 40) {
                    float k = assist(s, World.BODY_ID + b.id);
                    if (k > pull && softLock(s, World.BODY_ID + b.id)) {
                        pull = k;
                        best = World.BODY_ID + b.id;
                    }
                }
            }
        }
        if (best < 0) {
            return f;
        }
        return bent(s, from, intercept(s, best), pull);
    }

    /** Whether shots bend toward this at all. The big ones are easy enough to hit. */
    private boolean bendsTo(int target) {
        return target < World.BODY_ID || world.bodies.get(target - World.BODY_ID).radius < 40;
    }

    /** Straight ahead, bent toward a point. From the barrel, so both sides meet there. pull goes from 0 to 1. */
    private static V3 bent(Ship s, V3 from, V3 at, float pull) {
        return s.rot.forward()
                .times(1 - pull)
                .plus(at.minus(from).norm().times(pull))
                .norm();
    }
}
