package io.github.lionblaze55.cobaltwing.core;

/** Guns and their heat, bolts, missiles and torpedoes. */
public final class Weapons {
    /** How long an early press of the missile or roll button is remembered, in seconds. */
    private static final float ASK = .25f;

    private final World world;
    public int nextMissileId = 1;
    private final V3 boltFrom = new V3();

    Weapons(World world) {
        this.world = world;
    }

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
        if (in.held(Input.FIRE) && s.gunCd <= 0 && s.ventT <= 0) {
            fireGun(s);
        }
        // A press a moment too early, just before the lock closes or a roll comes back, is remembered and carried out.
        in.missileAsk = in.pressed(Input.MISSILE) ? 0 : in.missileAsk + dt;
        in.evadeAsk = in.pressed(Input.ROLL) ? 0 : in.evadeAsk + dt;
        if (in.missileAsk < ASK || (s.bot && in.held(Input.MISSILE))) {
            if (fireSecondary(s)) {
                in.missileAsk = 9;
            }
        }
        if (in.pressed(Input.ORDER)) {
            world.orders.give(s);
        }
        if (s.ammo < s.st.ammo) {
            s.reload += dt;
            if (s.reload >= reloadTime(s)) {
                s.ammo++;
                s.reload = 0;
            }
        } else {
            s.reload = 0;
        }
        if (in.evadeAsk < ASK && s.evades > 0 && s.evadeCd <= 0) {
            in.evadeAsk = 9;
            // A barrel roll toward the side being steered to. It shakes off missiles and anyone locking on.
            s.evades--;
            s.evadeCd = 1.1f;
            s.rollT = World.ROLL_TIME;
            s.rollDir = in.roll > .15f ? 1 : in.roll < -.15f ? -1 : -s.rollDir;
            world.emit(Event.FLARE, s.id, s.rollDir > 0 ? 1 : 0, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
            for (Missile m : world.missiles) {
                if (m.target == s.id) {
                    m.target = -1;
                }
            }
            for (Ship o : world.ships) {
                if (o.target == s.id) {
                    o.lockT = 0;
                }
            }
            world.targeting.calm(s, 1);
        }
        if (s.evades < s.st.evades) {
            s.evadeRegen += dt;
            if (s.evadeRegen >= s.st.evadeRegen) {
                s.evades++;
                s.evadeRegen = 0;
            }
        } else {
            s.evadeRegen = 0;
        }
        if (s.streakT > 0) {
            s.streakT -= dt;
            if (s.streakT <= 0) {
                s.streak = 0;
            }
        }
        if (in.pressed(Input.CLOAK) && s.st.cloak && s.cloakCd <= 0) {
            s.cloakT = 6;
            s.cloakCd = 20;
        }
        if (in.pressed(Input.BATTERY) && s.batteries > 0 && s.shield < s.st.shield) {
            s.batteries--;
            s.shield = s.st.shield;
        }
        if (world.cfg.mode == World.MODE_CTF) {
            world.flags.ship(s);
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

    /** Seconds this ship needs to put one missile back on its racks. */
    public float reloadTime(Ship s) {
        return Secondary.ALL[s.loadout.secondary].reload * (world.cfg.twist == Daily.MISSILES ? .2f : 1);
    }

    private void fireGun(Ship s) {
        int g = s.loadout.gun;
        int mounts = ShipClass.ALL[s.loadout.ship].guns;
        // Four mounts fire twice as fast as two.
        s.gunCd = 1f / (Gun.ALL[g].rate * Math.max(1, mounts / 2f) * s.st.gunRate);
        s.heat += s.gunCd / Gun.ALL[g].heat;
        s.coolT = Gun.COOL_WAIT;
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
        int n = g == Gun.SCATTER ? 3 : 1;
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

    /** Spawns a bolt and tells the network and the renderer about it. */
    public void shoot(V3 p, V3 v, float dmg, float life, int team, int owner, int kind) {
        addBolt(p, v, dmg, life, team, owner, kind);
        Event e = world.emit(Event.SHOT, owner, kind, p.x, p.y, p.z, v.x, v.y, v.z);
        e.b = kind | (team << 4);
    }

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

    private boolean fireSecondary(Ship s) {
        if (s.ammo <= 0 || s.missileCd > 0) {
            return false;
        }
        int k = s.loadout.secondary;
        if (k != Secondary.TORPEDO && (s.lockT < 1 || s.target < 0)) {
            return false;
        }
        s.ammo--;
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

    void stepBolts() {
        for (int i = world.bolts.size() - 1; i >= 0; i--) {
            Bolt b = world.bolts.get(i);
            boltFrom.set(b.pos);
            b.pos.addScaled(b.vel, World.DT);
            b.life -= World.DT;
            boolean dead = b.life <= 0;
            if (!dead) {
                dead = boltHits(b, boltFrom);
            }
            if (dead) {
                int last = world.bolts.size() - 1;
                world.bolts.set(i, world.bolts.get(last));
                world.bolts.remove(last);
            }
        }
    }

    private boolean boltHits(Bolt b, V3 from) {
        for (int i = 0; i < world.rocks.size(); i++) {
            Rock r = world.rocks.get(i);
            if (r.kind == 1
                    ? world.collisions.yardTouch(r, b.pos, 1.5f) != null
                    : b.pos.dist2(r.pos) < r.radius * r.radius) {
                if (world.authoritative) {
                    world.emit(Event.HIT, Event.HIT_SOLID, 0, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0);
                }
                return true;
            }
        }
        if (world.env.ground && b.pos.y < world.height(b.pos.x, b.pos.z)) {
            return true;
        }
        if (world.collisions.outside(b.pos)) {
            if (world.authoritative) {
                world.emit(Event.HIT, Event.HIT_SOLID, 0, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0);
            }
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
                    world.emit(
                            Event.HIT,
                            o.guarded ? Event.HIT_SOLID : Event.HIT_BODY,
                            0,
                            b.pos.x,
                            b.pos.y,
                            b.pos.z,
                            b.owner,
                            0,
                            0);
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
                if (world.authoritative) {
                    world.emit(Event.HIT, Event.HIT_SOLID, 0, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0);
                }
                return true;
            }
        }
        // Clients get ship hits from the host.
        if (!world.authoritative) {
            return false;
        }
        // Generous hit sphere: touch aiming is coarse. More so for people than for the computer.
        float
                reach =
                        World.SHIP_RADIUS
                                + (b.owner >= 0 && b.owner < world.ships.size() && world.ships.get(b.owner).human
                                        ? 5
                                        : 3),
                r2 = reach * reach;
        for (int i = 0; i < world.ships.size(); i++) {
            Ship s = world.ships.get(i);
            if (!s.alive || s.team == b.team) {
                continue;
            }
            if (V3.segDist2(from, b.pos, s.pos) < r2) {
                world.damage.landed(b.owner);
                // vx carries who fired, for hit markers.
                world.emit(Event.HIT, Event.HIT_SHIP, s.id, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0);
                world.damage.hurt(s, world.damage.scale(b.dmg, b.owner, s), b.owner, false);
                return true;
            }
        }
        return false;
    }

    void stepMissiles() {
        for (int i = world.missiles.size() - 1; i >= 0; i--) {
            Missile m = world.missiles.get(i);
            m.life -= World.DT;
            boolean torp = m.kind == Secondary.TORPEDO;
            float maxSp = (torp ? 230 : 300) * Flight.PACE;
            if (!world.authoritative) {
                m.netPos.addScaled(m.vel, World.DT);
                m.pos.lerpTo(m.netPos, .25f);
                continue;
            }
            V3 dir = m.vel.norm();
            if (m.target >= 0
                    && world.targeting.alive(m.target)
                    && !(m.target < World.BODY_ID && world.ships.get(m.target).cloaked())) {
                V3 tp = world.targeting.pos(m.target), tv = world.targeting.vel(m.target);
                float tti = tp.dist(m.pos) / maxSp;
                V3 want = tp.plus(tv.times(Math.min(tti, 2))).minus(m.pos).norm();
                float turn = (m.kind == Secondary.ANTIMATTER ? 1.15f : 1.7f) * Flight.PACE * World.DT, most = 9;
                if (m.target < World.BODY_ID
                        && world.ships.get(m.target).human
                        && m.owner >= 0
                        && world.ships.get(m.owner).bot) {
                    // It steers well but turns only so fast, and hardly at all once it is close. So flying straight is
                    // no
                    // way out, whichever side it comes from, and out-turning it is.
                    most = (tp.dist(m.pos) > Difficulty.CHASE_CLOSE
                                    ? Difficulty.CHASE_FAR
                                    : Difficulty.ALL[world.skill(world.ships.get(m.owner))].chase)
                            * World.DT;
                    turn = 1;
                    want = Targeting.lead(m.pos, maxSp, tp, tv);
                    // Flown past: a person who out-turns one is rid of it.
                    if (dir.dot(tp.minus(m.pos).norm()) < 0) {
                        m.target = -1;
                        m.life = Math.min(m.life, 1.2f);
                    }
                }
                float angle = (float) Math.acos(V3.clamp(want.dot(dir), -1, 1));
                dir = dir.plus(want.minus(dir).times(Math.min(Math.min(1, turn * 3), angle < 1e-4f ? 1 : most / angle)))
                        .norm();
            } else if (m.target >= 0) {
                m.target = -1;
            }
            float sp = Math.min(maxSp, m.vel.len() + 170 * Flight.PACE * World.DT);
            m.vel.set(dir.times(sp));
            V3 from = new V3(m.pos);
            m.pos.addScaled(m.vel, World.DT);
            m.netPos.set(m.pos);
            boolean boom = m.life <= 0;
            for (int r = 0; r < world.rocks.size() && !boom; r++) {
                Rock k = world.rocks.get(r);
                if (k.kind == 1
                        ? world.collisions.yardTouch(k, m.pos, 2) != null
                        : m.pos.dist2(k.pos) < k.radius * k.radius) {
                    boom = true;
                }
            }
            if (world.env.ground && m.pos.y < world.height(m.pos.x, m.pos.z) || world.collisions.outside(m.pos)) {
                boom = true;
            }
            for (int b = 0; b < world.bodies.size() && !boom; b++) {
                Body o = world.bodies.get(b);
                if (o.kind == Body.CAPITAL) {
                    if (o.alive && o.team != m.team && world.collisions.hullTouch(o, m.pos, 2) != null) {
                        boom = true;
                    }
                    continue;
                }
                if (o.alive
                        && (o.solids != null
                                ? world.collisions.strikes(o, from, m.pos)
                                : V3.segDist2(from, m.pos, o.pos) < (o.radius + 2) * (o.radius + 2))
                        && (o.team != m.team || o.kind == Body.HULL)) {
                    world.damage.hurtBody(o, m.dmg, m.owner);
                    boom = true;
                }
            }
            for (int s = 0; s < world.ships.size() && !boom; s++) {
                Ship o = world.ships.get(s);
                if (o.alive && o.team != m.team && V3.segDist2(from, m.pos, o.pos) < 100) {
                    world.emit(Event.HIT, Event.HIT_MISSILE, o.id, m.pos.x, m.pos.y, m.pos.z, m.owner, 0, 0);
                    world.damage.hurt(o, world.damage.scale(m.dmg, m.owner, o), m.owner, false);
                    boom = true;
                }
            }
            if (boom) {
                world.emit(
                        Event.BOOM, -1, m.blast > 0 ? (int) (m.blast * 1.4f) : 18, m.pos.x, m.pos.y, m.pos.z, 0, 0, 0);
                if (m.blast > 0) {
                    for (Ship o : world.ships) {
                        if (o.alive && o.team != m.team && o.pos.dist(m.pos) < m.blast) {
                            world.damage.hurt(o, world.damage.scale(m.dmg * .6f, m.owner, o), m.owner, true);
                        }
                    }
                    for (Body o : world.bodies) {
                        if (o.alive
                                && o.kind != Body.CAPITAL
                                && o.team != m.team
                                && o.pos.dist(m.pos) < m.blast + o.radius) {
                            world.damage.hurtBody(o, m.dmg * .5f, m.owner);
                        }
                    }
                }
                int last = world.missiles.size() - 1;
                world.missiles.set(i, world.missiles.get(last));
                world.missiles.remove(last);
            }
        }
    }
}
