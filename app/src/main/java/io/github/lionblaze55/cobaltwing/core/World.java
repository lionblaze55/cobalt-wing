package io.github.lionblaze55.cobaltwing.core;

import java.util.ArrayList;
import java.util.Random;

import io.github.lionblaze55.cobaltwing.core.Data.Env;
import io.github.lionblaze55.cobaltwing.core.Data.Loadout;
import io.github.lionblaze55.cobaltwing.core.Data.Mission;
import io.github.lionblaze55.cobaltwing.core.Data.Stats;

/**
 * The whole simulation. A host (or a solo game) runs it with authoritative=true. Network clients run the
 * same class with authoritative=false: no damage or AI, only motion, visuals and data from snapshots.
 */
public final class World {
    public static final int MODE_CAMPAIGN = 0, MODE_SURVIVAL = 1, MODE_TDM = 2, MODE_CTF = 3;
    public static final String[] MODE_NAMES = {"CAMPAIGN", "CO-OP SURVIVAL", "TEAM DEATHMATCH", "CAPTURE THE FLAG"};
    public static final float DT = 1f / 60f, SHIP_RADIUS = 6f;
    public static final int BTN_FIRE = 1, BTN_MISSILE = 2, BTN_EVADE = 4, BTN_BOOST = 8, BTN_CLOAK = 16, BTN_BATTERY = 32;
    public static final int RUNNING = 0, TEAM0_WON = 1, TEAM1_WON = 2;
    public static final int BODY_ID = 1000;
    /** Lock cone half-angle. StarPagga locks anything inside its big reticle ring, about a quarter of the screen height in radius. */
    public static final float LOCK_CONE_DEG = 15.5f;
    /** How long a barrel roll takes, and the names aces fly under. */
    public static final float ROLL_TIME = .55f;
    public static final String[] ACES = {"BANE", "HAVOC", "CINDER", "ARGUS", "JINX", "DUSK", "FLINT", "KNAVE"};
    public static final float LOCK_CONE = (float) Math.cos(Math.toRadians(LOCK_CONE_DEG));

    // ---- Entities -------------------------------------------------------------------------
    public static final class Input {
        public float pitch, roll, throttle = 0.7f;
        public int buttons, prev;
        public boolean pressed(int b) { return (buttons & b) != 0 && (prev & b) == 0; }
        public boolean held(int b) { return (buttons & b) != 0; }
    }

    public static final class Slot {
        public String name; public int team; public Loadout loadout; public boolean bot;
        public Slot(String n, int t, Loadout l, boolean b) { name = n; team = t; loadout = l; bot = b; }
    }

    public static final class Ship {
        public int id, team; public String name; public Loadout loadout; public Stats st; public boolean bot, human;
        public final V3 pos = new V3(), vel = new V3(); public final Quat rot = new Quat();
        public final V3 netPos = new V3(), netVel = new V3(); public final Quat netRot = new Quat();
        public float yaw, pitch, bank, speed, throttle = 0.7f, hull, shield;
        public float gunCd, missileCd, evadeCd, regenDelay, cloakT, cloakCd, fuel = 1, hitFlash, respawnT, boundaryT;
        public int ammo, evades, batteries, target = -1, kills, deaths, lives = -1, side;
        public float lockT; public boolean alive, active, boosting, ace;
        public float rollT, rollDir = 1, evadeRegen, streakT; public int streak;
        public final Input in = new Input();
        // Bot brain state
        public float thinkT, aim = 1, dodgeT, dodgeX, dodgeY, extendT, jinkT, jinkX, jinkY, breakT, chasedT; public int goal = -1;
        public final V3 extendDir = new V3(), breakDir = new V3();
        /** The name shown to players. Aces get one of their own. */
        public String label() { return ace ? "ACE " + ACES[id % ACES.length] : name; }
        public boolean cloaked() { return cloakT > 0; }
        public void setLoadout(Loadout l) { loadout = l; st = new Stats(l); }
        public boolean loadout_fighter() { return loadout.fighter; }
    }

    public static final class Bolt { public final V3 pos = new V3(), vel = new V3(); public float life, dmg; public int team, owner, kind; }

    public static final class Missile {
        public int id, target, owner, team, kind; public final V3 pos = new V3(), vel = new V3(); public final V3 netPos = new V3();
        public float life, dmg, blast;
    }

    public static final int B_GENERATOR = 0, B_TURRET = 1, B_CORE = 2, B_TRANSPORT = 3, B_HULL = 4, B_FRIGATE = 5;
    public static final class Body {
        public int id, kind, team; public final V3 pos = new V3(), vel = new V3(); public final Quat rot = new Quat();
        public float radius, hp, maxHp, cd; public boolean alive = true; public String name;
        public boolean destructible() { return kind != B_HULL; }
    }

    public static final class Rock { public final V3 pos = new V3(); public final Quat rot = new Quat(); public float radius; public int kind, shape; }

    public static final int EV_SHOT = 0, EV_BOOM = 1, EV_HIT = 2, EV_LAUNCH = 3, EV_FLARE = 4, EV_KILL = 5, EV_BLAST = 6, EV_LIGHTNING = 7, EV_FLAG = 8;
    public static final class Event { public int seq, type, a, b; public float x, y, z, vx, vy, vz; }

    public static final class Config {
        public int mode = MODE_TDM, env, mission, difficulty = 1; public long seed = 7; public ArrayList<Slot> roster = new ArrayList<>();
        public int scoreLimit = 15; public float timeLimit = 480;
    }

    // ---- State ----------------------------------------------------------------------------
    public final Config cfg; public final Env env; public final Mission mission; public final boolean authoritative;
    public final ArrayList<Ship> ships = new ArrayList<>();
    public final ArrayList<Bolt> bolts = new ArrayList<>();
    public final ArrayList<Missile> missiles = new ArrayList<>();
    public final ArrayList<Body> bodies = new ArrayList<>();
    public final ArrayList<Rock> rocks = new ArrayList<>();
    public final ArrayList<Event> events = new ArrayList<>(); // Newest at end; consumers track seq.
    public int eventSeq, tick, state = RUNNING, wave, nextMissileId = 1;
    public final int[] score = new int[2], flagCarrier = {-1, -1};
    public final V3[] flagPos = {new V3(), new V3()}, flagBase = {new V3(), new V3()};
    public float time, timeLeft, waveDelay = 2, escapeT = -1, lightningT = 6;
    public String objectiveText = "";
    public final ArrayList<String> comm = new ArrayList<>();
    public int commSeq;
    private int tipIdx;
    private final Random rng;
    private int firstEnemyPool = 0, enemyPool = 0;

    public World(Config c, boolean authoritative) {
        cfg = c; this.authoritative = authoritative;
        mission = c.mode == MODE_CAMPAIGN ? Data.MISSIONS[c.mission] : null;
        env = Data.ENVS[mission != null ? mission.env : c.env];
        rng = new Random(c.seed);
        timeLeft = c.timeLimit;
        buildEnvironment();
        for (Slot s : c.roster) addShip(s.name, s.team, s.loadout, s.bot);
        int humans = ships.size();
        buildMode(humans);
        for (Ship s : ships) if (s.active) spawn(s, true);
    }

    public Ship addShip(String name, int team, Loadout l, boolean bot) {
        Ship s = new Ship();
        s.id = ships.size(); s.name = name; s.team = team; s.bot = bot; s.human = !bot; s.active = true;
        s.setLoadout(l);
        s.aim = bot ? 0.8f : 1;
        ships.add(s);
        return s;
    }

    private void buildEnvironment() {
        float a = env.arena;
        // Bodies come first so rocks can keep clear of them.
        if (env.station) {
            addBody(B_HULL, 1, 0, 0, 0, 170, 1, "CITADEL");
            for (int i = 0; i < 8; i++) {
                double t = i * Math.PI / 4;
                addBody(B_HULL, 1, (float) Math.cos(t) * 260, 0, (float) Math.sin(t) * 260, 55, 1, "RING");
            }
        }
        for (int i = 0; i < env.rocks; i++) {
            Rock r = new Rock();
            r.kind = 0; r.shape = rng.nextInt(4);
            r.radius = 14 + rng.nextFloat() * rng.nextFloat() * 70;
            float ySpread = env.ring ? 0.1f : 0.8f;
            placeClear(r, a, ySpread);
            r.rot.set(Quat.axis(rng.nextFloat() - .5f, rng.nextFloat() - .5f, rng.nextFloat() - .5f, rng.nextFloat() * 6).normalize());
            rocks.add(r);
        }
        for (int i = 0; i < env.girders; i++) {
            Rock r = new Rock();
            r.kind = 1; r.shape = rng.nextInt(3);
            r.radius = 18 + rng.nextFloat() * 22;
            placeClear(r, a, 0.5f);
            r.rot.set(Quat.axis(rng.nextFloat() - .5f, rng.nextFloat() - .5f, rng.nextFloat() - .5f, rng.nextFloat() * 6).normalize());
            rocks.add(r);
        }
    }

    private void placeClear(Rock r, float a, float ySpread) {
        for (int t = 0; t < 12; t++) {
            r.pos.set((rng.nextFloat() * 2 - 1) * a * .92f, (rng.nextFloat() * 2 - 1) * a * ySpread, (rng.nextFloat() * 2 - 1) * a * .92f);
            if (Math.abs(r.pos.z) < 220 && Math.abs(r.pos.x) < 220 && !env.station) continue;
            boolean clear = true;
            for (Body b : bodies) if (b.pos.dist(r.pos) < b.radius + r.radius + 40) clear = false;
            if (clear) break;
        }
    }

    public Body addBody(int kind, int team, float x, float y, float z, float radius, float hp, String name) {
        Body b = new Body();
        b.id = bodies.size(); b.kind = kind; b.team = team; b.pos.set(x, y, z); b.radius = radius; b.hp = b.maxHp = hp; b.name = name;
        bodies.add(b);
        return b;
    }

    private void buildMode(int fixed) {
        switch (cfg.mode) {
            case MODE_CAMPAIGN: buildMission(); break;
            case MODE_SURVIVAL:
                objectiveText = "Survive the waves together";
                reservePool(14);
                break;
            case MODE_CTF:
                float d = env.arena * .62f;
                flagBase[0].set(0, groundOffset(0, d) + 70, d); flagBase[1].set(0, groundOffset(0, -d) + 70, -d);
                flagPos[0].set(flagBase[0]); flagPos[1].set(flagBase[1]);
                objectiveText = "Bring their flag to your base";
                break;
            default:
                objectiveText = "Most kills wins";
        }
    }

    private float groundOffset(float x, float z) { return env.ground ? height(x, z) : 0; }

    private void reservePool(int n) {
        firstEnemyPool = ships.size();
        enemyPool = n;
        for (int i = 0; i < n; i++) {
            Ship s = addShip("HOLLOW " + (i + 1), 1, new Loadout(Data.DRONE, Data.GUN_PULSE, Data.SEC_MISSILE), true);
            s.active = false;
        }
    }

    private void buildMission() {
        Mission m = mission;
        objectiveText = m.goal;
        int max = 0;
        for (int[] w : m.waves) max = Math.max(max, w[0] + w[1] + w[2]);
        String[] wing = {"VOSS", "TANAKA", "OKAFOR"};
        for (int i = 0; i < m.wingmen; i++) {
            Ship s = addShip(wing[i], 0, new Loadout(i == 0 ? Data.TALON : i == 1 ? Data.BROADSIDE : Data.BULWARK, Data.GUN_PULSE, Data.SEC_MISSILE, Data.MOD_SHIELD), true);
            s.aim = 0.75f;
        }
        reservePool(max);
        float a = env.arena;
        for (int i = 0; i < m.transports; i++) {
            Body b = addBody(B_TRANSPORT, 0, -a * .6f, groundOffset(0, 0) + 40 + i * 60, -120 + i * 90, 32, 700, "TRANSPORT " + (i + 1));
            b.vel.set(16, 0, 0);
        }
        for (int i = 0; i < m.generators; i++) {
            double t = i * 2 * Math.PI / Math.max(1, m.generators);
            float rr = env.station ? 340 : a * .5f;
            float x = (float) Math.cos(t) * rr, z = (float) Math.sin(t) * rr;
            float y = env.ground ? height(x, z) + 30 : (env.station ? 70 : (i % 2 == 0 ? 90 : -90));
            addBody(B_GENERATOR, 1, x, y, z, 26, 260, "GENERATOR " + (i + 1));
        }
        for (int i = 0; i < m.turrets; i++) {
            double t = (i + .5) * 2 * Math.PI / Math.max(1, m.turrets);
            float rr = env.station ? 295 : a * .42f;
            float x = (float) Math.cos(t) * rr, z = (float) Math.sin(t) * rr;
            float y = env.ground ? height(x, z) + 12 : (env.station ? 58 : 20 - i * 12);
            addBody(B_TURRET, 1, x, y, z, 12, 60, "TURRET " + (i + 1));
        }
        for (int i = 0; i < m.frigates; i++) {
            Body b = addBody(B_FRIGATE, 1, a * .35f * (i == 0 ? 1 : -1), 40, a * .3f * (i == 0 ? -1 : 1), 60, 900, "FRIGATE " + (i + 1));
            b.vel.set(i == 0 ? -5 : 5, 0, 3);
        }
        if (m.objective == Data.OBJ_CORE_RUN) addBody(B_CORE, 1, 0, 205, 0, 34, 420, "CORE");
        comm("VARGA: " + m.brief);
    }

    public void comm(String s) { comm.add(s); commSeq++; if (comm.size() > 8) comm.remove(0); }

    /** Terrain height for ground environments. */
    public float height(float x, float z) {
        return -140 + 75 * (float) (Math.sin(x * .0041 + 1) * Math.cos(z * .0033))
            + 42 * (float) Math.sin(x * .011 + z * .007) + 18 * (float) (Math.sin(x * .031) * Math.cos(z * .027));
    }

    // ---- Spawning -------------------------------------------------------------------------
    public void spawn(Ship s, boolean first) {
        float a = env.arena * .55f;
        float side = s.team == 0 ? 1 : -1;
        float z = side * a + (rng.nextFloat() - .5f) * 100;
        float x = (s.id % 6 - 2.5f) * 45 + (rng.nextFloat() - .5f) * 16;
        float y = (s.id % 3) * 30 - 30 + (rng.nextFloat() - .5f) * 16;
        if (env.ground) y = height(x, z) + 170 + (s.id % 3) * 30;
        else if (env.station) y = 80 + y;
        s.pos.set(x, y, z);
        s.netPos.set(s.pos);
        s.yaw = side > 0 ? 0 : (float) Math.PI; // Team 0 faces -Z toward the enemy.
        s.pitch = 0; s.bank = 0;
        s.rot.set(Quat.yawPitchBank(s.yaw, 0, 0)); s.netRot.set(s.rot);
        s.speed = s.st.speed * .7f; s.vel.set(s.rot.forward().times(s.speed)); s.netVel.set(s.vel);
        s.hull = s.st.hull; s.shield = s.st.shield; s.ammo = s.st.ammo; s.evades = s.st.evades; s.batteries = s.st.batteries;
        s.alive = true; s.fuel = 1; s.cloakT = 0; s.cloakCd = 0; s.lockT = 0; s.target = -1; s.boundaryT = 0; s.throttle = .7f;
        s.rollT = 0; s.evadeRegen = 0; s.streak = 0; s.streakT = 0; s.ace = false; s.jinkT = 0; s.breakT = 0; s.chasedT = 0;
        s.in.throttle = .7f;
    }

    private Ship spawnEnemy(int cls) {
        for (int i = firstEnemyPool; i < firstEnemyPool + enemyPool; i++) {
            Ship s = ships.get(i);
            if (!s.alive && s.respawnT <= 0) {
                s.setLoadout(new Loadout(cls, Data.GUN_PULSE, Data.SEC_MISSILE));
                s.active = true; s.lives = 0;
                s.aim = Data.DIFF_ENEMY_AIM[cfg.difficulty];
                spawn(s, false);
                return s;
            }
        }
        return null;
    }

    /** Turns an enemy into a named ace: a better shot in a tougher ship. */
    private void makeAce(Ship s) {
        if (s == null) return;
        s.ace = true; s.aim = Math.min(1.2f, s.aim + .25f); s.hull = s.st.hull * 1.7f;
        comm("VARGA: Ace on the field: " + ACES[s.id % ACES.length] + ". Watch yourself.");
    }

    // ---- Main step ------------------------------------------------------------------------
    public void step() {
        tick++;
        time += DT;
        for (int i = 0; i < ships.size(); i++) {
            Ship s = ships.get(i);
            if (!s.active) continue;
            if (!s.alive) {
                if (authoritative && s.respawnT > 0) { s.respawnT -= DT; if (s.respawnT <= 0 && s.lives != 0) spawn(s, false); }
                continue;
            }
            if (authoritative && s.bot) Bot.think(this, s, DT);
            if (authoritative || s.human) flight(s, DT);
            if (authoritative) combat(s, DT);
            s.in.prev = s.in.buttons;
        }
        stepBodies();
        stepBolts();
        stepMissiles();
        if (authoritative) rules();
        if (env.storm && authoritative) {
            lightningT -= DT;
            if (lightningT <= 0) {
                lightningT = 3 + rng.nextFloat() * 6;
                emit(EV_LIGHTNING, 0, 0, (rng.nextFloat() * 2 - 1) * env.arena, 200, (rng.nextFloat() * 2 - 1) * env.arena, 0, 0, 0);
            }
        }
    }

    /**
     * The combat zone is a box around the middle of the arena: this far out along x, y and z. Over ground the
     * floor is the ground itself, and the ceiling is a little higher.
     */
    public float[] zone() { return new float[]{env.arena, env.arena + (env.ground ? 150 : 0), env.arena}; }

    /** The most of the stick the edge of the zone ever takes. */
    private static final float EDGE_LEAN = .65f;
    /** How far a coordinate is beyond the limit, keeping its sign; 0 inside. */
    private static float past(float v, float lim) { return v > lim ? v - lim : v < -lim ? v + lim : 0; }

    /** Runs flight physics. Clients also use it to predict their own ship. */
    public void flight(Ship s, float dt) {
        Input in = s.in;
        float inPitch = in.pitch, inRoll = in.roll;
        // Past the edge of the zone the ship leans toward the middle, more the deeper it goes, but the pilot always
        // keeps some of the stick. A drift back inside that grows with depth is what actually holds the line.
        float[] lim = zone();
        float ox = past(s.pos.x, lim[0]), oy = past(s.pos.y, lim[1]), oz = past(s.pos.z, lim[2]);
        float deep = Math.max(Math.abs(ox), Math.max(Math.abs(oy), Math.abs(oz)));
        if (deep > 0) {
            s.boundaryT = .4f;
            float lean = Math.min(EDGE_LEAN, .15f + deep / 150 * .5f);
            float[] st = Bot.steer(s, new V3(0, env.ground ? height(0, 0) + 200 : 0, 0));
            inPitch = V3.clamp(inPitch, -1, 1) * (1 - lean) + st[0] * lean;
            inRoll = V3.clamp(inRoll, -1, 1) * (1 - lean) + st[1] * lean;
            s.pos.x -= ox * dt; s.pos.y -= oy * dt; s.pos.z -= oz * dt;
        } else if (s.boundaryT > 0) s.boundaryT -= dt;
        float turn = s.st.turn;
        if (!s.loadout_fighter()) {
            float want = V3.clamp(inRoll, -1, 1) * 1.05f;
            s.bank += (want - s.bank) * Math.min(1, dt * 4.5f);
            // Heading turns around the vertical, which swings the nose less the steeper the climb. Make up for it, so a
            // full turn is the same turn at any climb angle.
            s.yaw -= (float) Math.sin(s.bank) * turn * 1.15f * dt / Math.max(.45f, (float) Math.cos(s.pitch));
            s.pitch = V3.clamp(s.pitch + V3.clamp(inPitch, -1, 1) * turn * .8f * dt, -1.4f, 1.4f);
            s.rot.set(Quat.yawPitchBank(s.yaw, s.pitch, s.bank));
        } else {
            Quat r = s.rot.mul(Quat.axis(1, 0, 0, V3.clamp(inPitch, -1, 1) * turn * dt)).mul(Quat.axis(0, 0, 1, -V3.clamp(inRoll, -1, 1) * s.st.roll * dt));
            s.rot.set(r.normalize());
        }
        s.throttle += (V3.clamp(in.throttle, 0, 1) - s.throttle) * Math.min(1, dt * 3);
        // Every ship can boost. It needs a little in the tank to start, then runs until empty.
        s.boosting = in.held(BTN_BOOST) && (s.boosting ? s.fuel > 0 : s.fuel > .15f);
        if (s.boosting) s.fuel = Math.max(0, s.fuel - dt / s.st.boostTime); else s.fuel = Math.min(1, s.fuel + dt / s.st.boostRegen);
        float target = s.st.speed * (.3f + .7f * s.throttle) * (s.boosting ? 1.65f : 1);
        s.speed += (target - s.speed) * Math.min(1, dt * (s.boosting ? 3.2f : 1.8f));
        if (s.rollT > 0) { // A barrel roll slides the ship about 20 meters along its wing.
            s.rollT -= dt;
            s.pos.addScaled(s.rot.right(), s.rollDir * 62 * (float) Math.sin(Math.PI * (1 - Math.max(0, s.rollT) / ROLL_TIME)) * dt);
        }
        V3 f = s.rot.forward();
        s.vel.lerpTo(f.times(s.speed), 1 - (float) Math.exp(-dt * 3.2f));
        s.pos.addScaled(s.vel, dt);
        if (s.hitFlash > 0) s.hitFlash -= dt * 3;
        collide(s);
    }

    private void collide(Ship s) {
        for (int i = 0; i < rocks.size(); i++) {
            Rock r = rocks.get(i);
            float d = r.radius * (r.kind == 1 ? .75f : .9f) + SHIP_RADIUS;
            if (s.pos.dist2(r.pos) < d * d) bounce(s, r.pos, d);
        }
        for (int i = 0; i < bodies.size(); i++) {
            Body b = bodies.get(i);
            if (!b.alive) continue;
            float d = b.radius + SHIP_RADIUS;
            if (s.pos.dist2(b.pos) < d * d) bounce(s, b.pos, d);
        }
        if (env.ground) {
            float h = height(s.pos.x, s.pos.z) + SHIP_RADIUS;
            if (s.pos.y < h) {
                s.pos.y = h + 2;
                s.vel.y = Math.abs(s.vel.y) + 40;
                if (!s.loadout_fighter()) s.pitch = Math.max(s.pitch, .55f);
                else s.rot.set(s.rot.mul(Quat.axis(1, 0, 0, .35f)).normalize());
                if (authoritative) hurt(s, 30 * Math.max(.4f, s.speed / 140f), -1, false);
            }
        }
    }

    private void bounce(Ship s, V3 c, float d) {
        V3 n = s.pos.minus(c).norm();
        s.pos.set(c.plus(n.times(d + 1)));
        float into = -s.vel.dot(n);
        if (into > 0) s.vel.addScaled(n, into * 1.6f);
        s.speed *= .6f;
        // Turn the nose away from the obstacle so the player is not pinned.
        if (!s.loadout_fighter()) { s.yaw += n.dot(s.rot.right()) > 0 ? -.35f : .35f; }
        else s.rot.set(s.rot.mul(Quat.axis(1, 0, 0, n.dot(s.rot.up()) > 0 ? .4f : -.4f)).normalize());
        if (authoritative && into > 10) hurt(s, Math.min(40, into * .35f), -1, false);
    }

    // ---- Combat ---------------------------------------------------------------------------
    private void combat(Ship s, float dt) {
        s.gunCd -= dt; s.missileCd -= dt; s.evadeCd -= dt; s.regenDelay -= dt; s.cloakT -= dt; s.cloakCd -= dt;
        if (s.regenDelay <= 0 && s.shield < s.st.shield) s.shield = Math.min(s.st.shield, s.shield + s.st.regen * dt);
        updateLock(s, dt);
        Input in = s.in;
        if (in.held(BTN_FIRE) && s.gunCd <= 0) fireGun(s);
        if (in.pressed(BTN_MISSILE) || (s.bot && in.held(BTN_MISSILE))) fireSecondary(s);
        if (in.pressed(BTN_EVADE) && s.evades > 0 && s.evadeCd <= 0) {
            // A barrel roll toward the side being steered to. It shakes off missiles and anyone locking on.
            s.evades--; s.evadeCd = 1.1f; s.rollT = ROLL_TIME;
            s.rollDir = in.roll > .15f ? 1 : in.roll < -.15f ? -1 : -s.rollDir;
            emit(EV_FLARE, s.id, s.rollDir > 0 ? 1 : 0, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
            for (Missile m : missiles) if (m.target == s.id) m.target = -1;
            for (Ship o : ships) if (o.target == s.id) o.lockT = 0;
        }
        if (s.evades < s.st.evades) { s.evadeRegen += dt; if (s.evadeRegen >= s.st.evadeRegen) { s.evades++; s.evadeRegen = 0; } } else s.evadeRegen = 0;
        if (s.streakT > 0) { s.streakT -= dt; if (s.streakT <= 0) s.streak = 0; }
        if (in.pressed(BTN_CLOAK) && s.st.cloak && s.cloakCd <= 0) { s.cloakT = 6; s.cloakCd = 20; }
        if (in.pressed(BTN_BATTERY) && s.batteries > 0 && s.shield < s.st.shield) { s.batteries--; s.shield = s.st.shield; }
        if (cfg.mode == MODE_CTF) ctfShip(s);
    }

    /** Picks the enemy closest to the nose and winds up the missile lock while it stays near the crosshair. */
    private void updateLock(Ship s, float dt) {
        V3 f = s.rot.forward();
        int best = -1; float bestDot = .86f;
        for (int i = 0; i < ships.size(); i++) {
            Ship o = ships.get(i);
            if (!o.alive || o.team == s.team || o.cloaked()) continue;
            V3 to = o.pos.minus(s.pos); float d2 = to.len2();
            if (d2 > 1500 * 1500) continue;
            float dot = to.norm().dot(f) + (o.id == s.target ? .03f : 0);
            if (dot > bestDot) { bestDot = dot; best = o.id; }
        }
        for (int i = 0; i < bodies.size(); i++) {
            Body b = bodies.get(i);
            if (!b.alive || b.team == s.team || !b.destructible()) continue;
            V3 to = b.pos.minus(s.pos); if (to.len2() > 2000 * 2000) continue;
            float dot = to.norm().dot(f) + (BODY_ID + b.id == s.target ? .03f : 0);
            if (dot > bestDot) { bestDot = dot; best = BODY_ID + b.id; }
        }
        if (best != s.target) s.lockT = 0;
        s.target = best;
        float need = Data.SEC_LOCK[s.loadout.secondary] * s.st.lockScale;
        if (best >= 0 && need > 0 && s.ammo > 0) {
            V3 tp = targetPos(best);
            float dot = tp.minus(s.pos).norm().dot(f);
            // Timed from StarPagga footage: brackets close on a target inside the ring in roughly 0.5 to 1 second.
            if (dot > LOCK_CONE && tp.dist(s.pos) < 1300) s.lockT = Math.min(1, s.lockT + dt / need);
            else s.lockT = Math.max(0, s.lockT - dt * 3); // Brackets fall away quickly, as in the original footage.
        } else s.lockT = 0;
    }

    public V3 targetPos(int t) {
        if (t >= BODY_ID) return bodies.get(t - BODY_ID).pos;
        return ships.get(t).pos;
    }
    public V3 targetVel(int t) {
        if (t >= BODY_ID) return bodies.get(t - BODY_ID).vel;
        return ships.get(t).vel;
    }
    public boolean targetAlive(int t) {
        if (t < 0) return false;
        if (t >= BODY_ID) { int i = t - BODY_ID; return i < bodies.size() && bodies.get(i).alive; }
        return t < ships.size() && ships.get(t).alive;
    }

    private void fireGun(Ship s) {
        int g = s.loadout.gun;
        int mounts = Data.SHIPS[s.loadout.ship].guns;
        s.gunCd = 1f / (Data.GUN_ROF[g] * Math.max(1, mounts / 2f)); // Four mounts fire twice as fast as two.
        s.side = (s.side + 1) % Math.max(1, mounts);
        float off = mounts == 1 ? 0 : (s.side - (mounts - 1) / 2f) * 3.4f;
        V3 p = s.pos.plus(s.rot.rot(off, -.6f, -6));
        V3 f = s.rot.forward();
        float sp = Data.GUN_SPEED[g];
        int n = g == Data.GUN_SCATTER ? 3 : 1;
        for (int i = 0; i < n; i++) {
            V3 dir = f;
            if (n > 1) dir = f.plus(s.rot.rot((i - 1) * .022f, (rng.nextFloat() - .5f) * .02f, 0)).norm();
            V3 v = dir.times(sp).plus(s.vel);
            shoot(p, v, Data.GUN_DMG[g], Data.GUN_LIFE[g], s.team, s.id, g);
        }
    }

    /** Spawns a bolt and tells the network and the renderer about it. */
    public void shoot(V3 p, V3 v, float dmg, float life, int team, int owner, int kind) {
        addBolt(p, v, dmg, life, team, owner, kind);
        Event e = emit(EV_SHOT, owner, kind, p.x, p.y, p.z, v.x, v.y, v.z);
        e.b = kind | (team << 4);
    }

    private void addBolt(V3 p, V3 v, float dmg, float life, int team, int owner, int kind) {
        Bolt b = new Bolt();
        b.pos.set(p); b.vel.set(v); b.dmg = dmg; b.life = life; b.team = team; b.owner = owner; b.kind = kind;
        bolts.add(b);
    }

    private void fireSecondary(Ship s) {
        if (s.ammo <= 0 || s.missileCd > 0) return;
        int k = s.loadout.secondary;
        if (k != Data.SEC_TORPEDO && (s.lockT < 1 || s.target < 0)) return;
        s.ammo--; s.missileCd = k == Data.SEC_MISSILE ? .55f : 1.4f; s.lockT = 0;
        Missile m = new Missile();
        m.id = nextMissileId++; m.owner = s.id; m.team = s.team; m.kind = k;
        m.target = k == Data.SEC_TORPEDO ? -1 : s.target;
        m.pos.set(s.pos.plus(s.rot.rot(0, -2, -5))); m.netPos.set(m.pos);
        m.vel.set(s.vel.plus(s.rot.forward().times(k == Data.SEC_TORPEDO ? 60 : 40)));
        m.life = k == Data.SEC_TORPEDO ? 9 : 7; m.dmg = Data.SEC_DMG[k]; m.blast = Data.SEC_BLAST[k];
        missiles.add(m);
        emit(EV_LAUNCH, s.id, k, m.pos.x, m.pos.y, m.pos.z, 0, 0, 0);
    }

    private void stepBolts() {
        for (int i = bolts.size() - 1; i >= 0; i--) {
            Bolt b = bolts.get(i);
            V3 from = new V3(b.pos);
            b.pos.addScaled(b.vel, DT);
            b.life -= DT;
            boolean dead = b.life <= 0;
            if (!dead) dead = boltHits(b, from);
            if (dead) { int last = bolts.size() - 1; bolts.set(i, bolts.get(last)); bolts.remove(last); }
        }
    }

    private boolean boltHits(Bolt b, V3 from) {
        for (int i = 0; i < rocks.size(); i++) {
            Rock r = rocks.get(i);
            if (b.pos.dist2(r.pos) < r.radius * r.radius) { if (authoritative) emit(EV_HIT, 0, 0, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0); return true; }
        }
        if (env.ground && b.pos.y < height(b.pos.x, b.pos.z)) return true;
        for (int i = 0; i < bodies.size(); i++) {
            Body o = bodies.get(i);
            if (!o.alive || (o.team == b.team && o.kind != B_HULL)) continue;
            if (V3.segDist2(from, b.pos, o.pos) < o.radius * o.radius) {
                if (authoritative) { emit(EV_HIT, 1, 0, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0); hurtBody(o, b.dmg, b.owner); }
                return true;
            }
        }
        if (!authoritative) return false; // Clients get ship hits from the host.
        float r2 = (SHIP_RADIUS + 3f) * (SHIP_RADIUS + 3f); // Generous hit sphere: touch aiming is coarse.
        for (int i = 0; i < ships.size(); i++) {
            Ship s = ships.get(i);
            if (!s.alive || s.team == b.team) continue;
            if (V3.segDist2(from, b.pos, s.pos) < r2) {
                emit(EV_HIT, 2, s.id, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0); // vx carries who fired, for hit markers.
                hurt(s, scaleDmg(b.dmg, b.owner, s), b.owner, false);
                return true;
            }
        }
        return false;
    }

    private float scaleDmg(float d, int owner, Ship victim) {
        // Difficulty only softens AI fire against people. Player-versus-player damage is never scaled.
        Ship attacker = owner >= 0 && owner < ships.size() ? ships.get(owner) : null;
        boolean aiFire = attacker == null || attacker.bot;
        if (victim.human && aiFire) return d * Data.DIFF_ENEMY_DMG[cfg.difficulty];
        if ((cfg.mode == MODE_CAMPAIGN || cfg.mode == MODE_SURVIVAL) && victim.team == 0 && aiFire) return d * Data.DIFF_ENEMY_DMG[cfg.difficulty];
        return d;
    }

    public void hurt(Ship s, float d, int by, boolean blast) {
        if (!s.alive) return;
        if (blast) d *= s.st.blastScale;
        s.regenDelay = 4.5f; s.hitFlash = 1;
        if (s.shield > 0) {
            float a = Math.min(s.shield, d);
            s.shield -= a; d -= a;
        }
        s.hull -= d;
        if (s.hull <= 0) kill(s, by);
    }

    private void kill(Ship s, int by) {
        s.alive = false; s.deaths++; s.hull = 0; s.shield = 0;
        emit(EV_BOOM, s.id, 40, s.pos.x, s.pos.y, s.pos.z, s.vel.x, s.vel.y, s.vel.z);
        Event k = emit(EV_KILL, by, s.id, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
        k.a = by; k.b = s.id;
        dropFlag(s);
        Ship killer = by >= 0 && by < ships.size() ? ships.get(by) : null;
        if (killer != null && killer.team != s.team) {
            killer.kills++;
            if (cfg.mode == MODE_TDM) score[killer.team]++;
            // A kill pays: shield back, a couple of missiles, a full boost tank. Kills in a row pay more.
            killer.streak++; killer.streakT = 10;
            killer.shield = Math.min(killer.st.shield, killer.shield + killer.st.shield * Math.min(.65f, .25f + .1f * killer.streak + (s.ace ? .4f : 0)));
            killer.ammo = Math.min(killer.st.ammo, killer.ammo + (killer.loadout.secondary == Data.SEC_MISSILE ? 2 : 1));
            killer.fuel = 1;
            if (s.ace && authoritative) comm("VARGA: Ace down. Good shooting.");
        } else if (killer == null && cfg.mode == MODE_TDM) {
            score[1 - s.team]++; // Crashes count for the other side.
        }
        if (s.lives > 0) s.lives--;
        boolean respawns = cfg.mode == MODE_TDM || cfg.mode == MODE_CTF || (cfg.mode == MODE_SURVIVAL && s.team == 0)
            || (cfg.mode == MODE_CAMPAIGN && s.human && s.lives != 0);
        if (respawns && s.lives != 0) s.respawnT = cfg.mode == MODE_SURVIVAL ? 7 : 4;
        else s.respawnT = 0;
        if (s.lives == 0 && !s.bot) s.respawnT = 0;
    }

    private void hurtBody(Body o, float d, int by) {
        if (!o.destructible()) return;
        if (cfg.mode == MODE_CAMPAIGN && o.team == 0) d *= Data.DIFF_ENEMY_DMG[cfg.difficulty];
        o.hp -= d;
        if (o.hp <= 0) {
            o.alive = false; o.hp = 0;
            emit(EV_BOOM, -1, (int) Math.min(255, o.radius * 3), o.pos.x, o.pos.y, o.pos.z, 0, 0, 0);
            emit(EV_KILL, by, BODY_ID + o.id, o.pos.x, o.pos.y, o.pos.z, 0, 0, 0);
            if (authoritative && o.team == 1 && o.kind != B_TURRET) comm("VARGA: " + o.name + " destroyed.");
            if (authoritative && o.team == 0) comm("VARGA: We lost " + o.name + "!");
            if (o.kind == B_CORE) { escapeT = 40; comm("VARGA: Core is going critical. Get clear, 40 seconds!"); }
            for (Missile m : missiles) if (m.target == BODY_ID + o.id) m.target = -1;
        }
    }

    private void stepMissiles() {
        for (int i = missiles.size() - 1; i >= 0; i--) {
            Missile m = missiles.get(i);
            m.life -= DT;
            boolean torp = m.kind == Data.SEC_TORPEDO;
            float maxSp = torp ? 230 : 300;
            if (!authoritative) {
                m.netPos.addScaled(m.vel, DT);
                m.pos.lerpTo(m.netPos, .25f);
                continue;
            }
            V3 dir = m.vel.norm();
            if (m.target >= 0 && targetAlive(m.target) && !(m.target < BODY_ID && ships.get(m.target).cloaked())) {
                V3 tp = targetPos(m.target), tv = targetVel(m.target);
                float tti = tp.dist(m.pos) / maxSp;
                V3 want = tp.plus(tv.times(Math.min(tti, 2))).minus(m.pos).norm();
                float turn = (m.kind == Data.SEC_ANTIMATTER ? 1.15f : 1.7f) * DT;
                dir = dir.plus(want.minus(dir).times(Math.min(1, turn * 3))).norm();
            } else if (m.target >= 0) m.target = -1;
            float sp = Math.min(maxSp, m.vel.len() + 170 * DT);
            m.vel.set(dir.times(sp));
            V3 from = new V3(m.pos);
            m.pos.addScaled(m.vel, DT); m.netPos.set(m.pos);
            boolean boom = m.life <= 0;
            for (int r = 0; r < rocks.size() && !boom; r++) { Rock k = rocks.get(r); if (m.pos.dist2(k.pos) < k.radius * k.radius) boom = true; }
            if (env.ground && m.pos.y < height(m.pos.x, m.pos.z)) boom = true;
            for (int b = 0; b < bodies.size() && !boom; b++) {
                Body o = bodies.get(b);
                if (o.alive && V3.segDist2(from, m.pos, o.pos) < (o.radius + 2) * (o.radius + 2) && (o.team != m.team || o.kind == B_HULL)) {
                    hurtBody(o, m.dmg, m.owner); boom = true;
                }
            }
            for (int s = 0; s < ships.size() && !boom; s++) {
                Ship o = ships.get(s);
                if (o.alive && o.team != m.team && V3.segDist2(from, m.pos, o.pos) < 100) {
                    emit(EV_HIT, 3, o.id, m.pos.x, m.pos.y, m.pos.z, m.owner, 0, 0);
                    hurt(o, scaleDmg(m.dmg, m.owner, o), m.owner, false); boom = true;
                }
            }
            if (boom) {
                emit(EV_BOOM, -1, m.blast > 0 ? (int) (m.blast * 1.4f) : 18, m.pos.x, m.pos.y, m.pos.z, 0, 0, 0);
                if (m.blast > 0) {
                    for (Ship o : ships) if (o.alive && o.team != m.team && o.pos.dist(m.pos) < m.blast) hurt(o, scaleDmg(m.dmg * .6f, m.owner, o), m.owner, true);
                    for (Body o : bodies) if (o.alive && o.team != m.team && o.pos.dist(m.pos) < m.blast + o.radius) hurtBody(o, m.dmg * .5f, m.owner);
                }
                int last = missiles.size() - 1; missiles.set(i, missiles.get(last)); missiles.remove(last);
            }
        }
    }

    private void stepBodies() {
        for (int i = 0; i < bodies.size(); i++) {
            Body b = bodies.get(i);
            if (!b.alive) continue;
            b.pos.addScaled(b.vel, DT);
            if (!authoritative || (b.kind != B_TURRET && b.kind != B_FRIGATE)) continue;
            b.cd -= DT;
            if (b.cd > 0) continue;
            Ship best = null; float bd = 1100 * 1100;
            for (int s = 0; s < ships.size(); s++) {
                Ship o = ships.get(s);
                if (!o.alive || o.team == b.team || o.cloaked()) continue;
                float d = o.pos.dist2(b.pos);
                if (d < bd) { bd = d; best = o; }
            }
            if (best == null) { b.cd = .6f; continue; }
            b.cd = (b.kind == B_FRIGATE ? .45f : 1.05f) * (cfg.mode == MODE_CAMPAIGN ? 1.3f - cfg.difficulty * .15f : 1);
            float sp = 430;
            V3 to = best.pos.plus(best.vel.times((float) Math.sqrt(bd) / sp));
            V3 dir = to.minus(b.pos).norm();
            dir = dir.plus(new V3(rng.nextFloat() - .5f, rng.nextFloat() - .5f, rng.nextFloat() - .5f).times(.05f)).norm();
            shoot(b.pos.plus(dir.times(b.radius + 3)), dir.times(sp), 5, 2.6f, b.team, -1, 0);
        }
    }

    // ---- Rules ----------------------------------------------------------------------------
    private void rules() {
        if (state != RUNNING) return;
        switch (cfg.mode) {
            case MODE_TDM:
                timeLeft -= DT;
                if (score[0] >= cfg.scoreLimit) state = TEAM0_WON;
                else if (score[1] >= cfg.scoreLimit) state = TEAM1_WON;
                else if (timeLeft <= 0) state = score[0] >= score[1] ? TEAM0_WON : TEAM1_WON;
                break;
            case MODE_CTF:
                timeLeft -= DT;
                ctfFlags();
                if (score[0] >= 3) state = TEAM0_WON;
                else if (score[1] >= 3) state = TEAM1_WON;
                else if (timeLeft <= 0) state = score[0] >= score[1] ? TEAM0_WON : TEAM1_WON;
                break;
            case MODE_SURVIVAL: rulesSurvival(); break;
            default: rulesCampaign();
        }
    }

    private int enemiesAlive() {
        int n = 0;
        for (int i = firstEnemyPool; i < firstEnemyPool + enemyPool; i++) if (ships.get(i).alive) n++;
        return n;
    }

    private void rulesSurvival() {
        // The run ends only if every human is down at once and has used the shared lives.
        score[0] = 0;
        for (Ship s : ships) if (s.team == 0) score[0] += s.kills;
        score[1] = wave;
        int deaths = 0, humans = 0;
        for (Ship s : ships) if (s.human) { humans++; deaths += s.deaths; }
        if (deaths >= 3 + humans * 2) { state = TEAM1_WON; return; }
        if (enemiesAlive() == 0) {
            waveDelay -= DT;
            if (waveDelay <= 0) {
                wave++; waveDelay = 4;
                int n = Math.min(enemyPool, 2 + wave);
                Ship last = null;
                for (int i = 0; i < n; i++) last = spawnEnemy(wave > 6 && i % 2 == 0 ? Data.HUNTER : wave > 2 && i % 2 == 0 ? Data.RAIDER : Data.DRONE);
                if (wave >= 3 && wave % 3 == 0) makeAce(last);
            }
        }
    }

    private void rulesCampaign() {
        Mission m = mission;
        boolean humanAlive = false, humanLeft = false;
        for (Ship s : ships) if (s.human) { if (s.alive) humanAlive = true; if (s.lives != 0) humanLeft = true; }
        if (!humanAlive && !humanLeft) { state = TEAM1_WON; return; }
        if (m.tips != null && tipIdx < m.tips.length && time > 6 + tipIdx * 9) comm("VARGA: " + m.tips[tipIdx++]);
        if (m.objective == Data.OBJ_FREE) return;
        boolean wavesDone = wave >= m.waves.length && enemiesAlive() == 0;
        if (enemiesAlive() == 0 && wave < m.waves.length) {
            waveDelay -= DT;
            if (waveDelay <= 0) {
                int[] w = m.waves[wave]; wave++; waveDelay = 5;
                for (int i = 0; i < w[0]; i++) spawnEnemy(Data.DRONE);
                Ship best = null;
                for (int i = 0; i < w[1]; i++) best = spawnEnemy(Data.RAIDER);
                for (int i = 0; i < w[2]; i++) best = spawnEnemy(Data.HUNTER);
                // From the fifth mission on, the last wave is led by an ace.
                if (wave == m.waves.length && cfg.mission >= Data.FIRST_MISSION + 4) makeAce(best);
                if (wave > 1) comm("VARGA: More contacts inbound.");
            }
        }
        if (m.objective == Data.OBJ_TRAINING) {
            for (int i = firstEnemyPool; i < firstEnemyPool + enemyPool; i++) {
                Ship s = ships.get(i);
                if (s.alive) { s.in.buttons = 0; s.aim = 0; }
            }
        }
        switch (m.objective) {
            case Data.OBJ_DEFEND: {
                int left = 0;
                for (Body b : bodies) if (b.kind == B_TRANSPORT && b.alive) {
                    left++;
                    if (b.pos.x > env.arena * .9f) b.vel.set(0, 0, 0);
                }
                if (left == 0) state = TEAM1_WON;
                else if (wavesDone) state = TEAM0_WON;
                break;
            }
            case Data.OBJ_DESTROY: {
                boolean any = false;
                for (Body b : bodies) if (b.alive && (b.kind == B_GENERATOR || b.kind == B_FRIGATE)) any = true;
                if (!any) state = TEAM0_WON;
                break;
            }
            case Data.OBJ_CORE_RUN: {
                if (escapeT >= 0) {
                    escapeT -= DT;
                    Ship h = human();
                    if (h != null && h.alive && h.pos.len() > 1000) state = TEAM0_WON;
                    else if (escapeT <= 0) {
                        emit(EV_BOOM, -1, 255, 0, 200, 0, 0, 0, 0);
                        for (Ship s : ships) if (s.alive && s.pos.len() < 1000) { s.lives = 0; hurt(s, 10000, -1, false); }
                        state = TEAM1_WON;
                    }
                }
                break;
            }
            default:
                if (wavesDone) state = TEAM0_WON;
        }
    }

    public Ship human() { for (Ship s : ships) if (s.human) return s; return null; }

    private void ctfShip(Ship s) {
        int enemyFlag = 1 - s.team, own = s.team;
        if (flagCarrier[enemyFlag] < 0 && s.pos.dist(flagPos[enemyFlag]) < 28) {
            flagCarrier[enemyFlag] = s.id;
            s.cloakT = 0;
            emit(EV_FLAG, s.id, 0, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
        }
        if (flagCarrier[own] < 0 && s.pos.dist(flagPos[own]) < 28 && flagPos[own].dist(flagBase[own]) > 1) {
            flagPos[own].set(flagBase[own]);
            emit(EV_FLAG, s.id, 1, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
        }
        if (flagCarrier[enemyFlag] == s.id && s.pos.dist(flagBase[own]) < 34 && flagPos[own].dist(flagBase[own]) < 1) {
            flagCarrier[enemyFlag] = -1; flagPos[enemyFlag].set(flagBase[enemyFlag]); score[s.team]++;
            emit(EV_FLAG, s.id, 2, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
        }
    }

    private void ctfFlags() {
        for (int f = 0; f < 2; f++) if (flagCarrier[f] >= 0) flagPos[f].set(ships.get(flagCarrier[f]).pos);
    }

    private void dropFlag(Ship s) { for (int f = 0; f < 2; f++) if (flagCarrier[f] == s.id) flagCarrier[f] = -1; }

    // ---- Events ---------------------------------------------------------------------------
    public Event emit(int type, int a, int b, float x, float y, float z, float vx, float vy, float vz) {
        Event e = new Event();
        e.seq = ++eventSeq; e.type = type; e.a = a; e.b = b; e.x = x; e.y = y; e.z = z; e.vx = vx; e.vy = vy; e.vz = vz;
        events.add(e);
        if (events.size() > 256) events.subList(0, 128).clear();
        return e;
    }

    /** Client side: apply an event from the host and keep it for the renderer. */
    public void applyRemoteEvent(Event e) {
        events.add(e);
        if (events.size() > 256) events.subList(0, 128).clear();
        if (e.type == EV_SHOT) {
            addBolt(new V3(e.x, e.y, e.z), new V3(e.vx, e.vy, e.vz), 0, Data.GUN_LIFE[e.b & 15], (e.b >> 4) & 15, e.a, e.b & 15);
        }
    }
}
