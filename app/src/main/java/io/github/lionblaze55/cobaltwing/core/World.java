package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Difficulty;
import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Mission;
import java.util.ArrayList;
import java.util.Random;

/**
 * The whole simulation. A host (or a solo game) runs it with authoritative=true. Network clients run the
 * same class with authoritative=false: no damage or AI, only motion, visuals and data from snapshots.
 */
public final class World {
    /** What is played. Config.mode is one of these. */
    public static final int MODE_CAMPAIGN = 0,
            MODE_SURVIVAL = 1,
            MODE_TDM = 2,
            MODE_CTF = 3,
            MODE_KOTH = 4,
            MODE_DUEL = 5;

    public static final String[] MODE_NAMES = {
        "CAMPAIGN", "CO-OP SURVIVAL", "TEAM DEATHMATCH", "CAPTURE THE FLAG", "KING OF THE HILL", "DUEL"
    };
    /** One step in seconds, and how big a ship is when something hits it, in meters. */
    public static final float DT = 1f / 60f, SHIP_RADIUS = 6f;
    /** What state can be. */
    public static final int RUNNING = 0, TEAM0_WON = 1, TEAM1_WON = 2, DRAW = 3;
    /** Targets are ids of ships. From this number up they are bodies: BODY_ID plus the id of the body. */
    public static final int BODY_ID = 1000;

    /** How long a barrel roll takes, in seconds. */
    public static final float ROLL_TIME = .55f;

    // What it was made from. mission is null outside the campaign and the daily patrol.
    public final Config cfg;
    public final Env env;
    public final Mission mission;
    /** True on the phone that decides: in a solo game, or on the host. */
    public final boolean authoritative;

    // Everything in the arena.
    public final ArrayList<Ship> ships = new ArrayList<>();
    public final ArrayList<Bolt> bolts = new ArrayList<>();
    public final ArrayList<Missile> missiles = new ArrayList<>();
    public final ArrayList<Body> bodies = new ArrayList<>();
    public final ArrayList<Rock> rocks = new ArrayList<>();

    // What happened lately, newest last, and the number of the newest. Whoever reads them remembers how far it got.
    public final ArrayList<Event> events = new ArrayList<>();
    public int eventSeq;
    // The radio works the same way.
    public final ArrayList<String> comm = new ArrayList<>();
    public int commSeq;

    /** Steps so far, one of the states above, and which wave of enemies this is. */
    public int tick, state = RUNNING, wave;
    /** By team. What it counts depends on the mode. */
    public final int[] score = new int[2];
    /** Seconds since the start, and left if the mode has a clock. */
    public float time, timeLeft;
    /** Seconds until the next wave, left to get away from the citadel (or -1), and until the next lightning. */
    public float waveDelay = 2, escapeT = -1, lightningT = 6;
    /** The goal, at the top of the screen. */
    public String objectiveText = "";

    /** Points for the daily patrol: what the player shot down. */
    public int points;

    /** Who shot someone down first and last, or -1. */
    int firstKill = -1, lastKill = -1;

    /** All the luck in a match comes from here, so the same seed gives the same match. */
    final Random rng;

    // Each of these does one part of the work. docs/Architecture.md says which.
    final Builder builder = new Builder(this);
    public final Spawner spawner = new Spawner(this);
    public final Dreadnought dreadnought = new Dreadnought(this);
    public final Collisions collisions = new Collisions(this);
    public final Flight flight = new Flight(this);
    public final Orders orders = new Orders(this);
    public final Targeting targeting = new Targeting(this);
    public final Weapons weapons = new Weapons(this);
    private final Guidance guidance = new Guidance(this);
    public final Damage damage = new Damage(this);
    public final Survival survival = new Survival(this);
    public final Hill hill = new Hill(this);
    public final Duel duel = new Duel(this);
    final Campaign campaign = new Campaign(this);
    /** The lessons of a tutorial, or null. */
    public final School school;

    public final Flags flags = new Flags(this);

    public World(Config c, boolean authoritative) {
        cfg = c;
        this.authoritative = authoritative;
        mission = c.mode != MODE_CAMPAIGN ? null : c.custom != null ? c.custom : Mission.ALL[c.mission];
        env = Env.ALL[mission != null ? mission.env : c.env];
        school = mission != null && mission.lessons != null ? new School(this, mission.lessons) : null;
        rng = new Random(c.seed);
        timeLeft = c.mode == MODE_DUEL ? Duel.ROUND_TIME : c.timeLimit;
        builder.environment();
        for (Slot s : c.roster) {
            Ship o = addShip(s.name, s.team, s.loadout, s.bot);
            if (s.bot && s.skill >= 0) {
                o.skill = s.skill;
                o.aim = Difficulty.ALL[s.skill].aim;
            }
        }
        int humans = ships.size();
        builder.mode(humans);
        for (Ship s : ships) {
            if (s.active) {
                spawner.spawn(s, true);
            }
        }
    }

    // ---- Setting up ----

    /** Adds a ship and its pilot. They only fly once Spawner has brought them in. */
    public Ship addShip(String name, int team, Loadout l, boolean bot) {
        Ship s = new Ship();
        s.id = ships.size();
        s.name = name;
        s.team = team;
        s.bot = bot;
        s.human = !bot;
        s.active = true;
        s.twist = cfg.twist;
        s.setLoadout(l);
        s.aim = bot ? 0.8f : 1;
        ships.add(s);
        return s;
    }

    /** Adds anything that isn't a fighter. Its solid parts come from Hulls. */
    public Body addBody(int kind, int team, float x, float y, float z, float radius, float hp, String name) {
        Body b = new Body();
        b.id = bodies.size();
        b.kind = kind;
        b.team = team;
        b.pos.set(x, y, z);
        b.radius = radius;
        b.hp = b.maxHp = hp;
        b.name = name;
        b.solids = Hulls.of(kind, radius);
        if (b.solids != null) {
            b.reach = Hulls.reach(b.solids);
        }
        bodies.add(b);
        return b;
    }

    /** The next mode in menus. The campaign is not one of them. */
    public static int nextMode(int m) {
        return m >= MODE_DUEL ? MODE_SURVIVAL : m + 1;
    }

    // ---- One step ----

    /** Moves the whole match along by 1/60 second. The order matters: a client runs the same steps as the host. */
    public void step() {
        tick++;
        time += DT;
        feelTheTurns();
        for (int i = 0; i < ships.size(); i++) {
            stepShip(ships.get(i));
        }
        if (authoritative) {
            collisions.ram();
        }
        stepBodies();
        if (cfg.mode == MODE_KOTH) {
            hill.step();
        }
        if (authoritative) {
            for (Ship s : ships) {
                s.remember();
            }
        }
        weapons.stepBolts();
        guidance.step();
        if (authoritative) {
            rules();
            if (env.storm) {
                lightning();
            }
        }
    }

    /** Works out how hard every ship is turning, smoothed. The aim leads by it. */
    private void feelTheTurns() {
        for (int i = 0; i < ships.size(); i++) {
            Ship s = ships.get(i);
            // A knock or a respawn is not a turn.
            float jump = s.vel.dist(s.lastVel) / DT, k = .12f;
            if (jump < 450) {
                s.bend.x += ((s.vel.x - s.lastVel.x) / DT - s.bend.x) * k;
                s.bend.y += ((s.vel.y - s.lastVel.y) / DT - s.bend.y) * k;
                s.bend.z += ((s.vel.z - s.lastVel.z) / DT - s.bend.z) * k;
            }
            s.lastVel.set(s.vel);
        }
    }

    /** One ship: its pilot decides, it flies, and its weapons do their work. Or it waits to come back. */
    private void stepShip(Ship s) {
        if (!s.active) {
            return;
        }
        if (!s.alive) {
            if (authoritative && s.respawnT > 0) {
                s.respawnT -= DT;
                if (s.respawnT <= 0 && s.lives != 0) {
                    spawner.spawn(s, false);
                }
            }
            return;
        }
        if (authoritative && s.bot) {
            Bot.think(this, s, DT);
        }
        if (authoritative || s.human) {
            flight.fly(s, DT);
        }
        if (authoritative) {
            weapons.step(s, DT);
        } else if (s.ventT > 0) {
            s.ventT = Math.max(0, s.ventT - DT);
        }
        s.in.prev = s.in.buttons;
    }

    /** A flash somewhere in the ion storm every few seconds. */
    private void lightning() {
        lightningT -= DT;
        if (lightningT <= 0) {
            lightningT = 3 + rng.nextFloat() * 6;
            float x = (rng.nextFloat() * 2 - 1) * env.arena, z = (rng.nextFloat() * 2 - 1) * env.arena;
            emit(Event.LIGHTNING, 0, 0, x, 200, z, 0, 0, 0);
        }
    }

    // ---- Freighters, stations and guns ----

    /** Everything that isn't a fighter: freighters, stations, turrets and the big ship. */
    private void stepBodies() {
        for (int i = 0; i < bodies.size(); i++) {
            Body b = bodies.get(i);
            if (b.kind == Body.CAPITAL) {
                if (b.alive) {
                    b.deadT = 0;
                    dreadnought.step(b);
                } else {
                    b.deadT += DT;
                }
                continue;
            }
            if (!b.alive) {
                continue;
            }
            if (b.kind == Body.CORE) {
                b.guarded = coreTurrets() > 0;
            }
            if (b.parent < 0) {
                b.pos.addScaled(b.vel, DT);
            }
            if (authoritative && (b.kind == Body.TURRET || b.kind == Body.FRIGATE)) {
                stepGun(b);
            }
        }
    }

    /** A turret or a frigate shoots at the closest enemy it can reach, over and over. */
    private void stepGun(Body b) {
        b.cd -= DT;
        if (b.cd > 0) {
            return;
        }
        boolean onHull = b.parent >= 0;
        if (onHull && bodies.get(b.parent).dyingT >= 0) {
            return; // Its crew has other problems.
        }
        Ship best = gunTarget(b, onHull);
        if (best == null) {
            b.cd = .6f;
            return;
        }
        if (b.kind == Body.FRIGATE) {
            b.cd = .45f;
        } else {
            b.cd = onHull ? 1.5f + rng.nextFloat() * .5f : 1.05f;
        }
        if (cfg.mode == MODE_CAMPAIGN) {
            b.cd *= 1.3f - cfg.difficulty * .15f;
        }
        float speed = 430 * Flight.PACE, far = (float) Math.sqrt(best.pos.dist2(b.pos));
        V3 dir = best.pos.plus(best.vel.times(far / speed)).minus(b.pos).norm();
        // Not a perfect shot
        V3 off = new V3(rng.nextFloat() - .5f, rng.nextFloat() - .5f, rng.nextFloat() - .5f);
        dir = dir.plus(off.times(.05f)).norm();
        weapons.shoot(b.pos.plus(dir.times(b.radius + 3)), dir.times(speed), 5, 3.7f, b.team, -1, 0);
    }

    /** The closest enemy in reach of a gun, or null. One on a hull can't shoot through its own deck. */
    private Ship gunTarget(Body b, boolean onHull) {
        V3 deck = onHull ? bodies.get(b.parent).rot.rot(0, b.local.y > 0 ? 1 : -1, 0) : null;
        Ship best = null;
        float reach = onHull ? 720 * 720 : 1100 * 1100;
        for (int i = 0; i < ships.size(); i++) {
            Ship o = ships.get(i);
            if (!o.alive || o.team == b.team || o.cloaked() || onHull && b.pos.aim(o.pos, deck) < -.08f) {
                continue;
            }
            float d = o.pos.dist2(b.pos);
            if (d < reach) {
                reach = d;
                best = o;
            }
        }
        return best;
    }

    /** How many turrets still feed the shield around the citadel's core. */
    public int coreTurrets() {
        int n = 0;
        for (Body b : bodies) {
            if (b.kind == Body.TURRET && b.parent < 0 && b.alive) {
                n++;
            }
        }
        return n;
    }

    // ---- Rules ----

    /** Keeps the score and decides whether somebody has won. */
    private void rules() {
        if (state != RUNNING) {
            return;
        }
        switch (cfg.mode) {
            case MODE_TDM -> {
                timeLeft -= DT;
                if (score[0] >= cfg.scoreLimit) {
                    state = TEAM0_WON;
                } else if (score[1] >= cfg.scoreLimit) {
                    state = TEAM1_WON;
                } else if (timeLeft <= 0) {
                    state = onTime();
                }
            }
            case MODE_CTF -> {
                timeLeft -= DT;
                flags.step();
                if (score[0] >= 3) {
                    state = TEAM0_WON;
                } else if (score[1] >= 3) {
                    state = TEAM1_WON;
                } else if (timeLeft <= 0) {
                    state = onTime();
                }
            }
            case MODE_SURVIVAL -> survival.rules();
            case MODE_KOTH -> hill.rules();
            case MODE_DUEL -> duel.rules();
            default -> campaign.rules();
        }
        for (int t = 0; t < 2; t++) {
            if (orders.given[t] == Orders.ATTACK && !targeting.alive(orders.target[t])
                    || orders.given[t] >= Orders.COVER && (orders.by[t] < 0 || !ships.get(orders.by[t]).human)) {
                orders.given[t] = Orders.FREE;
            }
        }
    }

    /** Who wins when the clock runs out. */
    int onTime() {
        return score[0] > score[1] ? TEAM0_WON : score[0] < score[1] ? TEAM1_WON : DRAW;
    }

    /**
     * How many more ships a survival crew can lose before the run ends. It comes from the roster, so guests can show it
     * too.
     */
    public int shipsLeft() {
        int deaths = 0, humans = 0;
        for (Ship s : ships) {
            if (authoritative ? s.human : s.id < cfg.roster.size() && !cfg.roster.get(s.id).bot) {
                humans++;
                deaths += s.deaths;
            }
        }
        return Math.max(0, 3 + humans * 2 - deaths);
    }

    /** How many of this wave are left. */
    public int enemiesAlive() {
        int n = 0;
        for (int i = spawner.firstEnemyPool; i < spawner.firstEnemyPool + spawner.enemyPool; i++) {
            if (ships.get(i).alive) {
                n++;
            }
        }
        return n;
    }

    /** The player in a solo game, or null. */
    public Ship human() {
        for (Ship s : ships) {
            if (s.human) {
                return s;
            }
        }
        return null;
    }

    /** How good a computer pilot is: its own skill if it was given one, or the difficulty of the match. */
    int skill(Ship s) {
        return s != null && s.bot && s.skill >= 0 ? s.skill : cfg.difficulty;
    }

    /** The ships in the order they did best: by what wins the mode, then kills, then damage. */
    public ArrayList<Ship> standings() {
        ArrayList<Ship> list = new ArrayList<>();
        for (Ship s : ships) {
            if (s.active && (s.team == 0 || cfg.mode != MODE_CAMPAIGN && cfg.mode != MODE_SURVIVAL)) {
                list.add(s);
            }
        }
        list.sort((a, b) -> {
            if ((int) a.goals != (int) b.goals) {
                return (int) b.goals - (int) a.goals;
            }
            if (a.kills != b.kills) {
                return b.kills - a.kills;
            }
            if ((int) a.dealt != (int) b.dealt) {
                return (int) b.dealt - (int) a.dealt;
            }
            return a.deaths != b.deaths ? a.deaths - b.deaths : a.id - b.id;
        });
        return list;
    }

    // ---- Events and messages ----

    /** Tells the sound, the pictures and the network that something happened. The kinds are in Event. */
    public Event emit(int type, int a, int b, float x, float y, float z, float vx, float vy, float vz) {
        Event e = new Event();
        e.seq = ++eventSeq;
        e.type = type;
        e.a = a;
        e.b = b;
        e.x = x;
        e.y = y;
        e.z = z;
        e.vx = vx;
        e.vy = vy;
        e.vz = vz;
        events.add(e);
        if (events.size() > 256) {
            events.subList(0, 128).clear();
        }
        return e;
    }

    /** Client side: apply an event from the host and keep it for the renderer. */
    public void applyRemoteEvent(Event e) {
        events.add(e);
        if (events.size() > 256) {
            events.subList(0, 128).clear();
        }
        if (e.type == Event.SHOT) {
            weapons.addBolt(
                    new V3(e.x, e.y, e.z),
                    new V3(e.vx, e.vy, e.vz),
                    0,
                    Gun.ALL[e.b & 15].life,
                    (e.b >> 4) & 15,
                    e.a,
                    e.b & 15);
        }
        if (e.type == Event.HIT && e.a == Event.HIT_RAM && e.b >= 0 && e.b < ships.size()) {
            // Rammed. The host works it out, and the ship is thrown back here too.
            Ship s = ships.get(e.b);
            V3 v = new V3(e.vx, e.vy, e.vz), n = v.minus(s.vel).norm();
            s.vel.set(v);
            Collisions.knocked(s, n);
        }
    }

    /** Shows a line of radio over the match. Only the last few are kept. */
    public void comm(String s) {
        comm.add(s);
        commSeq++;
        if (comm.size() > 8) {
            comm.remove(0);
        }
    }

    // ---- The ground ----

    /** Terrain height for ground environments. */
    public float height(float x, float z) {
        return -140
                + 75 * (float) (Math.sin(x * .0041 + 1) * Math.cos(z * .0033))
                + 42 * (float) Math.sin(x * .011 + z * .007)
                + 18 * (float) (Math.sin(x * .031) * Math.cos(z * .027));
    }
}
