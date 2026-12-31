package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Difficulty;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import java.util.ArrayList;

/** Missiles and torpedoes on their way: steering, what they run into, and the blast. */
final class Guidance {
    private final World world;

    Guidance(World world) {
        this.world = world;
    }

    /** Moves every missile along and blows up those that hit something. */
    void step() {
        ArrayList<Missile> all = world.missiles;
        for (int i = all.size() - 1; i >= 0; i--) {
            Missile m = all.get(i);
            m.life -= World.DT;
            if (!world.authoritative) {
                m.netPos.addScaled(m.vel, World.DT);
                m.pos.lerpTo(m.netPos, .25f);
                continue;
            }
            float top = (m.kind == Secondary.TORPEDO ? 200 : 300) * Flight.PACE;
            float speed = Math.min(top, m.vel.len() + 170 * Flight.PACE * World.DT);
            m.vel.set(steer(m, top).times(speed));
            V3 from = new V3(m.pos);
            m.pos.addScaled(m.vel, World.DT);
            m.netPos.set(m.pos);
            if (m.life <= 0 || hitsSolid(m) || hitsBody(m, from) || hitsShip(m, from)) {
                blast(m);
                // The last one takes its place, which is quicker than moving them all up.
                all.set(i, all.get(all.size() - 1));
                all.remove(all.size() - 1);
            }
        }
    }

    /** The way it flies next. top is the fastest it gets. */
    private V3 steer(Missile m, float top) {
        V3 dir = m.vel.norm();
        if (m.target < 0) {
            return dir;
        }
        Ship prey = m.target < World.BODY_ID ? world.ships.get(m.target) : null;
        if (!world.targeting.alive(m.target) || prey != null && prey.cloaked()) {
            m.target = -1;
            return dir;
        }
        V3 at = world.targeting.pos(m.target), vel = world.targeting.vel(m.target), want;
        float turn, most;
        if (prey != null && prey.human && m.owner >= 0 && world.ships.get(m.owner).bot) {
            // It steers well but turns only so fast, and hardly at all once it is close. So flying straight is no way
            // out, whichever side it comes from, and out-turning it is.
            int skill = world.skill(world.ships.get(m.owner));
            boolean close = at.dist(m.pos) <= Difficulty.CHASE_CLOSE;
            most = (close ? Difficulty.ALL[skill].chase : Difficulty.CHASE_FAR) * World.DT;
            turn = 1;
            want = Targeting.lead(m.pos, top, at, vel);
            // Flown past: a person who out-turns one is rid of it.
            if (dir.dot(at.minus(m.pos).norm()) < 0) {
                m.target = -1;
                m.life = Math.min(m.life, 1.2f);
            }
        } else {
            most = 9;
            turn = (m.kind == Secondary.ANTIMATTER ? 1.15f : 1.7f) * Flight.PACE * World.DT;
            want = at.plus(vel.times(Math.min(at.dist(m.pos) / top, 2)))
                    .minus(m.pos)
                    .norm();
        }
        float angle = (float) Math.acos(V3.clamp(want.dot(dir), -1, 1));
        float part = Math.min(Math.min(1, turn * 3), angle < 1e-4f ? 1 : most / angle);
        return dir.plus(want.minus(dir).times(part)).norm();
    }

    /** Rocks, the ground and the edge of the zone. */
    private boolean hitsSolid(Missile m) {
        for (int i = 0; i < world.rocks.size(); i++) {
            Rock r = world.rocks.get(i);
            if (r.kind == 1
                    ? world.collisions.yardTouch(r, m.pos, 2) != null
                    : m.pos.dist2(r.pos) < r.radius * r.radius) {
                return true;
            }
        }
        return world.env.ground && m.pos.y < world.height(m.pos.x, m.pos.z) || world.collisions.outside(m.pos);
    }

    /** Whether it hit a station or a big ship on the way from its last place. That does the damage too. */
    private boolean hitsBody(Missile m, V3 from) {
        for (int i = 0; i < world.bodies.size(); i++) {
            Body b = world.bodies.get(i);
            if (!b.alive || b.team == m.team && b.kind != Body.HULL) {
                continue;
            }
            if (b.kind == Body.CAPITAL) { // Its hull shrugs it off. Its parts are bodies of their own.
                if (world.collisions.hullTouch(b, m.pos, 2) != null) {
                    return true;
                }
            } else if (b.solids != null
                    ? world.collisions.strikes(b, from, m.pos)
                    : V3.segDist2(from, m.pos, b.pos) < (b.radius + 2) * (b.radius + 2)) {
                world.damage.hurtBody(b, m.dmg * Secondary.ALL[m.kind].siege, m.owner);
                return true;
            }
        }
        return false;
    }

    /** The same for fighters. */
    private boolean hitsShip(Missile m, V3 from) {
        for (int i = 0; i < world.ships.size(); i++) {
            Ship s = world.ships.get(i);
            if (!s.alive || s.team == m.team || V3.segDist2(from, m.pos, s.pos) >= 100) {
                continue;
            }
            world.emit(Event.HIT, Event.HIT_MISSILE, s.id, m.pos.x, m.pos.y, m.pos.z, m.owner, 0, 0);
            world.damage.hurt(s, world.damage.scale(m.dmg, m.owner, s), m.owner, true);
            m.struck = s.id;
            if (m.owner >= 0 && m.owner < world.ships.size() && world.state == World.RUNNING) {
                world.ships.get(m.owner).missileHits++;
            }
            return true;
        }
        return false;
    }

    /** It goes off, and the bigger ones hurt everyone around. The one it hit has had its share. */
    private void blast(Missile m) {
        int size = m.blast > 0 ? (int) (m.blast * 1.4f) : 18;
        world.emit(Event.BOOM, -1, size, m.pos.x, m.pos.y, m.pos.z, 0, 0, 0);
        if (m.blast <= 0) {
            return;
        }
        for (Ship s : world.ships) {
            if (s.alive && s.team != m.team && s.id != m.struck && s.pos.dist(m.pos) < m.blast) {
                world.damage.hurt(s, world.damage.scale(m.dmg * .6f, m.owner, s), m.owner, true);
            }
        }
        for (Body b : world.bodies) {
            float reach = m.blast * 1.4f + b.radius;
            if (b.alive && b.kind != Body.CAPITAL && b.team != m.team && b.pos.dist(m.pos) < reach) {
                world.damage.hurtBody(b, m.dmg * .5f * Secondary.ALL[m.kind].siege, m.owner);
            }
        }
    }
}
