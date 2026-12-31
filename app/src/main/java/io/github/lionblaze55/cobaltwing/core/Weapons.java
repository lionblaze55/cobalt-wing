package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;

/** Guns and their heat, bolts and what they hit, and launching what hangs on the pylons. */
public final class Weapons {
    /** How long an early press of the missile or roll button is remembered, in seconds. */
    private static final float ASK = .25f;
    /** How much of a full shield one shield battery gives back. */
    private static final float CELL = .65f;
    /** Seconds a cloak lasts, and from switching it on until it can be used again. Shooting ends it early. */
    private static final float CLOAK_FOR = 4, CLOAK_AGAIN = 30;

    private final World world;
    public int nextMissileId = 1;
    private final V3 boltFrom = new V3();

    Weapons(World world) {
        this.world = world;
    }

    // ---- One step ----

    /** Everything a living ship does besides flying, once every step. Only the host runs this. */
    void step(Ship s, float dt) {
        s.gunCd -= dt;
        s.missileCd -= dt;
        s.evadeCd -= dt;
        s.regenDelay -= dt;
        s.cloakT -= dt;
        s.cloakCd -= dt;
        if (s.regenDelay <= 0 && s.shield < s.st.shield) {
            s.shield = Math.min(s.st.shield, s.shield + s.st.regen * dt);
        }
        if (s.human) {
            world.targeting.watchHunter(s, dt);
        }
        world.targeting.updateLock(s, dt);
        Input in = s.in;
        heat(s, dt);
        charge(s, dt);
        if (in.held(Input.FIRE) && s.gunCd <= 0 && s.ventT <= 0 && s.charge <= 0) {
            fireGun(s);
        }
        // A press a moment too early, just before the lock closes or a roll comes back, is remembered and carried out.
        in.missileAsk = in.pressed(Input.MISSILE) ? 0 : in.missileAsk + dt;
        in.evadeAsk = in.pressed(Input.ROLL) ? 0 : in.evadeAsk + dt;
        if ((in.missileAsk < ASK || s.bot && in.held(Input.MISSILE)) && fireSecondary(s)) {
            in.missileAsk = 9;
        }
        if (in.pressed(Input.ORDER)) {
            world.orders.give(s);
        }
        reload(s, dt);
        if (in.evadeAsk < ASK && s.evades > 0 && s.evadeCd <= 0) {
            in.evadeAsk = 9;
            barrelRoll(s);
        }
        regainRolls(s, dt);
        if (s.streakT > 0) {
            s.streakT -= dt;
            if (s.streakT <= 0) {
                s.streak = 0;
            }
        }
        useModules(s);
        if (world.cfg.mode == World.MODE_CTF) {
            world.flags.ship(s);
        }
    }

    /** Missiles that were used come back one at a time. */
    private void reload(Ship s, float dt) {
        if (s.ammo >= s.st.ammo) {
            s.reload = 0;
            return;
        }
        s.reload += dt;
        if (s.reload >= reloadTime(s)) {
            s.ammo++;
            s.reload = 0;
        }
    }

    /** Seconds this ship needs to put one missile back on its racks. */
    public float reloadTime(Ship s) {
        return Secondary.ALL[s.loadout.secondary].reload * (world.cfg.twist == Daily.MISSILES ? .2f : 1);
    }

    /** A barrel roll toward the side being steered to. It shakes off missiles and anyone locking on. */
    private void barrelRoll(Ship s) {
        s.evades--;
        s.rolls++;
        s.evadeCd = 1.1f;
        s.rollT = World.ROLL_TIME;
        if (Math.abs(s.in.roll) > .15f) {
            s.rollDir = s.in.roll > 0 ? 1 : -1;
        } else {
            s.rollDir = -s.rollDir; // Flying straight, they take turns.
        }
        world.emit(Event.FLARE, s.id, s.rollDir > 0 ? 1 : 0, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
        for (Missile m : world.missiles) {
            if (m.target == s.id) {
                m.target = -1;
                s.shaken++;
            }
        }
        for (Ship o : world.ships) {
            if (o.target == s.id) {
                o.lockT = 0;
            }
        }
        world.targeting.calm(s, 1);
    }

    /** Rolls come back one at a time too. */
    private void regainRolls(Ship s, float dt) {
        if (s.evades >= s.st.evades) {
            s.evadeRegen = 0;
            return;
        }
        s.evadeRegen += dt;
        if (s.evadeRegen >= s.st.evadeRegen) {
            s.evades++;
            s.evadeRegen = 0;
        }
    }

    /** The cloak and the spare shield battery, on their buttons. */
    private void useModules(Ship s) {
        if (s.in.pressed(Input.CLOAK) && s.st.cloak && s.cloakCd <= 0) {
            s.cloakT = CLOAK_FOR;
            s.cloakCd = CLOAK_AGAIN;
        }
        if (s.in.pressed(Input.BATTERY) && s.batteries > 0 && s.shield < s.st.shield) {
            s.batteries--;
            s.shield = Math.min(s.st.shield, s.shield + s.st.shield * CELL);
        }
    }

    // ---- Guns ----

    /** One pull of the trigger: heat, the next barrel in turn, and its bolts. */
    private void fireGun(Ship s) {
        s.cloakT = 0; // Shooting gives you away.
        int g = s.loadout.gun;
        int mounts = ShipClass.ALL[s.loadout.ship].guns;
        // Four mounts fire twice as fast as two.
        s.gunCd = 1f / (Gun.ALL[g].rate * Math.max(1, mounts / 2f) * s.st.gunRate);
        s.heat += s.gunCd / Gun.ALL[g].heat;
        // Steady fire never cools, however slow the gun.
        s.coolT = Math.max(Gun.COOL_WAIT, s.gunCd + .05f);
        if (s.heat > .999f) {
            s.heat = 1;
            s.ventT = Gun.ALL[g].vent;
        }
        s.side = (s.side + 1) % Math.max(1, mounts);
        float[][] ends = ShipClass.ALL[s.loadout.ship].muzzles;
        float[] end = ends[s.side % ends.length];
        V3 p = s.pos.plus(s.rot.rot(end[0], end[1], end[2]));
        V3 f = world.targeting.assisted(s, p);
        float sp = Gun.ALL[g].speed;
        int n = Gun.ALL[g].bolts;
        for (int i = 0; i < n; i++) {
            V3 dir = f;
            if (n > 1) {
                dir = f.plus(s.rot.rot((i - 1) * .022f, (world.rng.nextFloat() - .5f) * .02f, 0))
                        .norm();
            }
            V3 v = dir.times(sp).plus(s.vel);
            shoot(p, v, Gun.ALL[g].damage * s.st.gunDamage, Gun.ALL[g].life, s.team, s.id, g);
            if (world.state == World.RUNNING) {
                s.shots++;
            }
        }
    }

    /** Guns cool when they rest. Cooked off ones sit out their time, unless their pilot hits the reset. */
    private void heat(Ship s, float dt) {
        int g = s.loadout.gun;
        if (s.ventT > 0) {
            s.ventT -= dt;
            // The pilot's own phone times the tap, so that a slow connection can't spoil it.
            if (s.in.pressed(Input.RESET) && Gun.ALL[g].vent - s.ventT > .25f) {
                s.ventT = 0;
            }
            if (s.ventT <= 0) {
                s.ventT = 0;
                s.heat = 0;
            }
            return;
        }
        s.coolT -= dt;
        if (s.coolT <= 0) {
            s.heat = Math.max(0, s.heat - dt / Gun.ALL[g].cool);
        }
    }

    /** Seconds since a ship's guns cooked off. */
    public static float ventAge(Ship s) {
        return Gun.ALL[s.loadout.gun].vent - s.ventT;
    }

    /** Whether a tap right now would reset them. */
    public static boolean canReset(Ship s) {
        int g = s.loadout.gun;
        float t = ventAge(s) - Gun.ALL[g].resetAt;
        return s.ventT > 0 && t >= 0 && t <= Gun.ALL[g].resetFor + Gun.RESET_LATE;
    }

    /** Spawns a bolt and tells the network and the renderer about it. */
    public void shoot(V3 p, V3 v, float dmg, float life, int team, int owner, int kind) {
        addBolt(p, v, dmg, life, team, owner, kind);
        Event e = world.emit(Event.SHOT, owner, kind, p.x, p.y, p.z, v.x, v.y, v.z);
        e.b = kind | (team << 4);
    }

    /** The same without telling anyone. Clients use it for the shots they hear about. */
    void addBolt(V3 p, V3 v, float dmg, float life, int team, int owner, int kind) {
        Bolt b = new Bolt();
        b.pos.set(p);
        b.vel.set(v);
        b.dmg = dmg;
        b.life = life;
        b.team = team;
        b.owner = owner;
        b.kind = kind;
        world.bolts.add(b);
    }

    // ---- Bolts on their way ----

    /** Moves every bolt along and takes away those that hit something or ran out. */
    void stepBolts() {
        for (int i = world.bolts.size() - 1; i >= 0; i--) {
            Bolt b = world.bolts.get(i);
            b.life -= World.DT;
            boolean dead = b.life <= 0;
            // The fastest ones take more than one step, so that they can't skip over a rock.
            int steps = Math.max(1, Math.round(b.vel.len() * World.DT / 14));
            for (int k = 0; k < steps && !dead; k++) {
                boltFrom.set(b.pos);
                b.pos.addScaled(b.vel, World.DT / steps);
                dead = stopped(b, boltFrom) || hitsShip(b, boltFrom);
            }
            if (dead) {
                int last = world.bolts.size() - 1;
                world.bolts.set(i, world.bolts.get(last));
                world.bolts.remove(last);
            }
        }
    }

    /** Whether a shot has come to something solid on its last step. It does its damage there. */
    private boolean stopped(Bolt b, V3 from) {
        for (int i = 0; i < world.rocks.size(); i++) {
            Rock r = world.rocks.get(i);
            if (r.kind == 1
                    ? world.collisions.yardTouch(r, b.pos, 1.5f) != null
                    : b.pos.dist2(r.pos) < r.radius * r.radius) {
                spark(b, Event.HIT_SOLID);
                return true;
            }
        }
        if (world.env.ground && b.pos.y < world.height(b.pos.x, b.pos.z)) {
            return true;
        }
        if (world.collisions.outside(b.pos)) {
            spark(b, Event.HIT_SOLID);
            return true;
        }
        for (int i = 0; i < world.bodies.size(); i++) {
            Body o = world.bodies.get(i);
            if (!o.alive || o.kind == Body.CAPITAL || (o.team == b.team && o.kind != Body.HULL)) {
                continue;
            }
            if (o.solids != null
                    ? world.collisions.strikes(o, from, b.pos)
                    : V3.segDist2(from, b.pos, o.pos) < o.radius * o.radius) {
                if (world.authoritative) {
                    if (!o.guarded) {
                        world.damage.landed(b.owner);
                    }
                    spark(b, o.guarded ? Event.HIT_SOLID : Event.HIT_BODY);
                    world.damage.hurtBody(o, b.dmg, b.owner);
                }
                return true;
            }
        }
        for (int i = 0; i < world.bodies.size(); i++) {
            Body h = world.bodies.get(i);
            if (h.kind != Body.CAPITAL || !h.alive || h.team == b.team) {
                continue;
            }
            if (world.collisions.strikes(h, from, b.pos)) {
                spark(b, Event.HIT_SOLID);
                return true;
            }
        }
        return false;
    }

    /** Shows where a bolt hit. */
    private void spark(Bolt b, int kind) {
        if (world.authoritative) {
            world.emit(Event.HIT, kind, 0, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0);
        }
    }

    private boolean hitsShip(Bolt b, V3 from) {
        // Clients get ship hits from the host.
        if (!world.authoritative) {
            return false;
        }
        Ship by = b.owner >= 0 && b.owner < world.ships.size() ? world.ships.get(b.owner) : null;
        // Generous hit sphere: touch aiming is coarse. More so for people than for the computer.
        float reach = World.SHIP_RADIUS + (by != null && by.human ? Gun.ALL[b.kind].margin : 3), r2 = reach * reach;
        for (int i = 0; i < world.ships.size(); i++) {
            Ship s = world.ships.get(i);
            if (!s.alive || s.team == b.team) {
                continue;
            }
            if (V3.segDist2(from, b.pos, s.seenBy(by)) < r2) {
                world.damage.landed(b.owner);
                if (b.owner >= 0 && b.owner < world.ships.size()) {
                    farthest(world.ships.get(b.owner), s);
                }
                // vx carries who fired, for hit markers.
                world.emit(Event.HIT, Event.HIT_SHIP, s.id, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0);
                world.damage.hurt(s, world.damage.scale(b.dmg, b.owner, s), b.owner, false);
                return true;
            }
        }
        return false;
    }

    // ---- Missiles and torpedoes ----

    /** Fires a missile or a torpedo if there is one, and a lock if it needs that. Says whether it did. */
    private boolean fireSecondary(Ship s) {
        int k = s.loadout.secondary;
        if (s.ammo <= 0 || s.missileCd > 0 || k == Secondary.RAIL) {
            return false;
        }
        if (k != Secondary.TORPEDO && (s.lockT < 1 || s.target < 0)) {
            return false;
        }
        s.ammo--;
        s.cloakT = 0;
        s.missileCd = k == Secondary.MISSILE ? .55f : 1.4f;
        s.lockT = 0;
        s.lockHeld = 0;
        if (s.bot && s.target >= 0 && s.target < World.BODY_ID && world.ships.get(s.target).human) {
            world.targeting.calm(world.ships.get(s.target), 1);
        }
        launch(s, k, 0);
        // The second one of a pair is free.
        if (s.st.twin) {
            launch(s, k, 3);
        }
        return true;
    }

    /** Drops one off a pylon. side moves it over, for the second of a pair. */
    private void launch(Ship s, int k, float side) {
        Missile m = new Missile();
        m.id = nextMissileId++;
        m.owner = s.id;
        m.team = s.team;
        m.kind = k;
        m.target = k == Secondary.TORPEDO ? -1 : s.target;
        m.pos.set(s.pos.plus(s.rot.rot(side, -2, -5)));
        m.netPos.set(m.pos);
        m.vel.set(s.vel.plus(s.rot.forward().times(k == Secondary.TORPEDO ? 60 : 40)));
        m.life = k == Secondary.TORPEDO ? 9 : 7;
        m.dmg = Secondary.ALL[k].damage;
        m.blast = Secondary.ALL[k].blast;
        world.missiles.add(m);
        world.emit(Event.LAUNCH, s.id, k, m.pos.x, m.pos.y, m.pos.z, 0, 0, 0);
    }

    // ---- The railgun ----

    /**
     * The railgun charges while the button is down, and the guns rest. Letting go fires, or gives up if it is too early,
     * which costs nothing. A client runs this for its own ship too, so that the gauge follows the thumb.
     */
    public void charge(Ship s, float dt) {
        if (s.loadout.secondary != Secondary.RAIL) {
            return;
        }
        if (s.in.held(Input.MISSILE) && s.ammo > 0 && s.missileCd <= 0) {
            s.charge += dt;
        } else if (s.charge > 0) {
            if (s.remote) {
                // Within reason
                s.charge = Math.abs(s.in.released - s.charge) < .5f ? s.in.released : 0;
            }
            if (s.charge >= Secondary.CHARGE) {
                s.missileCd = 1;
                if (world.authoritative) {
                    s.ammo--;
                    s.cloakT = 0;
                    fireRail(s, isPerfect(s));
                }
            }
            s.charge = 0;
        }
    }

    /** Whether letting go right now would be a perfect shot. */
    public static boolean isPerfect(Ship s) {
        float late = s.charge - Secondary.CHARGE;
        return late >= 0 && late <= Secondary.PERFECT_FOR + Gun.RESET_LATE;
    }

    /** It arrives the moment it is fired, and goes through every ship on the way to the first solid thing. */
    private void fireRail(Ship s, boolean perfect) {
        float dmg = Secondary.ALL[Secondary.RAIL].damage * (perfect ? Secondary.PERFECT : 1) * (s.st.twin ? 1.5f : 1);
        V3 from = Targeting.railMuzzle(s), way = world.targeting.railWay(s);
        Bolt slug = new Bolt();
        slug.pos.set(from);
        slug.dmg = dmg;
        slug.team = s.team;
        slug.owner = s.id;
        V3 was = new V3();
        for (float d = 0; d < Secondary.RAIL_RANGE; d += 8) {
            was.set(slug.pos);
            slug.pos.addScaled(way, 8);
            if (stopped(slug, was)) {
                break;
            }
        }
        V3 to = slug.pos.minus(from);
        world.emit(Event.RAIL, s.id, perfect ? 1 : 0, from.x, from.y, from.z, to.x, to.y, to.z);
        if (world.state == World.RUNNING) {
            s.rails++;
        }
        boolean hit = false;
        for (Ship o : world.ships) {
            if (o.alive
                    && o.active
                    && o.team != s.team
                    && V3.segDist2(from, slug.pos, o.seenBy(s)) < Secondary.RAIL_WIDTH * Secondary.RAIL_WIDTH) {
                hit = true;
                farthest(s, o);
                world.emit(Event.HIT, Event.HIT_MISSILE, o.id, o.pos.x, o.pos.y, o.pos.z, s.id, 0, 0);
                world.damage.hurt(o, world.damage.scale(dmg, s.id, o), s.id, false);
            }
        }
        if (hit && world.state == World.RUNNING) {
            s.railHits++;
        }
    }

    /** Keeps the longest railgun hit for the table after the match. */
    private void farthest(Ship by, Ship hit) {
        if (world.state == World.RUNNING) {
            by.farthest = Math.max(by.farthest, by.pos.dist(hit.pos));
        }
    }
}
