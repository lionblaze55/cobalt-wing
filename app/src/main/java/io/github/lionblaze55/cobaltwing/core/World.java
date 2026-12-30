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
    public static final int MODE_CAMPAIGN = 0, MODE_SURVIVAL = 1, MODE_TDM = 2, MODE_CTF = 3, MODE_KOTH = 4, MODE_DUEL = 5;
    public static final String[] MODE_NAMES = {"CAMPAIGN", "CO-OP SURVIVAL", "TEAM DEATHMATCH", "CAPTURE THE FLAG", "KING OF THE HILL", "DUEL"};
    /** The next mode in menus. The campaign is not one of them. */
    public static int nextMode(int m) { return m >= MODE_DUEL ? MODE_SURVIVAL : m + 1; }
    public static final float DT = 1f / 60f, SHIP_RADIUS = 6f;
    public static final int BTN_FIRE = 1, BTN_MISSILE = 2, BTN_EVADE = 4, BTN_BOOST = 8, BTN_CLOAK = 16, BTN_BATTERY = 32, BTN_ORDER = 64, BTN_RESET = 128;
    public static final int RUNNING = 0, TEAM0_WON = 1, TEAM1_WON = 2, DRAW = 3;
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
        /** The survival upgrade picked (1 to 3), and the wave it was offered after. */
        public int pick, pickWave;
        /** How long ago the missile and roll buttons were pressed. A press just too early still counts. */
        float missileAsk = 9, evadeAsk = 9;
        public boolean pressed(int b) { return (buttons & b) != 0 && (prev & b) == 0; }
        public boolean held(int b) { return (buttons & b) != 0; }
    }

    public static final class Slot {
        public String name; public int team; public Loadout loadout; public boolean bot;
        /** How good a bot is, as a difficulty, or -1 for the one the match is set to. */
        public int skill = -1;
        public Slot(String n, int t, Loadout l, boolean b) { name = n; team = t; loadout = l; bot = b; }
    }

    public static final class Ship {
        public int id, team; public String name; public Loadout loadout; public Stats st; public boolean bot, human; public int skill = -1;
        public final V3 pos = new V3(), vel = new V3(); public final Quat rot = new Quat();
        public final V3 netPos = new V3(), netVel = new V3(); public final Quat netRot = new Quat();
        public float yaw, pitch, bank, speed, throttle = 0.7f, hull, shield;
        /** How hot the guns are, 0 to 1, and the seconds left until cooked off guns work again. */
        public float heat, ventT, coolT;
        public float gunCd, missileCd, evadeCd, regenDelay, cloakT, cloakCd, fuel = 1, hitFlash, respawnT, boundaryT;
        public int ammo, evades, batteries, target = -1, kills, deaths, lives = -1, side;
        public float lockT; public boolean alive, active, boosting, ace;
        /** How its course is bending, smoothed, for leading a turning target. */
        final V3 bend = new V3(), lastVel = new V3();
        float overRate; public float over; // An interceptor's roll away from level, on top of its bank. Only from flying straight up or down.
        public float kickYaw, kickPitch; // What is left of the last knock
        public float crashT, knockT; // Seconds until another crash counts, and of drifting after being thrown back
        /** For a person: the one computer pilot allowed to lock on to them now, or -1, and how long until another may try. */
        public int hunter = -1; public float calmT; float huntT, huntPeak;
        public float lockHeld; // How long its lock has been complete
        public float rollT, rollDir = 1, evadeRegen, streakT; public int streak;
        public final Input in = new Input();
        /** For the table after the match: shots fired and landed, damage done, the most kills in one life, and flags captured or seconds on the hill. */
        public int shots, hits, bestStreak, killsThisLife; public float dealt, goals;
        /** Survival upgrades taken, by kind, and the last wave one was taken after. */
        public final int[] perks = new int[Data.PERKS]; public int perkWave, twist; public float reload; // Seconds toward the next missile
        public void refit() { st = new Stats(loadout, perks, twist); }
        // Bot brain state
        public float thinkT, aim = 1, dodgeT, dodgeX, dodgeY, extendT, jinkT, jinkX, jinkY, breakT, chasedT; public int goal = -1, watched = -1; public final V3 seenVel = new V3();
        public final V3 extendDir = new V3(), breakDir = new V3();
        /** The name shown to players. Aces get one of their own. */
        public String label() { return ace ? "ACE " + ACES[id % ACES.length] : name; }
        public boolean cloaked() { return cloakT > 0; }
        public void setLoadout(Loadout l) { loadout = l; refit(); }
        public boolean loadout_fighter() { return loadout.fighter; }
    }

    public static final class Bolt { public final V3 pos = new V3(), vel = new V3(); public float life, dmg; public int team, owner, kind; }

    public static final class Missile {
        public int id, target, owner, team, kind; public final V3 pos = new V3(), vel = new V3(); public final V3 netPos = new V3();
        public float life, dmg, blast;
    }

    public static final int B_GENERATOR = 0, B_TURRET = 1, B_CORE = 2, B_TRANSPORT = 3, B_HULL = 4, B_FRIGATE = 5, B_CAPITAL = 6, B_ENGINE = 7, B_REACTOR = 8;
    public static final class Body {
        public int id, kind, team; public final V3 pos = new V3(), vel = new V3(); public final Quat rot = new Quat();
        public float radius, hp, maxHp, cd; public boolean alive = true; public String name;
        /** Parts of a dreadnought hang off it: the id of the hull they belong to, and where on it they sit. */
        public int parent = -1; public final V3 local = new V3();
        /** A guarded reactor or core can't be hurt or locked. */
        public boolean guarded;
        /** Dreadnought hulls: heading, speed, time left once the reactor goes, and time since it broke up. */
        public float yaw, speed, dyingT = -1, deadT = 99; int dyingBy = -1;
        /** Seconds left of its arrival, when it comes out of a jump. It only changes how it is drawn. */
        public float arriveT;
        /** What it is made of, for flying and shooting into it, or null if a ball of its radius will do. See Hulls. */
        float[][] solids; float reach;
        public boolean destructible() { return kind != B_HULL && kind != B_CAPITAL; }
        public boolean targetable() { return alive && destructible() && !guarded; }
    }

    public static final class Rock { public final V3 pos = new V3(); public final Quat rot = new Quat(); public float radius; public int kind, shape; }

    public static final int EV_SHOT = 0, EV_BOOM = 1, EV_HIT = 2, EV_LAUNCH = 3, EV_FLARE = 4, EV_KILL = 5, EV_BLAST = 6, EV_LIGHTNING = 7, EV_FLAG = 8, EV_ORDER = 9, EV_HILL = 10, EV_ROUND = 11;
    public static final class Event { public int seq, type, a, b; public float x, y, z, vx, vy, vz; }

    public static final class Config {
        public int mode = MODE_TDM, env, mission, difficulty = 1; public long seed = 7; public ArrayList<Slot> roster = new ArrayList<>();
        public int scoreLimit = 15; public float timeLimit = 480;
        /** The daily patrol: a mission that is not in the campaign, and the day's twist. */
        public Mission custom; public int twist;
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
    /** Points for the daily patrol: what the player shot down. */
    public int points;
    private final Random rng;
    private int firstEnemyPool = 0, enemyPool = 0;

    public World(Config c, boolean authoritative) {
        cfg = c; this.authoritative = authoritative;
        mission = c.mode != MODE_CAMPAIGN ? null : c.custom != null ? c.custom : Data.MISSIONS[c.mission];
        env = Data.ENVS[mission != null ? mission.env : c.env];
        rng = new Random(c.seed);
        timeLeft = c.mode == MODE_DUEL ? ROUND_TIME : c.timeLimit;
        buildEnvironment();
        for (Slot s : c.roster) { Ship o = addShip(s.name, s.team, s.loadout, s.bot); if (s.bot && s.skill >= 0) { o.skill = s.skill; o.aim = Data.DIFF_ENEMY_AIM[s.skill]; } }
        int humans = ships.size();
        buildMode(humans);
        for (Ship s : ships) if (s.active) spawn(s, true);
    }

    public Ship addShip(String name, int team, Loadout l, boolean bot) {
        Ship s = new Ship();
        s.id = ships.size(); s.name = name; s.team = team; s.bot = bot; s.human = !bot; s.active = true; s.twist = cfg.twist;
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
        b.solids = Hulls.of(kind, radius); if (b.solids != null) b.reach = Hulls.reach(b.solids);
        bodies.add(b);
        return b;
    }

    private void buildMode(int fixed) {
        switch (cfg.mode) {
            case MODE_CAMPAIGN: buildMission(); break;
            case MODE_SURVIVAL:
                objectiveText = "Survive the waves together";
                reservePool(14);
                addCapital(true, 0); // Waits out of sight for every fifth wave.
                break;
            case MODE_CTF:
                float d = env.arena * .62f;
                flagBase[0].set(0, groundOffset(0, d) + 70, d); flagBase[1].set(0, groundOffset(0, -d) + 70, -d);
                flagPos[0].set(flagBase[0]); flagPos[1].set(flagBase[1]);
                objectiveText = "Bring their flag to your base";
                break;
            case MODE_KOTH: objectiveText = "Hold the hill alone to score"; break;
            case MODE_DUEL: objectiveText = "One life a round. First to three."; break;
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
            b.vel.set(16, 0, 0); b.rot.set(Quat.axis(0, 1, 0, (float) -Math.PI / 2)); // Nose first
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
            float rr = a * .42f;
            float x = (float) Math.cos(t) * rr, z = (float) Math.sin(t) * rr;
            float y = env.ground ? height(x, z) + 12 : 20 - i * 12;
            float hp = 60;
            if (env.station) { // On the roofs of the forts around the citadel, spread as evenly as there are guns for.
                double f = Math.round(i * 8f / m.turrets) * Math.PI / 4;
                x = (float) Math.cos(f) * 260; z = (float) Math.sin(f) * 260; y = 61.5f;
                if (m.objective == Data.OBJ_CORE_RUN) hp = 160; // These carry the core's shield.
            }
            addBody(B_TURRET, 1, x, y, z, 12, hp, "TURRET " + (i + 1));
        }
        for (int i = 0; i < m.frigates; i++) {
            Body b = addBody(B_FRIGATE, 1, a * .35f * (i == 0 ? 1 : -1), 40, a * .3f * (i == 0 ? -1 : 1), 60, 900, "FRIGATE " + (i + 1));
            b.vel.set(i == 0 ? -5 : 5, 0, 3); b.rot.set(Quat.axis(0, 1, 0, (float) Math.atan2(-b.vel.x, -b.vel.z)));
        }
        for (int i = 0; i < m.capitals; i++) addCapital(false, i * 3.1416f + 2.4f);
        if (m.objective == Data.OBJ_CORE_RUN) addBody(B_CORE, 1, 0, 205, 0, 34, 900, "CORE").guarded = coreTurrets() > 0;
        comm("VARGA: " + m.brief);
    }

    public void comm(String s) { comm.add(s); commSeq++; if (comm.size() > 8) comm.remove(0); }

    /** Terrain height for ground environments. */
    public float height(float x, float z) {
        return -140 + 75 * (float) (Math.sin(x * .0041 + 1) * Math.cos(z * .0033))
            + 42 * (float) Math.sin(x * .011 + z * .007) + 18 * (float) (Math.sin(x * .031) * Math.cos(z * .027));
    }

    // ---- Dreadnoughts -----------------------------------------------------------------------
    /** Meters per unit of the dreadnought's plans: the boxes below, its parts, and its model in render.Capital. */
    public static final float CAP_SCALE = 2.5f;
    /**
     * The hull as boxes, middle x, y, z and half sizes, in plan units. Bow toward -Z. Two ridges along the top leave a
     * trench down the middle, 105 meters wide, that ends at the tower. The reactor sits in front of it.
     */
    public static final float[][] CAP_BOXES = {
        {0, -5, 0, 40, 7, 200}, {0, -16.5f, 0, 36, 4.5f, 198}, {0, -25.5f, 0, 31, 4.5f, 198},   // The hull: an armored belt over a belly that slopes in
        {-30, 13, 0, 9, 11, 170}, {30, 13, 0, 9, 11, 170},                                        // The ridges either side of the trench
        {-28, -6, -226, 10, 7, 26}, {28, -6, -226, 10, 7, 26},                                    // The jaws ahead of the bow
        {0, 14, 182, 28, 16, 14}, {0, 45, 184, 17, 15, 11},                                       // The tower
        {-45, -6, 143, 5.5f, 4, 54}, {45, -6, 143, 5.5f, 4, 54}, {-56, -6, 153, 6, 3.5f, 44}, {56, -6, 153, 6, 3.5f, 44}, {-66, -6, 165, 5, 3, 32}, {66, -6, 165, 5, 3, 32}, {-75, -6, 178, 5, 2.4f, 20}, {75, -6, 178, 5, 2.4f, 20}, // The stern wings
        {-40, -6, 62, -62, -6, 114, 2.4f}, {40, -6, 62, 62, -6, 114, 2.4f}, {-62, -6, 114, -86, -6, 171, 1.8f}, {62, -6, 114, 86, -6, 171, 1.8f}, // Their leading edges
        {0, -33, 14, 6, 3, 124}, {0, -38, 168, 2.5f, 8, 30}, {0, -54, 184, 2, 8, 15},             // The keel and the fin under the stern
        {0, 3.2f, -31, 3.6f, 1.2f, 160},                                                          // The spine along the trench floor
        {0, 30.5f, -160, 22, 2.5f, 1.2f}, {0, 30.5f, -118, 22, 2.5f, 1.2f}, {0, 30.5f, -76, 22, 2.5f, 1.2f}, {0, 30.5f, -28, 22, 2.5f, 1.2f}, {0, 30.5f, 28, 22, 2.5f, 1.2f}, {0, 30.5f, 76, 22, 2.5f, 1.2f}, {0, 30.5f, 108, 22, 2.5f, 1.2f}, // The ribs over it
        {-47, -5, -52, 7, 5, 58}, {47, -5, -52, 7, 5, 58},                                        // The gun decks along the flanks
        {-31, 33, 154, 6, 9, 9}, {31, 33, 154, 6, 9, 9},                                          // The two lesser towers
        {0, -38, -10, 15, 6, 42}, {0, -21, -222, 3, 3, 26},                                       // The hangar under the belly, and the gun under the bow
        {-26, -14, 201, 14, 14, 4}, {0, -14, 201, 14, 14, 4}, {26, -14, 201, 14, 14, 4},          // The cowls around the engines
        {0, 17, 166, 18, 18, 3}, {0, 3.6f, 142, 6, 2, 14}, {0, 38, 184, 20, 8, 12},               // The ring behind the reactor, the pipes into it, and the tower's middle
        {-30, 10, -174, 8, 8, 4}, {30, 10, -174, 8, 8, 4}, {-37, -7, -210, 3, 3, 18}, {37, -7, -210, 3, 3, 18}, // The front of the ridges, and the outside of the jaws
        {-82, 0, 185, 2.5f, 5, 12}, {82, 0, 185, 2.5f, 5, 12}, {-86, 9, 192, 2.5f, 5, 8}, {86, 9, 192, 2.5f, 5, 8}, {-81.5f, -12, 186, 2, 5, 11}, {81.5f, -12, 186, 2, 5, 11}, // The fins on the wingtips
        // What sticks out of it, as rods (see Hulls).
        {20f, 38f, 184f, 34f, 52f, 193f, 2f}, {-20f, 38f, 184f, -34f, 52f, 193f, 2f}, {34f, 52f, 193f, 44.6f, 75f, 201f, 1.4f}, {-34f, 52f, 193f, -44.6f, 75f, 201f, 1.4f}, {8f, 57f, 188f, 12f, 81f, 198f, 1.1f}, {-8f, 57f, 188f, -12f, 81f, 198f, 1.1f}, // The tower's horns and crown
        {83f, -6f, 185f, 4f, 1.6f, 14f}, {-83f, -6f, 185f, 4f, 1.6f, 14f}, {80f, -5f, 184f, 89.6f, 15f, 195.5f, 2.4f}, {-80f, -5f, 184f, -89.6f, 15f, 195.5f, 2.4f}, {80f, -7f, 185f, 85.8f, -21f, 195f, 2f}, {-80f, -7f, 185f, -85.8f, -21f, 195f, 2f}, // The wingtips
        {28f, -5f, -250f, 28f, -5f, -265f, 1.6f}, {-28f, -5f, -250f, -28f, -5f, -265f, 1.6f}, {37f, -4f, -206f, 51.6f, -2f, -196f, 2.2f}, {-37f, -4f, -206f, -51.6f, -2f, -196f, 2.2f}, {37f, -8f, -200f, 45.6f, -12.6f, -193f, 1.6f}, {-37f, -8f, -200f, -45.6f, -12.6f, -193f, 1.6f}, {20.5f, 2f, -196f, 19.5f, 14.5f, -194.5f, 1.5f}, {-20.5f, 2f, -196f, -19.5f, 14.5f, -194.5f, 1.5f}, // The jaws' tips, barbs and tusks
        {0, 57, 188, 0, 80, 196, 2.5f}, {0, 80, 196, 0, 99, 202, 1.2f}, {0, 33, -160, 0, 39.6f, -158.1f, .8f}, {0, 33, -118, 0, 39.6f, -116.1f, .8f}, {0, 33, -76, 0, 39.6f, -74.1f, .8f}, {0, 33, -28, 0, 39.6f, -26.1f, .8f}, {0, 33, 28, 0, 39.6f, 29.9f, .8f}, {0, 33, 76, 0, 39.6f, 77.9f, .8f}, {0, 33, 108, 0, 39.6f, 109.9f, .8f}, // The mast over the tower, and the fins on the ribs
    };
    public static final int CAP_ENGINES = 3;
    public static final float ARRIVE = 1.4f;
    private static final float CAP_CIRCLE = 480, CAP_SPEED = 16;
    public static final float[][] CAP_TURRETS = {{-30, 29, -140}, {30, 29, -140}, {-30, 29, -50}, {30, 29, -50}, {-30, 29, 50}, {30, 29, 50}, {-30, 29, 130}, {30, 29, 130},
        {-47, 2.5f, -84}, {47, 2.5f, -84}, {-47, 2.5f, -20}, {47, 2.5f, -20}, {0, -38, -90}, {0, -38, 70}};
    public static final float CAP_GUN = 15; // How big those are, in meters

    private float capHeight() { return env.ground ? 260 : env.station ? 330 : 40; }

    /** Puts a dreadnought on its slow circle around the arena. A dormant one is only a promise until wakeCapital. */
    private void addCapital(boolean dormant, float angle) {
        final float y = capHeight();
        for (int i = rocks.size() - 1; i >= 0; i--) { // Clear its lane.
            Rock r = rocks.get(i);
            float out = (float) Math.sqrt(r.pos.x * r.pos.x + r.pos.z * r.pos.z);
            if (out > 280 - r.radius && out < 830 + r.radius && Math.abs(r.pos.y - y) < 130 + r.radius) rocks.remove(i);
        }
        Body h = addBody(B_CAPITAL, 1, 0, y, 0, 230 * CAP_SCALE, 1, "DREADNOUGHT");
        for (int i = 0; i < CAP_ENGINES; i++) part(h, B_ENGINE, -26 + 26 * i, -14, 206, 13 * CAP_SCALE, 420, "ENGINE " + (i + 1));
        part(h, B_REACTOR, 0, 17, 148, 13 * CAP_SCALE, 1300, "REACTOR").guarded = true;
        for (int i = 0; i < CAP_TURRETS.length; i++) part(h, B_TURRET, CAP_TURRETS[i][0], CAP_TURRETS[i][1], CAP_TURRETS[i][2], CAP_GUN, 70, "FLAK " + (i + 1));
        placeCapital(h, angle);
        if (dormant) for (Body b : bodies) if (b == h || b.parent == h.id) b.alive = false;
    }
    private Body part(Body h, int kind, float x, float y, float z, float r, float hp, String name) {
        Body b = addBody(kind, 1, 0, 0, 0, r, hp, name);
        b.parent = h.id; b.local.set(x * CAP_SCALE, y * CAP_SCALE, z * CAP_SCALE);
        return b;
    }
    private void placeCapital(Body h, float angle) {
        h.yaw = angle; h.rot.set(Quat.axis(0, 1, 0, angle)); h.speed = CAP_SPEED;
        h.pos.set(h.rot.right().times(CAP_CIRCLE)).y = capHeight();
        for (Body b : bodies) if (b.parent == h.id) b.pos.set(h.pos.plus(h.rot.rot(b.local)));
    }
    public Body capital() { for (Body b : bodies) if (b.kind == B_CAPITAL) return b; return null; }
    private boolean capitalAlive() { Body c = capital(); return c != null && c.alive; }

    /** Brings the waiting dreadnought into a survival wave, whole again and tougher each time. */
    private void wakeCapital() {
        Body h = capital();
        if (h == null) return;
        float tough = 1 + .2f * (wave / 5f - 1);
        h.dyingT = -1; h.alive = true; h.hp = 1;
        for (Body b : bodies) if (b.parent == h.id) { b.alive = true; b.hp = Math.min(30000, b.maxHp * tough); b.cd = 2; }
        // It arrives where it has the most room, not on top of anyone.
        float best = -1, at = 0, turn = rng.nextFloat() * 6.28f;
        for (int i = 0; i < 12; i++) {
            placeCapital(h, turn + i * .5236f);
            float room = 1e9f;
            for (Ship s : ships) if (s.alive && s.team == 0) room = Math.min(room, hullDistance(h, s.pos));
            if (room > best) { best = room; at = h.yaw; }
        }
        placeCapital(h, at);
        h.arriveT = ARRIVE;
        comm("VARGA: Dreadnought! Take out its engines and the reactor shield drops. Then hit the reactor, at the end of the trench.");
    }

    /**
     * How a sphere touches one of the big things: the way out in world space and how far, as {x, y, z, depth}. Null
     * when it doesn't. Only for bodies that have solids.
     */
    public float[] hullTouch(Body h, V3 p, float r) { return touch(h.solids, h.reach, CAP_SCALE, h.pos, h.rot, p, r); }
    private float[] yardTouch(Rock k, V3 p, float r) { return touch(Hulls.YARD[k.shape], YARD_REACH[k.shape], k.radius * Hulls.YARD_SCALE, k.pos, k.rot, p, r); }
    private static final float[] YARD_REACH = {Hulls.reach(Hulls.YARD[0]), Hulls.reach(Hulls.YARD[1]), Hulls.reach(Hulls.YARD[2])};
    /** The solids of something at pos, turned by rot, with scale meters to a unit. */
    private static float[] touch(float[][] solids, float reach, float scale, V3 pos, Quat rot, V3 p, float r) {
        float far = reach * scale + r;
        if (p.dist2(pos) > far * far) return null;
        float[] t = Hulls.touch(solids, rot.conj().rot(p.minus(pos)).times(1 / scale), r / scale);
        if (t == null) return null;
        V3 n = rot.rot(t[0], t[1], t[2]);
        return new float[]{n.x, n.y, n.z, t[3] * scale};
    }
    /** Whether something small going from a to b runs into the solids. It moves a few meters a step, so checking the middle and the end is enough. */
    private boolean strikes(Body h, V3 a, V3 b) { return hullTouch(h, new V3((a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2), 1.5f) != null || hullTouch(h, b, 1.5f) != null; }

    /** Moves a dreadnought and carries its parts along. Runs on clients too; the host's snapshots correct any drift. */
    private void stepCapital(Body h) {
        if (h.arriveT > 0) h.arriveT -= DT;
        int engines = 0;
        for (Body b : bodies) if (b.parent == h.id && b.kind == B_ENGINE && b.alive) engines++;
        float want = h.dyingT >= 0 ? 0 : CAP_SPEED * engines / CAP_ENGINES;
        h.speed += (want - h.speed) * DT * .4f;
        h.yaw += h.speed / CAP_CIRCLE * DT;
        h.rot.set(Quat.axis(0, 1, 0, h.yaw));
        h.vel.set(h.rot.forward().times(h.speed));
        h.pos.addScaled(h.vel, DT);
        for (Body b : bodies) if (b.parent == h.id) {
            b.pos.set(h.pos.plus(h.rot.rot(b.local))); b.rot.set(h.rot); b.vel.set(h.vel);
            if (b.kind == B_REACTOR) b.guarded = engines > 0;
        }
        if (!authoritative || h.dyingT < 0) return;
        // The reactor has gone. Fires run along the hull for a few seconds, then it breaks in two.
        float before = h.dyingT;
        h.dyingT -= DT;
        if ((int) (before * 3.2f) != (int) (h.dyingT * 3.2f)) {
            V3 p = h.pos.plus(h.rot.rot((rng.nextFloat() - .5f) * 80 * CAP_SCALE, (rng.nextFloat() * 50 - 20) * CAP_SCALE, (rng.nextFloat() - .5f) * 380 * CAP_SCALE));
            emit(EV_BOOM, -1, 90 + rng.nextInt(90), p.x, p.y, p.z, 0, 0, 0);
        }
        if (h.dyingT >= 0) return;
        h.alive = false; h.hp = 0;
        for (Body b : bodies) if (b.parent == h.id) b.alive = false;
        for (int i = -2; i <= 2; i++) { V3 p = h.pos.plus(h.rot.rot(0, 0, i * 80 * CAP_SCALE)); emit(EV_BOOM, -1, 255, p.x, p.y, p.z, 0, 0, 0); }
        emit(EV_KILL, h.dyingBy, BODY_ID + h.id, h.pos.x, h.pos.y, h.pos.z, 0, 0, 0);
        points += 1500;
        comm("VARGA: Dreadnought destroyed. Outstanding.");
        for (Ship s : ships) if (s.alive && hullDistance(h, s.pos) < 150) hurt(s, 60, -1, true);
    }
    /** Roughly how far a point is from the hull's long axis. */
    private static float hullDistance(Body h, V3 p) { V3 q = h.rot.conj().rot(p.minus(h.pos)); q.z -= V3.clamp(q.z, -200 * CAP_SCALE, 200 * CAP_SCALE); return q.len(); }

    // ---- Spawning -------------------------------------------------------------------------
    public void spawn(Ship s, boolean first) {
        float a = env.arena * (cfg.mode == MODE_DUEL ? .26f : .48f); // Duels start closer.
        float side = s.team == 0 ? 1 : -1;
        float z = side * a + (rng.nextFloat() - .5f) * 100;
        float x = (s.id % 6 - 2.5f) * 45 + (rng.nextFloat() - .5f) * 16;
        float y = (s.id % 3) * 30 - 30 + (rng.nextFloat() - .5f) * 16;
        if (env.ground) y = height(x, z) + 170 + (s.id % 3) * 30;
        else if (env.station) y = 80 + y;
        s.pos.set(x, y, z);
        Body big = capital();
        for (int i = 0; i < 8 && big != null && big.alive && hullDistance(big, s.pos) < 260; i++) s.pos.y += s.pos.y >= big.pos.y || env.ground ? 70 : -70; // Clear of a dreadnought
        s.netPos.set(s.pos);
        s.yaw = side > 0 ? 0 : (float) Math.PI; // Team 0 faces -Z toward the enemy.
        s.pitch = 0; s.bank = 0; s.over = s.overRate = 0; s.kickYaw = s.kickPitch = 0;
        s.rot.set(Quat.yawPitchBank(s.yaw, 0, 0)); s.netRot.set(s.rot);
        s.speed = s.st.speed * .7f; s.vel.set(s.rot.forward().times(s.speed)); s.netVel.set(s.vel);
        s.hull = s.st.hull; s.shield = s.st.shield; s.ammo = s.st.ammo; s.evades = s.st.evades; s.batteries = s.st.batteries;
        s.alive = true; s.fuel = 1; s.cloakT = 0; s.cloakCd = 0; s.lockT = 0; s.target = -1; s.boundaryT = s.knockT = 0; s.throttle = .7f;
        s.in.missileAsk = s.in.evadeAsk = 9; s.reload = 0; s.heat = s.ventT = s.coolT = 0;
        s.hunter = -1; s.calmT = Data.DIFF_CALM[cfg.difficulty] * .6f; s.lockHeld = 0;
        s.rollT = 0; s.evadeRegen = 0; s.streak = 0; s.streakT = 0; s.killsThisLife = 0; s.ace = false; s.jinkT = 0; s.breakT = 0; s.chasedT = 0;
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
                if (cfg.mode == MODE_SURVIVAL && wave > 6) { // Upgraded pilots need tougher company.
                    s.aim = Math.min(1.15f, s.aim + .02f * (wave - 6)); s.hull *= 1 + .06f * (wave - 6);
                }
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
    /** The ships in the order they did best: by what wins the mode, then kills, then damage. */
    public ArrayList<Ship> standings() {
        ArrayList<Ship> list = new ArrayList<>();
        for (Ship s : ships) if (s.active && (s.team == 0 || cfg.mode != MODE_CAMPAIGN && cfg.mode != MODE_SURVIVAL)) list.add(s);
        java.util.Collections.sort(list, new java.util.Comparator<Ship>() {
            @Override public int compare(Ship a, Ship b) {
                if ((int) a.goals != (int) b.goals) return (int) b.goals - (int) a.goals;
                if (a.kills != b.kills) return b.kills - a.kills;
                if ((int) a.dealt != (int) b.dealt) return (int) b.dealt - (int) a.dealt;
                return a.deaths != b.deaths ? a.deaths - b.deaths : a.id - b.id;
            }
        });
        return list;
    }

    public void step() {
        tick++;
        time += DT;
        for (int i = 0; i < ships.size(); i++) {
            Ship s = ships.get(i);
            // A knock or a respawn is not a turn.
            float jump = s.vel.dist(s.lastVel) / DT, k = .12f;
            if (jump < 450) { s.bend.x += ((s.vel.x - s.lastVel.x) / DT - s.bend.x) * k; s.bend.y += ((s.vel.y - s.lastVel.y) / DT - s.bend.y) * k; s.bend.z += ((s.vel.z - s.lastVel.z) / DT - s.bend.z) * k; }
            s.lastVel.set(s.vel);
        }
        for (int i = 0; i < ships.size(); i++) {
            Ship s = ships.get(i);
            if (!s.active) continue;
            if (!s.alive) {
                if (authoritative && s.respawnT > 0) { s.respawnT -= DT; if (s.respawnT <= 0 && s.lives != 0) spawn(s, false); }
                continue;
            }
            if (authoritative && s.bot) Bot.think(this, s, DT);
            if (authoritative || s.human) flight(s, DT);
            if (authoritative) combat(s, DT); else if (s.ventT > 0) s.ventT = Math.max(0, s.ventT - DT);
            s.in.prev = s.in.buttons;
        }
        if (authoritative) ram();
        stepBodies();
        if (cfg.mode == MODE_KOTH) stepHill();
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
     * The combat zone is a box around the middle of the arena: this far out along x, y and z. Its sides are solid.
     * Over ground the floor is the ground itself, and the ceiling is a little higher.
     */
    public float[] zone() { if (zone == null) zone = new float[]{env.arena, env.arena + (env.ground ? 150 : 0), env.arena}; return zone; }
    private float[] zone;

    /** Runs flight physics. Clients also use it to predict their own ship. */
    public void flight(Ship s, float dt) {
        Input in = s.in;
        float inPitch = in.pitch, inRoll = in.roll;
        if (s.boundaryT > 0) s.boundaryT -= dt;
        if (s.knockT > 0) s.knockT -= dt;
        float turn = s.st.turn, kick = Math.min(1, dt * 8); // What a knock still has left to turn the nose, spread over a quarter of a second.
        if (!s.loadout_fighter()) {
            float want = V3.clamp(inRoll, -1, 1) * 1.05f;
            s.bank += (want - s.bank) * Math.min(1, dt * 4.5f);
            if (!s.bot) { steerLevel(s, V3.clamp(inPitch, -1, 1) * turn * .8f * dt, (float) Math.sin(s.bank) * turn * 1.15f * dt, kick, dt); }
            else {
            // Heading turns around the vertical, which swings the nose less the steeper the climb. Make up for it, so a
            // full turn is the same turn at any climb angle.
            s.yaw -= (float) Math.sin(s.bank) * turn * 1.15f * dt / Math.max(.45f, (float) Math.cos(s.pitch)) - s.kickYaw * kick;
            s.pitch = V3.clamp(s.pitch + V3.clamp(inPitch, -1, 1) * turn * .8f * dt + s.kickPitch * kick, -1.4f, 1.4f);
            s.rot.set(Quat.yawPitchBank(s.yaw, s.pitch, s.bank));
            }
        } else {
            Quat r = s.rot.mul(Quat.axis(0, 1, 0, s.kickYaw * kick)).mul(Quat.axis(1, 0, 0, V3.clamp(inPitch, -1, 1) * turn * dt + s.kickPitch * kick)).mul(Quat.axis(0, 0, 1, -V3.clamp(inRoll, -1, 1) * s.st.roll * dt));
            s.rot.set(r.normalize());
        }
        if (s.crashT > 0) s.crashT -= dt;
        s.kickYaw *= 1 - kick; s.kickPitch *= 1 - kick;
        s.throttle += (V3.clamp(in.throttle, 0, 1) - s.throttle) * Math.min(1, dt * 3);
        // Every ship can boost. It needs a little in the tank to start, then runs until empty.
        s.boosting = in.held(BTN_BOOST) && (s.boosting ? s.fuel > 0 : s.fuel > .15f);
        if (s.boosting) s.fuel = Math.max(0, s.fuel - dt / s.st.boostTime); else s.fuel = Math.min(1, s.fuel + dt / s.st.boostRegen);
        float target = s.st.speed * (.3f + .7f * s.throttle) * (s.boosting ? Data.BOOST : 1);
        s.speed += (target - s.speed) * Math.min(1, dt * (s.boosting ? 3.2f : 1.8f));
        if (s.rollT > 0) { // A barrel roll slides the ship about 20 meters along its wing.
            s.rollT -= dt;
            s.pos.addScaled(s.rot.right(), s.rollDir * 62 * (float) Math.sin(Math.PI * (1 - Math.max(0, s.rollT) / ROLL_TIME)) * dt);
        }
        V3 f = s.rot.forward();
        s.vel.lerpTo(f.times(s.speed), 1 - (float) Math.exp(-dt * 3.2f * (s.knockT > 0 ? 1 - s.knockT * 1.8f : 1))); // Thrown back by a wall or a ram, it drifts for a moment.
        s.pos.addScaled(s.vel, dt);
        if (s.hitFlash > 0) s.hitFlash -= dt * 3;
        collide(s);
    }

    /**
     * An interceptor in a person's hands. In ordinary flight it turns around the vertical, so the horizon stays level.
     * There is no "level" straight up or down, so the steeper it gets the more it turns the way it is facing instead,
     * and the stick always does the same thing on screen. Pull right through the vertical and it loops. Let go while
     * upside down and it rolls itself level.
     */
    private static void steerLevel(Ship s, float up, float right, float kick, float dt) {
        float c = (float) Math.cos(s.pitch), steep = V3.clamp((.45f - c) / .25f, 0, 1);
        float co = (float) Math.cos(s.over), so = (float) Math.sin(s.over), flat = right * (1 - steep);
        s.yaw += s.kickYaw * kick - flat * co / Math.max(.45f, c);
        s.pitch += s.kickPitch * kick - flat * so;
        Quat q = Quat.yawPitchBank(s.yaw, s.pitch, s.over).mul(Quat.axis(0, 1, 0, -right * steep)).mul(Quat.axis(1, 0, 0, up));
        level(s, q);
        boolean rollOut = s.over != 0 && (Math.abs(s.over) < 1.6f || Math.abs(s.in.pitch) < .3f);
        float most = 4.5f * V3.clamp((float) Math.cos(s.pitch) / .45f, 0, 1);
        s.overRate += ((rollOut ? V3.clamp(s.over * 6, -most, most) : 0) - s.overRate) * Math.min(1, dt * 12);
        s.over -= s.overRate * dt;
        if (rollOut && Math.abs(s.over) < .0005f && Math.abs(s.overRate) < .01f) s.over = s.overRate = 0;
        s.rot.set(Quat.yawPitchBank(s.yaw, s.pitch, s.bank + s.over));
    }
    /** Reads heading, climb and roll away from level off a direction. */
    static void level(Ship s, Quat q) {
        V3 f = q.forward(), u = q.up();
        s.yaw = (float) Math.atan2(-f.x, -f.z); s.pitch = (float) Math.asin(V3.clamp(f.y, -1, 1));
        Quat flat = Quat.yawPitchBank(s.yaw, s.pitch, 0);
        s.over = (float) Math.atan2(u.dot(flat.right()), u.dot(flat.up()));
    }

    private void collide(Ship s) {
        for (int i = 0; i < rocks.size(); i++) {
            Rock r = rocks.get(i);
            if (r.kind == 1) { float[] t = yardTouch(r, s.pos, SHIP_RADIUS); if (t != null) scrape(s, new V3(t[0], t[1], t[2]), t[3]); continue; }
            float d = r.radius * .9f + SHIP_RADIUS;
            if (s.pos.dist2(r.pos) < d * d) bounce(s, r.pos, d);
        }
        for (int i = 0; i < bodies.size(); i++) {
            Body b = bodies.get(i);
            if (!b.alive) continue;
            if (b.solids != null) {
                for (int k = 0; k < 2; k++) { // Twice, for a corner such as the one between a trench wall and its floor.
                    float[] t = hullTouch(b, s.pos, SHIP_RADIUS);
                    if (t == null) break;
                    scrape(s, new V3(t[0], t[1], t[2]), t[3]);
                }
                continue;
            }
            float d = b.radius + SHIP_RADIUS;
            if (s.pos.dist2(b.pos) < d * d) bounce(s, b.pos, d);
        }
        if (env.ground) {
            float h = height(s.pos.x, s.pos.z) + SHIP_RADIUS;
            if (s.pos.y < h) {
                s.pos.y = h + 2;
                s.vel.y = Math.abs(s.vel.y) + 40;
                deflect(s, new V3(0, 1, 0), .5f);
                if (authoritative) hurt(s, 30 * Math.max(.4f, s.speed / (140 * Data.PACE)), -1, false);
            }
        }
        float[] lim = zone();
        wall(s, s.pos.x, lim[0], 1, 0, 0); wall(s, s.pos.y, lim[1], 0, 1, 0); wall(s, s.pos.z, lim[2], 0, 0, 1);
    }

    /**
     * The sides of the combat zone. Flying into one throws the ship back, turns its nose and costs some hull. At a
     * shallow angle it only slides along.
     */
    private void wall(Ship s, float at, float lim, float x, float y, float z) {
        float deep = Math.abs(at) + SHIP_RADIUS - lim;
        if (deep <= 0) return;
        float in = at > 0 ? -1 : 1; V3 n = new V3(x * in, y * in, z * in);
        s.pos.addScaled(n, deep);
        float into = -s.vel.dot(n);
        if (into <= 0) return;
        boolean hard = into > .35f * s.vel.len() && into > 15;
        s.vel.addScaled(n, into * (hard ? 1.8f : 1.05f));
        deflect(s, n, hard ? .85f : .35f);
        if (!hard || s.crashT > 0) return;
        s.crashT = .6f; s.boundaryT = s.knockT = .5f; s.speed *= .5f;
        if (!authoritative) return;
        emit(EV_HIT, 4, s.id, s.pos.x - n.x * SHIP_RADIUS, s.pos.y - n.y * SHIP_RADIUS, s.pos.z - n.z * SHIP_RADIUS, -1, 0, 0);
        hurt(s, Math.min(25, into * .2f), -1, false);
    }
    /**
     * Ships are solid to each other. Two enemies that fly into each other both pay the same, and more the faster they
     * closed: about half a ship at cruising speed, all of it when both are boosting. Teammates only shove each other aside.
     */
    private void ram() {
        for (int i = 0; i < ships.size(); i++) for (int k = i + 1; k < ships.size(); k++) {
            Ship a = ships.get(i), b = ships.get(k);
            float r = a.team == b.team ? SHIP_RADIUS * 2 : RAM_REACH;
            if (!a.alive || !b.alive || !a.active || !b.active || a.pos.dist2(b.pos) >= r * r) continue;
            V3 n = a.pos.minus(b.pos); float d = n.len(); n = d > .01f ? n.times(1 / d) : a.rot.up();
            a.pos.addScaled(n, (r - d) / 2 + .05f); b.pos.addScaled(n, (d - r) / 2 - .05f);
            float closing = b.vel.minus(a.vel).dot(n);
            if (closing <= 0) continue;
            boolean hard = a.team != b.team && closing > 40;
            a.vel.addScaled(n, closing * (hard ? .75f : .55f)); b.vel.addScaled(n, -closing * (hard ? .75f : .55f));
            if (!hard || a.crashT > 0 && b.crashT > 0) continue;
            float dmg = 10 + closing * closing / 400;
            V3 at = b.pos.plus(n.times(SHIP_RADIUS));
            for (int j = 0; j < 2; j++) {
                Ship s = j == 0 ? a : b;
                knocked(s, j == 0 ? n : n.times(-1));
                emit(EV_HIT, 5, s.id, at.x, at.y, at.z, s.vel.x, s.vel.y, s.vel.z);
            }
            boolean endA = doomed(a, dmg), endB = doomed(b, dmg); // Settled first: the reward for the kill mustn't save the one who also dies.
            ramming = true; hurt(a, endA ? 9999 : dmg, b.id, false); hurt(b, endB ? 9999 : dmg, a.id, false); ramming = false;
        }
    }
    private static final float RAM_REACH = 15; // Between the middles of two enemies, about where their wings touch.
    private boolean ramming; // A kill right now is by ramming.
    private boolean doomed(Ship s, float d) { return s.hull + s.shield <= d * (cfg.twist == Daily.GLASS ? s.human ? 1.5f : 2 : 1); }
    private static void knocked(Ship s, V3 n) { s.crashT = .6f; s.knockT = .5f; s.speed *= .5f; deflect(s, n, .6f); }

    private boolean outside(V3 p) { float[] lim = zone(); return Math.abs(p.x) > lim[0] || Math.abs(p.y) > lim[1] || Math.abs(p.z) > lim[2]; }

    /**
     * Turns the nose away from something it ran into, just far enough to fly along it and never more than max. The turn
     * is spread over the next moments (see flight), and a new knock replaces the last one instead of adding to it, so
     * a ship that slides or bounces along a wall doesn't get thrown around.
     */
    private static void deflect(Ship s, V3 n, float max) {
        float into = (float) Math.asin(V3.clamp(-s.rot.forward().dot(n), -1, 1));
        if (into <= 0) return; // Already pointing away.
        float turn = Math.min(max, into + .05f), side = n.dot(s.rot.right()), up = s.loadout_fighter() ? n.dot(s.rot.up()) : n.y;
        if (side * side + up * up < .1f) side = side < 0 ? -1 : 1; // Head on: pick a side.
        float l = Math.max(Math.abs(side), Math.abs(up));
        s.kickYaw = -turn * side / l; s.kickPitch = turn * up / l;
    }

    /**
     * Touching something solid. A glancing touch slides along it and costs next to nothing. Flying straight in is a
     * crash: it stops you, and costs more the faster you went, up to everything you have at full boost.
     */
    private void scrape(Ship s, V3 n, float depth) {
        s.pos.addScaled(n, depth + .3f);
        float into = -s.vel.dot(n);
        if (into <= 0) return;
        boolean hard = into > .45f * s.vel.len();
        s.vel.addScaled(n, into * (hard ? 1.6f : 1.15f));
        if (hard) s.speed *= .4f;
        deflect(s, n, .35f);
        if (into <= 10) return;
        if (!hard) { if (authoritative) hurt(s, 1.5f, -1, false); return; }
        if (s.crashT > 0) return; // Still the same crash.
        s.crashT = .6f;
        if (!authoritative) return;
        emit(EV_HIT, 4, s.id, s.pos.x - n.x * SHIP_RADIUS, s.pos.y - n.y * SHIP_RADIUS, s.pos.z - n.z * SHIP_RADIUS, -1, 0, 0);
        hurt(s, 10 + into * into / 78, -1, false);
    }

    private void bounce(Ship s, V3 c, float d) {
        V3 n = s.pos.minus(c).norm();
        s.pos.set(c.plus(n.times(d + 1)));
        float into = -s.vel.dot(n);
        if (into > 0) s.vel.addScaled(n, into * 1.6f);
        s.speed *= .6f;
        deflect(s, n, .4f);
        if (authoritative && into > 10) hurt(s, Math.min(40, into * .35f), -1, false);
    }

    // ---- Combat ---------------------------------------------------------------------------
    private void combat(Ship s, float dt) {
        s.gunCd -= dt; s.missileCd -= dt; s.evadeCd -= dt; s.regenDelay -= dt; s.cloakT -= dt; s.cloakCd -= dt;
        if (s.regenDelay <= 0 && s.shield < s.st.shield) s.shield = Math.min(s.st.shield, s.shield + s.st.regen * dt);
        if (s.human) watchHunter(s, dt);
        updateLock(s, dt);
        Input in = s.in;
        heat(s, dt);
        if (in.held(BTN_FIRE) && s.gunCd <= 0 && s.ventT <= 0) fireGun(s);
        // A press a moment too early, just before the lock closes or a roll comes back, is remembered and carried out.
        in.missileAsk = in.pressed(BTN_MISSILE) ? 0 : in.missileAsk + dt; in.evadeAsk = in.pressed(BTN_EVADE) ? 0 : in.evadeAsk + dt;
        if (in.missileAsk < ASK || (s.bot && in.held(BTN_MISSILE))) { if (fireSecondary(s)) in.missileAsk = 9; }
        if (in.pressed(BTN_ORDER)) giveOrder(s);
        if (s.ammo < s.st.ammo) { s.reload += dt; if (s.reload >= reloadTime(s)) { s.ammo++; s.reload = 0; } } else s.reload = 0;
        if (in.evadeAsk < ASK && s.evades > 0 && s.evadeCd <= 0) {
            in.evadeAsk = 9;
            // A barrel roll toward the side being steered to. It shakes off missiles and anyone locking on.
            s.evades--; s.evadeCd = 1.1f; s.rollT = ROLL_TIME;
            s.rollDir = in.roll > .15f ? 1 : in.roll < -.15f ? -1 : -s.rollDir;
            emit(EV_FLARE, s.id, s.rollDir > 0 ? 1 : 0, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
            for (Missile m : missiles) if (m.target == s.id) m.target = -1;
            for (Ship o : ships) if (o.target == s.id) o.lockT = 0;
            calm(s, 1);
        }
        if (s.evades < s.st.evades) { s.evadeRegen += dt; if (s.evadeRegen >= s.st.evadeRegen) { s.evades++; s.evadeRegen = 0; } } else s.evadeRegen = 0;
        if (s.streakT > 0) { s.streakT -= dt; if (s.streakT <= 0) s.streak = 0; }
        if (in.pressed(BTN_CLOAK) && s.st.cloak && s.cloakCd <= 0) { s.cloakT = 6; s.cloakCd = 20; }
        if (in.pressed(BTN_BATTERY) && s.batteries > 0 && s.shield < s.st.shield) { s.batteries--; s.shield = s.st.shield; }
        if (cfg.mode == MODE_CTF) ctfShip(s);
    }

    /** How long an early press of the missile or roll button is remembered, in seconds. */
    private static final float ASK = .25f;

    // ---- Wingman orders ---------------------------------------------------------------------
    public static final int ORD_FREE = 0, ORD_ATTACK = 1, ORD_COVER = 2, ORD_REGROUP = 3;
    public static final String[] ORDER_NAMES = {"FREE", "ATTACK", "COVER ME", "REGROUP"};
    /** The standing order for each team's bots, who gave it, and the target of an attack order. */
    public final int[] order = new int[2], orderBy = {-1, -1}, orderTarget = {-1, -1};

    /** The first of a team's bots still flying: the one who answers on the radio. Null if there are none. */
    public Ship wingman(int team) { for (Ship s : ships) if (s.bot && s.active && s.alive && s.team == team && !s.name.startsWith("HOLLOW")) return s; return null; }

    /** Steps through the orders. Asking for an attack again with something new in the sights moves the attack there. */
    private void giveOrder(Ship s) {
        Ship w = wingman(s.team);
        if (w == null || !s.human) return;
        int t = s.team, next = (order[t] + 1) % 4;
        if (order[t] == ORD_ATTACK && s.target >= 0 && s.target != orderTarget[t]) next = ORD_ATTACK;
        if (next == ORD_ATTACK && s.target < 0) next = ORD_COVER;
        order[t] = next; orderBy[t] = s.id; orderTarget[t] = next == ORD_ATTACK ? s.target : -1;
        for (Ship o : ships) if (o.bot && o.team == t) o.thinkT = 0;
        emit(EV_ORDER, s.id, next, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
        comm(w.name + ": " + (next == ORD_ATTACK ? "On your target." : next == ORD_COVER ? "Covering you." : next == ORD_REGROUP ? "Forming up on you." : "Breaking off. Hunting on our own."));
    }

    /** Picks the enemy closest to the nose and winds up the missile lock while it stays near the crosshair. */
    private void updateLock(Ship s, float dt) {
        V3 f = s.rot.forward();
        int best = -1; float bestDot = .86f;
        for (int i = 0; i < ships.size(); i++) {
            Ship o = ships.get(i);
            if (!o.alive || o.team == s.team || o.cloaked()) continue;
            float d2 = o.pos.dist2(s.pos);
            if (d2 > 1500 * 1500) continue;
            float dot = o.pos.minus(s.pos).norm().dot(f);
            // People aim ahead of a target, at the box, which can bring the nose closer to someone else. It still counts.
            if (!s.bot && d2 < 800 * 800) { V3 at = intercept(s, o.id); if (at != null) dot = Math.max(dot, at.minus(s.pos).norm().dot(f)); }
            if (o.id == s.target) dot += .03f;
            if (dot > bestDot && !s.bot && hidden(s, o.id)) dot -= .08f; // Anyone in the open comes first.
            if (dot > bestDot) { bestDot = dot; best = o.id; }
        }
        for (int i = 0; i < bodies.size(); i++) {
            Body b = bodies.get(i);
            if (b.team == s.team || !b.targetable()) continue;
            V3 to = b.pos.minus(s.pos); if (to.len2() > 2000 * 2000) continue;
            float dot = to.norm().dot(f) - (b.parent >= 0 && b.kind == B_TURRET ? .015f : 0) + (BODY_ID + b.id == s.target ? .03f : 0);
            if (dot > bestDot && !s.bot && hidden(s, BODY_ID + b.id)) dot -= .08f;
            if (dot > bestDot) { bestDot = dot; best = BODY_ID + b.id; }
        }
        if (best != s.target) s.lockT = 0;
        s.target = best;
        float need = Data.SEC_LOCK[s.loadout.secondary] * s.st.lockScale;
        if (best >= 0 && need > 0 && s.ammo > 0) {
            V3 tp = targetPos(best);
            float dot = tp.minus(s.pos).norm().dot(f);
            Ship prey = s.bot && best < BODY_ID && ships.get(best).human ? ships.get(best) : null;
            if (prey != null) need *= Data.DIFF_LOCK[level(s)];
            // Timed from StarPagga footage: brackets close on a target inside the ring in roughly 0.5 to 1 second.
            if (s.lockT > 0 && hidden(s, best)) s.lockT = 0; // Something came between: the lock is gone.
            else if (dot > LOCK_CONE && tp.dist(s.pos) < 1300 && !hidden(s, best) && (prey == null || mayHunt(s, prey))) s.lockT = Math.min(1, s.lockT + dt / need);
            else s.lockT = Math.max(0, s.lockT - dt * 3); // Brackets fall away quickly, as in the original footage.
        } else s.lockT = 0;
        s.lockHeld = s.lockT >= 1 ? s.lockHeld + dt : 0;
    }

    // ---- Taking turns -----------------------------------------------------------------------
    // Left to themselves, every computer pilot in range would lock on to the same person at once, and again the moment
    // they shook one off. These make them take turns.
    /** Whether a computer pilot may go for a lock on a person. The first to ask when things are calm gets to. */
    private boolean mayHunt(Ship s, Ship prey) {
        if (prey.hunter == s.id) return true;
        if (prey.hunter >= 0 || prey.calmT > 0 || s.pos.dist(prey.pos) > 950) return false;
        for (Missile m : missiles) if (m.target == prey.id) return false;
        prey.hunter = s.id; prey.huntT = 0; prey.huntPeak = 0;
        return true;
    }
    /** Nobody goes for a lock on this person for a while: part of the full time for the difficulty. */
    private void calm(Ship prey, float part) { int l = level(prey.hunter >= 0 ? ships.get(prey.hunter) : null); prey.hunter = -1; prey.calmT = Math.max(prey.calmT, part * Data.DIFF_CALM[l]); }
    /** How good a computer pilot is: its own skill if it was given one, or the difficulty of the match. */
    int level(Ship s) { return s != null && s.bot && s.skill >= 0 ? s.skill : cfg.difficulty; }
    private void watchHunter(Ship prey, float dt) {
        if (prey.calmT > 0) prey.calmT -= dt;
        if (prey.hunter < 0) return;
        Ship h = ships.get(prey.hunter);
        prey.huntT += dt; prey.huntPeak = Math.max(prey.huntPeak, h.lockT);
        boolean lost = !h.alive || !h.active || h.team == prey.team || h.target != prey.id || h.lockT <= 0 && prey.huntT > .3f || h.lockHeld > 3;
        if (lost) { h.lockT = 0; calm(prey, prey.huntPeak > .3f ? .6f : .12f); } // Shaking one off early earns less of a break than a missile does.
    }
    /** Whether a computer pilot may shoot at a person now: only the closest few do. */
    boolean mayShoot(Ship s, Ship prey) {
        float d = s.pos.dist2(prey.pos); int closer = 0;
        for (Ship o : ships) if (o != s && o.bot && o.alive && o.active && o.team == s.team && o.goal == prey.id && o.pos.dist2(prey.pos) < d) closer++;
        return closer < Data.DIFF_GUNS[level(s)];
    }

    /** The enemy closest to a missile lock on s, or null. Its lockT says how close: 1 means it can fire. */
    public Ship lockingOn(Ship s) {
        Ship worst = null;
        for (int i = 0; i < ships.size(); i++) {
            Ship o = ships.get(i);
            if (o.alive && o.active && o.team != s.team && o.target == s.id && o.ammo > 0 && o.lockT > .1f && Data.SEC_LOCK[o.loadout.secondary] > 0 && (worst == null || o.lockT > worst.lockT)) worst = o;
        }
        return worst;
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

    /** Guns cool when they rest. Cooked off ones sit out their time, unless their pilot hits the reset. */
    private void heat(Ship s, float dt) {
        int g = s.loadout.gun;
        if (s.ventT > 0) {
            s.ventT -= dt;
            // The pilot's own phone times the tap, so that a slow connection can't spoil it.
            if (s.in.pressed(BTN_RESET) && Data.GUN_VENT[g] - s.ventT > .25f) s.ventT = 0;
            if (s.ventT <= 0) { s.ventT = 0; s.heat = 0; }
            return;
        }
        s.coolT -= dt;
        if (s.coolT <= 0) s.heat = Math.max(0, s.heat - dt / Data.GUN_COOL[g]);
    }
    /** Seconds since a ship's guns cooked off. */
    public static float ventAge(Ship s) { return Data.GUN_VENT[s.loadout.gun] - s.ventT; }
    /** Whether a tap right now would reset them. */
    public static boolean canReset(Ship s) {
        int g = s.loadout.gun; float t = ventAge(s) - Data.RESET_AT[g];
        return s.ventT > 0 && t >= 0 && t <= Data.RESET_FOR[g] + Data.RESET_LATE;
    }

    /** Seconds this ship needs to put one missile back on its racks. */
    public float reloadTime(Ship s) { return Data.SEC_RELOAD[s.loadout.secondary] * (cfg.twist == Daily.MISSILES ? .2f : 1); }

    /**
     * Where to point so that a shot fired now meets the target: a spot in space, or null if it can't catch up. Shots
     * carry the ship's own speed, so only the difference between the two matters.
     */
    public V3 intercept(Ship s, int target) {
        V3 r = targetPos(target).minus(s.pos), v = targetVel(target).minus(s.vel);
        float sp = Data.GUN_SPEED[s.loadout.gun], a = v.dot(v) - sp * sp, b = 2 * r.dot(v), c = r.dot(r);
        if (a > -1) return null;
        float t = (-b - (float) Math.sqrt(b * b - 4 * a * c)) / (2 * a);
        V3 at = r.plus(v.times(t));
        if (target < BODY_ID) { // A turning target: follow its arc, for as long as a turn is likely to last.
            Ship o = ships.get(target); float speed = o.vel.len();
            if (speed > 5) {
                V3 ahead = o.vel.times(1 / speed), side = o.bend.minus(ahead.times(o.bend.dot(ahead))); float pull = side.len(), rate = pull / speed;
                if (rate > .05f) {
                    side = side.times(1 / pull);
                    for (int i = 0; i < 4; i++) {
                        float h = Math.min(t, BEND_FOR), si = (float) Math.sin(rate * h), co = (float) Math.cos(rate * h);
                        float along = speed * (si / rate + (t - h) * co), over = speed * ((1 - co) / rate + (t - h) * si);
                        at = r.plus(ahead.times(along)).plus(side.times(over)).minus(s.vel.times(t)); t = at.len() / sp;
                    }
                }
            }
        }
        return s.pos.plus(at);
    }
    private static final float BEND_FOR = 1;
    /** Whether a hull, a rock or a hill stands between a ship's guns and a spot next to its target. */
    private boolean blocked(Ship s, int target, V3 at) {
        V3 way = at.minus(s.pos); float d = way.len(), stop = d - (target >= BODY_ID ? bodies.get(target - BODY_ID).radius : 0) - 4;
        if (stop < 1) return false;
        way = way.times(1 / d); V3 end = s.pos.plus(way.times(stop));
        for (Body b : bodies) if (b.alive && b.solids != null && BODY_ID + b.id != target && V3.segDist2(s.pos, end, b.pos) < 700 * 700) for (float k = 6; k <= stop; k += 6) if (hullTouch(b, s.pos.plus(way.times(k)), 1.5f) != null) return true;
        for (Body b : bodies) if (b.alive && b.solids == null && b.kind != B_CAPITAL && b.radius > 14 && BODY_ID + b.id != target && V3.segDist2(s.pos, end, b.pos) < b.radius * b.radius * .8f) return true;
        for (Rock r : rocks) {
            if (r.kind != 1) { if (V3.segDist2(s.pos, end, r.pos) < r.radius * r.radius * .8f) return true; }
            else if (V3.segDist2(s.pos, end, r.pos) < 4 * r.radius * r.radius) { // Its beams are thin: look closely, but only near it.
                float mid = r.pos.minus(s.pos).dot(way), reach = 2 * r.radius;
                for (float k = Math.max(2, mid - reach); k <= Math.min(stop, mid + reach); k += 2) if (yardTouch(r, s.pos.plus(way.times(k)), 1) != null) return true;
            }
        }
        if (env.ground) for (float k = 20; k < stop; k += 20) if (s.pos.y + way.y * k < height(s.pos.x + way.x * k, s.pos.z + way.z * k)) return true;
        return false;
    }
    /** Whether something solid stands between a ship and its target. No lock of any kind works through that. */
    public boolean hidden(Ship s, int target) { return blocked(s, target, targetPos(target)); }
    /** Whether the soft lock is on: shots bend toward this target, and nothing is in the way. Missiles have no say in it. */
    public boolean softLock(Ship s, int target) {
        if (assist(s, target) < Data.ASSIST[s.loadout.gun] * .2f) return false;
        return !hidden(s, target) && !blocked(s, target, intercept(s, target));
    }
    /** How strongly the gun assist would pull a shot toward a target, 0 to ASSIST. */
    public float assist(Ship s, int target) {
        if (s.bot) return 0;
        V3 at = intercept(s, target);
        if (at == null) return 0;
        V3 to = at.minus(s.pos); float d = to.len();
        if (d < 1 || d > Data.GUN_SPEED[s.loadout.gun] * Data.GUN_LIFE[s.loadout.gun]) return 0;
        float off = (float) Math.toDegrees(Math.acos(V3.clamp(to.dot(s.rot.forward()) / d, -1, 1)));
        if (s.loadout.has(Data.MOD_COMPUTER)) off *= .7f;
        return Data.ASSIST[s.loadout.gun] * V3.clamp((Data.ASSIST_FAR - off) / (Data.ASSIST_FAR - Data.ASSIST_NEAR), 0, 1);
    }
    /** The way a shot leaves the ship: straight ahead, or bent a little toward the enemy it nearly points at. */
    private V3 assisted(Ship s, V3 from) {
        V3 f = s.rot.forward();
        if (s.bot) return f;
        int best = -1; float pull = 0;
        if (targetAlive(s.target) && (s.target < BODY_ID || bodies.get(s.target - BODY_ID).radius < 40)) { pull = softLock(s, s.target) ? assist(s, s.target) : 0; if (pull > 0) best = s.target; } // The one with the box comes first.
        if (best < 0) for (Ship o : ships) if (o.alive && o.active && o.team != s.team && !o.cloaked()) { float k = assist(s, o.id); if (k > pull && softLock(s, o.id)) { pull = k; best = o.id; } }
        if (best < 0) for (Body b : bodies) if (b.team != s.team && b.targetable() && b.radius < 40) { float k = assist(s, BODY_ID + b.id); if (k > pull && softLock(s, BODY_ID + b.id)) { pull = k; best = BODY_ID + b.id; } }
        if (best < 0) return f;
        return f.times(1 - pull).plus(intercept(s, best).minus(from).norm().times(pull)).norm(); // From the barrel, so both sides meet at the target.
    }

    private void fireGun(Ship s) {
        int g = s.loadout.gun;
        int mounts = Data.SHIPS[s.loadout.ship].guns;
        s.gunCd = 1f / (Data.GUN_ROF[g] * Math.max(1, mounts / 2f) * s.st.gunRate); // Four mounts fire twice as fast as two.
        s.heat += s.gunCd / Data.GUN_HEAT[g]; s.coolT = Data.COOL_WAIT;
        if (s.heat > .999f) { s.heat = 1; s.ventT = Data.GUN_VENT[g]; }
        s.side = (s.side + 1) % Math.max(1, mounts);
        float[][] ends = Data.MUZZLES[Data.SHIPS[s.loadout.ship].shape];
        float[] end = ends[s.side % ends.length];
        V3 p = s.pos.plus(s.rot.rot(end[0], end[1], end[2]));
        V3 f = assisted(s, p);
        float sp = Data.GUN_SPEED[g];
        int n = g == Data.GUN_SCATTER ? 3 : 1;
        for (int i = 0; i < n; i++) {
            V3 dir = f;
            if (n > 1) dir = f.plus(s.rot.rot((i - 1) * .022f, (rng.nextFloat() - .5f) * .02f, 0)).norm();
            V3 v = dir.times(sp).plus(s.vel);
            shoot(p, v, Data.GUN_DMG[g] * s.st.gunDamage, Data.GUN_LIFE[g], s.team, s.id, g);
            if (state == RUNNING) s.shots++;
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

    private boolean fireSecondary(Ship s) {
        if (s.ammo <= 0 || s.missileCd > 0) return false;
        int k = s.loadout.secondary;
        if (k != Data.SEC_TORPEDO && (s.lockT < 1 || s.target < 0)) return false;
        s.ammo--; s.missileCd = k == Data.SEC_MISSILE ? .55f : 1.4f; s.lockT = 0; s.lockHeld = 0;
        if (s.bot && s.target >= 0 && s.target < BODY_ID && ships.get(s.target).human) calm(ships.get(s.target), 1);
        launch(s, k, 0);
        if (s.st.twin) launch(s, k, 3); // The second one of a pair is free.
        return true;
    }

    private void launch(Ship s, int k, float side) {
        Missile m = new Missile();
        m.id = nextMissileId++; m.owner = s.id; m.team = s.team; m.kind = k;
        m.target = k == Data.SEC_TORPEDO ? -1 : s.target;
        m.pos.set(s.pos.plus(s.rot.rot(side, -2, -5))); m.netPos.set(m.pos);
        m.vel.set(s.vel.plus(s.rot.forward().times(k == Data.SEC_TORPEDO ? 60 : 40)));
        m.life = k == Data.SEC_TORPEDO ? 9 : 7; m.dmg = Data.SEC_DMG[k]; m.blast = Data.SEC_BLAST[k];
        missiles.add(m);
        emit(EV_LAUNCH, s.id, k, m.pos.x, m.pos.y, m.pos.z, 0, 0, 0);
    }

    private final V3 boltFrom = new V3();
    private void stepBolts() {
        for (int i = bolts.size() - 1; i >= 0; i--) {
            Bolt b = bolts.get(i);
            boltFrom.set(b.pos);
            b.pos.addScaled(b.vel, DT);
            b.life -= DT;
            boolean dead = b.life <= 0;
            if (!dead) dead = boltHits(b, boltFrom);
            if (dead) { int last = bolts.size() - 1; bolts.set(i, bolts.get(last)); bolts.remove(last); }
        }
    }

    private boolean boltHits(Bolt b, V3 from) {
        for (int i = 0; i < rocks.size(); i++) {
            Rock r = rocks.get(i);
            if (r.kind == 1 ? yardTouch(r, b.pos, 1.5f) != null : b.pos.dist2(r.pos) < r.radius * r.radius) { if (authoritative) emit(EV_HIT, 0, 0, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0); return true; }
        }
        if (env.ground && b.pos.y < height(b.pos.x, b.pos.z)) return true;
        if (outside(b.pos)) { if (authoritative) emit(EV_HIT, 0, 0, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0); return true; }
        for (int i = 0; i < bodies.size(); i++) {
            Body o = bodies.get(i);
            if (!o.alive || o.kind == B_CAPITAL || (o.team == b.team && o.kind != B_HULL)) continue;
            if (o.solids != null ? strikes(o, from, b.pos) : V3.segDist2(from, b.pos, o.pos) < o.radius * o.radius) {
                if (authoritative) { if (!o.guarded) landed(b.owner); emit(EV_HIT, o.guarded ? 0 : 1, 0, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0); hurtBody(o, b.dmg, b.owner); }
                return true;
            }
        }
        for (int i = 0; i < bodies.size(); i++) {
            Body h = bodies.get(i);
            if (h.kind != B_CAPITAL || !h.alive || h.team == b.team) continue;
            if (strikes(h, from, b.pos)) { if (authoritative) emit(EV_HIT, 0, 0, b.pos.x, b.pos.y, b.pos.z, b.owner, 0, 0); return true; }
        }
        if (!authoritative) return false; // Clients get ship hits from the host.
        // Generous hit sphere: touch aiming is coarse. More so for people than for the computer.
        float reach = SHIP_RADIUS + (b.owner >= 0 && b.owner < ships.size() && ships.get(b.owner).human ? 5 : 3), r2 = reach * reach;
        for (int i = 0; i < ships.size(); i++) {
            Ship s = ships.get(i);
            if (!s.alive || s.team == b.team) continue;
            if (V3.segDist2(from, b.pos, s.pos) < r2) {
                landed(b.owner);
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
        if (victim.human && aiFire) return d * Data.DIFF_ENEMY_DMG[level(attacker)];
        if ((cfg.mode == MODE_CAMPAIGN || cfg.mode == MODE_SURVIVAL) && victim.team == 0 && aiFire) return d * Data.DIFF_ENEMY_DMG[cfg.difficulty];
        return d;
    }

    private void landed(int by) { if (state == RUNNING && by >= 0 && by < ships.size()) ships.get(by).hits++; }
    /** Notes damage done to the other side. Nothing counts once the match is over. */
    private void credit(int by, int team, float d) { if (state == RUNNING && by >= 0 && by < ships.size() && ships.get(by).team != team) ships.get(by).dealt += Math.max(0, d); }

    public void hurt(Ship s, float d, int by, boolean blast) {
        if (!s.alive) return;
        if (blast) d *= s.st.blastScale;
        if (cfg.twist == Daily.GLASS && d < 1000) d *= s.human ? 1.5f : 2;
        credit(by, s.team, Math.min(d, s.shield + s.hull));
        s.regenDelay = s.st.regenDelay; s.hitFlash = 1;
        if (s.shield > 0) {
            float a = Math.min(s.shield, d);
            s.shield -= a; d -= a;
        }
        s.hull -= d;
        if (s.hull <= 0) kill(s, by);
    }

    private void kill(Ship s, int by) {
        boolean counts = state == RUNNING; // The fight goes on behind the score sheet, but the score doesn't.
        s.alive = false; if (counts) s.deaths++; s.hull = 0; s.shield = 0;
        emit(EV_BOOM, s.id, 40, s.pos.x, s.pos.y, s.pos.z, s.vel.x, s.vel.y, s.vel.z);
        Event k = emit(EV_KILL, by, s.id, s.pos.x, s.pos.y, s.pos.z, ramming ? 1 : 0, 0, 0);
        k.a = by; k.b = s.id;
        dropFlag(s);
        Ship killer = by >= 0 && by < ships.size() ? ships.get(by) : null;
        if (!counts) killer = null;
        if (killer != null && killer.team != s.team) {
            killer.kills++;
            if (killer.human) points += (s.loadout.ship == Data.HUNTER ? 200 : s.loadout.ship == Data.RAIDER ? 150 : 100) + (s.ace ? 300 : 0);
            if (cfg.mode == MODE_TDM) score[killer.team]++;
            // A kill pays: shield back, a missile, a full boost tank. Kills in a row pay more.
            killer.streak++; killer.streakT = 10; killer.bestStreak = Math.max(killer.bestStreak, ++killer.killsThisLife);
            killer.shield = Math.min(killer.st.shield, killer.shield + killer.st.shield * Math.min(.65f, .25f + .1f * killer.streak + (s.ace ? .4f : 0)));
            killer.ammo = Math.min(killer.st.ammo, killer.ammo + 1);
            killer.fuel = 1;
            if (s.ace && authoritative) comm("VARGA: Ace down. Good shooting.");
        } else if (counts && killer == null && cfg.mode == MODE_TDM) {
            score[1 - s.team]++; // Crashes count for the other side.
        }
        if (s.lives > 0) s.lives--;
        boolean respawns = cfg.mode == MODE_TDM || cfg.mode == MODE_CTF || cfg.mode == MODE_KOTH || (cfg.mode == MODE_SURVIVAL && s.team == 0)
            || (cfg.mode == MODE_CAMPAIGN && s.human && s.lives != 0);
        if (respawns && s.lives != 0) s.respawnT = cfg.mode == MODE_SURVIVAL ? 7 : 4;
        else s.respawnT = 0;
        if (s.lives == 0 && !s.bot) s.respawnT = 0;
    }

    private void hurtBody(Body o, float d, int by) {
        if (!o.destructible() || o.guarded) return;
        if (cfg.twist == Daily.GLASS) d *= 2;
        if (cfg.mode == MODE_CAMPAIGN && o.team == 0) d *= Data.DIFF_ENEMY_DMG[cfg.difficulty];
        credit(by, o.team, Math.min(d, o.hp));
        o.hp -= d;
        if (o.hp <= 0) {
            o.alive = false; o.hp = 0;
            emit(EV_BOOM, -1, (int) Math.min(255, o.radius * 3), o.pos.x, o.pos.y, o.pos.z, 0, 0, 0);
            emit(EV_KILL, by, BODY_ID + o.id, o.pos.x, o.pos.y, o.pos.z, 0, 0, 0);
            Ship by0 = by >= 0 && by < ships.size() ? ships.get(by) : null;
            if (by0 != null && by0.human && o.team != by0.team) points += o.kind == B_TURRET ? 50 : 200;
            if (o.kind == B_ENGINE) {
                int left = 0;
                for (Body b : bodies) if (b.parent == o.parent && b.kind == B_ENGINE && b.alive) left++;
                comm(left > 0 ? "VARGA: Engine down. " + left + " to go." : "VARGA: She's dead in space and the shield is down. Hit the reactor, at the end of the trench!");
            } else if (o.kind == B_REACTOR) {
                Body h = bodies.get(o.parent);
                h.dyingT = 6; h.dyingBy = by;
                comm("VARGA: Reactor breach! She's going up. Get clear!");
            } else if (o.kind == B_TURRET && mission != null && mission.objective == Data.OBJ_CORE_RUN) {
                int left = coreTurrets();
                comm(left > 0 ? "VARGA: Turret down. " + left + " to go." : "VARGA: The shield is down! Hit the core, on the roof of the citadel.");
            } else if (authoritative && o.team == 1 && o.kind != B_TURRET) comm("VARGA: " + o.name + " destroyed.");
            if (authoritative && o.team == 0) comm("VARGA: We lost " + o.name + "!");
            if (o.kind == B_CORE) { escapeT = 40; comm("VARGA: Core is going critical. Get clear, 40 seconds!"); }
            for (Missile m : missiles) if (m.target == BODY_ID + o.id) m.target = -1;
        }
    }

    /** Which way to fly at a given speed to meet something on a steady course. */
    private static V3 lead(V3 from, float speed, V3 at, V3 vel) {
        V3 r = at.minus(from); float a = vel.dot(vel) - speed * speed, b = 2 * r.dot(vel), c = r.dot(r);
        if (a > -1) return r.norm();
        float t = (-b - (float) Math.sqrt(b * b - 4 * a * c)) / (2 * a);
        return r.plus(vel.times(t)).norm();
    }

    private void stepMissiles() {
        for (int i = missiles.size() - 1; i >= 0; i--) {
            Missile m = missiles.get(i);
            m.life -= DT;
            boolean torp = m.kind == Data.SEC_TORPEDO;
            float maxSp = (torp ? 230 : 300) * Data.PACE;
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
                float turn = (m.kind == Data.SEC_ANTIMATTER ? 1.15f : 1.7f) * Data.PACE * DT, most = 9;
                if (m.target < BODY_ID && ships.get(m.target).human && m.owner >= 0 && ships.get(m.owner).bot) {
                    // It steers well but turns only so fast, and hardly at all once it is close. So flying straight is no
                    // way out, whichever side it comes from, and out-turning it is.
                    most = (tp.dist(m.pos) > Data.CHASE_CLOSE ? Data.CHASE_FAR : Data.DIFF_CHASE[level(ships.get(m.owner))]) * DT; turn = 1;
                    want = lead(m.pos, maxSp, tp, tv);
                    if (dir.dot(tp.minus(m.pos).norm()) < 0) { m.target = -1; m.life = Math.min(m.life, 1.2f); } // Flown past: a person who out-turns one is rid of it.
                }
                float angle = (float) Math.acos(V3.clamp(want.dot(dir), -1, 1));
                dir = dir.plus(want.minus(dir).times(Math.min(Math.min(1, turn * 3), angle < 1e-4f ? 1 : most / angle))).norm();
            } else if (m.target >= 0) m.target = -1;
            float sp = Math.min(maxSp, m.vel.len() + 170 * Data.PACE * DT);
            m.vel.set(dir.times(sp));
            V3 from = new V3(m.pos);
            m.pos.addScaled(m.vel, DT); m.netPos.set(m.pos);
            boolean boom = m.life <= 0;
            for (int r = 0; r < rocks.size() && !boom; r++) { Rock k = rocks.get(r); if (k.kind == 1 ? yardTouch(k, m.pos, 2) != null : m.pos.dist2(k.pos) < k.radius * k.radius) boom = true; }
            if (env.ground && m.pos.y < height(m.pos.x, m.pos.z) || outside(m.pos)) boom = true;
            for (int b = 0; b < bodies.size() && !boom; b++) {
                Body o = bodies.get(b);
                if (o.kind == B_CAPITAL) { if (o.alive && o.team != m.team && hullTouch(o, m.pos, 2) != null) boom = true; continue; }
                if (o.alive && (o.solids != null ? strikes(o, from, m.pos) : V3.segDist2(from, m.pos, o.pos) < (o.radius + 2) * (o.radius + 2)) && (o.team != m.team || o.kind == B_HULL)) {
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
                    for (Body o : bodies) if (o.alive && o.kind != B_CAPITAL && o.team != m.team && o.pos.dist(m.pos) < m.blast + o.radius) hurtBody(o, m.dmg * .5f, m.owner);
                }
                int last = missiles.size() - 1; missiles.set(i, missiles.get(last)); missiles.remove(last);
            }
        }
    }

    /** How many turrets still feed the shield around the citadel's core. */
    public int coreTurrets() { int n = 0; for (Body b : bodies) if (b.kind == B_TURRET && b.parent < 0 && b.alive) n++; return n; }

    private void stepBodies() {
        for (int i = 0; i < bodies.size(); i++) {
            Body b = bodies.get(i);
            if (b.kind == B_CAPITAL) { if (b.alive) { b.deadT = 0; stepCapital(b); } else b.deadT += DT; continue; }
            if (!b.alive) continue;
            if (b.kind == B_CORE) b.guarded = coreTurrets() > 0;
            if (b.parent < 0) b.pos.addScaled(b.vel, DT);
            if (!authoritative || (b.kind != B_TURRET && b.kind != B_FRIGATE)) continue;
            b.cd -= DT;
            if (b.cd > 0) continue;
            boolean onHull = b.parent >= 0;
            if (onHull && bodies.get(b.parent).dyingT >= 0) continue; // Its crew has other problems.
            V3 deck = onHull ? bodies.get(b.parent).rot.rot(0, b.local.y > 0 ? 1 : -1, 0) : null;
            Ship best = null; float bd = onHull ? 720 * 720 : 1100 * 1100;
            for (int s = 0; s < ships.size(); s++) {
                Ship o = ships.get(s);
                if (!o.alive || o.team == b.team || o.cloaked()) continue;
                float d = o.pos.dist2(b.pos);
                if (onHull && o.pos.minus(b.pos).norm().dot(deck) < -.08f) continue; // It can't shoot through its own deck.
                if (d < bd) { bd = d; best = o; }
            }
            if (best == null) { b.cd = .6f; continue; }
            b.cd = (b.kind == B_FRIGATE ? .45f : onHull ? 1.5f + rng.nextFloat() * .5f : 1.05f) * (cfg.mode == MODE_CAMPAIGN ? 1.3f - cfg.difficulty * .15f : 1);
            float sp = (430) * Data.PACE;
            V3 to = best.pos.plus(best.vel.times((float) Math.sqrt(bd) / sp));
            V3 dir = to.minus(b.pos).norm();
            dir = dir.plus(new V3(rng.nextFloat() - .5f, rng.nextFloat() - .5f, rng.nextFloat() - .5f).times(.05f)).norm();
            shoot(b.pos.plus(dir.times(b.radius + 3)), dir.times(sp), 5, 3.7f, b.team, -1, 0);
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
                else if (timeLeft <= 0) state = onTime();
                break;
            case MODE_CTF:
                timeLeft -= DT;
                ctfFlags();
                if (score[0] >= 3) state = TEAM0_WON;
                else if (score[1] >= 3) state = TEAM1_WON;
                else if (timeLeft <= 0) state = onTime();
                break;
            case MODE_SURVIVAL: rulesSurvival(); break;
            case MODE_KOTH: rulesHill(); break;
            case MODE_DUEL: rulesDuel(); break;
            default: rulesCampaign();
        }
        for (int t = 0; t < 2; t++) if (order[t] == ORD_ATTACK && !targetAlive(orderTarget[t]) || order[t] >= ORD_COVER && (orderBy[t] < 0 || !ships.get(orderBy[t]).human)) order[t] = ORD_FREE;
    }

    /** Who wins when the clock runs out. */
    private int onTime() { return score[0] > score[1] ? TEAM0_WON : score[0] < score[1] ? TEAM1_WON : DRAW; }

    /** How many more ships a survival crew can lose before the run ends. It comes from the roster, so guests can show it too. */
    public int shipsLeft() {
        int deaths = 0, humans = 0;
        for (Ship s : ships) if (authoritative ? s.human : s.id < cfg.roster.size() && !cfg.roster.get(s.id).bot) { humans++; deaths += s.deaths; }
        return Math.max(0, 3 + humans * 2 - deaths);
    }

    public int enemiesAlive() {
        int n = 0;
        for (int i = firstEnemyPool; i < firstEnemyPool + enemyPool; i++) if (ships.get(i).alive) n++;
        return n;
    }

    private void rulesSurvival() {
        // The crew shares its spare ships. The run ends when the last one is lost.
        score[0] = 0;
        for (Ship s : ships) if (s.team == 0) score[0] += s.kills;
        score[1] = wave;
        if (shipsLeft() == 0) { state = TEAM1_WON; return; }
        if (waveClear()) {
            if (!cleared) { // The wave just ended: patch everyone up and offer the upgrades.
                cleared = true;
                waveDelay = wave == 0 ? 2 : PICK_TIME;
                if (wave > 0) for (Ship s : ships) if (s.team == 0 && s.alive) s.hull = Math.min(s.st.hull, s.hull + s.st.hull * .25f);
            }
            waveDelay -= DT;
            boolean waiting = false;
            if (wave > 0) for (Ship s : ships) if (s.team == 0 && s.active && s.perkWave < wave) {
                int[] o = offers(s);
                if (!s.human || waveDelay <= 0) takePerk(s, o[0]); // Bots, and anyone who didn't choose, get the first.
                else if (s.in.pick >= 1 && s.in.pick <= 3 && s.in.pickWave == wave) takePerk(s, o[s.in.pick - 1]);
                else waiting = true;
            }
            if (!waiting) waveDelay = Math.min(waveDelay, 2);
            if (waveDelay <= 0) {
                wave++; cleared = false;
                boolean big = wave % 5 == 0;
                int n = Math.min(enemyPool, big ? 1 + wave / 3 : 2 + wave);
                if (big) wakeCapital();
                Ship last = null;
                for (int i = 0; i < n; i++) last = spawnEnemy(wave > 6 && i % 2 == 0 ? Data.HUNTER : wave > 2 && i % 2 == 0 ? Data.RAIDER : Data.DRONE);
                if (wave >= 3 && wave % 3 == 0) makeAce(last);
            }
        }
    }
    private boolean cleared;
    public static final float PICK_TIME = 12;
    public boolean waveClear() { return enemiesAlive() == 0 && !capitalAlive(); }

    /** True while a pilot has a survival upgrade waiting to be picked. */
    public boolean perkOpen(Ship s) { return cfg.mode == MODE_SURVIVAL && state == RUNNING && wave > 0 && s.perkWave < wave && s.team == 0 && waveClear(); }

    /**
     * The three upgrades offered to a pilot after this wave. Worked out from the match seed, so a client shows the
     * same three as the host without being told.
     */
    public int[] offers(Ship s) {
        Random r = new Random(cfg.seed * 31 + s.id * 977 + wave * 7177L);
        r.nextInt();
        int[] out = new int[3];
        boolean[] used = new boolean[Data.PERKS];
        for (int i = 0; i < 3; i++) {
            int k = r.nextInt(Data.PERKS);
            for (int t = 0; t < Data.PERKS && (used[k] || s.perks[k] >= Data.PERK_MAX[k]); t++) k = (k + 1) % Data.PERKS;
            used[k] = true; out[i] = k;
        }
        return out;
    }

    private void takePerk(Ship s, int k) {
        s.perkWave = wave;
        float hull = s.st.hull, shield = s.st.shield; int ammo = s.st.ammo;
        if (s.perks[k] < Data.PERK_MAX[k]) s.perks[k]++;
        s.refit();
        s.hull += s.st.hull - hull; s.shield += s.st.shield - shield; s.ammo += s.st.ammo - ammo;
        if (k == Data.PERK_PLATING) s.hull = s.st.hull;
        if (k == Data.PERK_MAGAZINE) s.ammo = s.st.ammo;
    }

    // ---- King of the hill -------------------------------------------------------------------
    public static final float HILL_RADIUS = 150, HILL_TIME = 45; public static final int HILL_LIMIT = 100;
    /** Where the hill is, and who holds it: -1 nobody, a team, or 2 while both are inside. */
    public final V3 hillPos = new V3(); public int hillOwner = -1;
    private int hillIndex = -1; private final float[] hillAcc = new float[2];

    /** The hill moves on a timer. Its places come from the match seed, so clients work them out for themselves. */
    private void stepHill() {
        int i = Math.max(0, (int) ((cfg.timeLimit - timeLeft) / HILL_TIME));
        if (i != hillIndex) {
            if (authoritative && hillIndex >= 0) emit(EV_HILL, 0, 0, 0, 0, 0, 0, 0, 0);
            hillIndex = i;
            Random r = new Random(cfg.seed * 131 + i);
            r.nextInt();
            double t = r.nextFloat() * 6.2832; float d = env.arena * (i == 0 ? .1f : .2f + .28f * r.nextFloat());
            if (env.station) d = 560;
            float x = (float) Math.cos(t) * d, z = (float) Math.sin(t) * d;
            hillPos.set(x, env.ground ? height(x, z) + 230 : (r.nextFloat() - .5f) * 260, z);
        }
        boolean a = false, b = false;
        for (Ship s : ships) if (s.alive && s.active && s.pos.dist2(hillPos) < HILL_RADIUS * HILL_RADIUS) { if (s.team == 0) a = true; else b = true; }
        hillOwner = a && b ? 2 : a ? 0 : b ? 1 : -1;
    }
    private void rulesHill() {
        timeLeft -= DT;
        if (hillOwner == 0 || hillOwner == 1) { hillAcc[hillOwner] += DT; if (hillAcc[hillOwner] >= 1) { hillAcc[hillOwner] -= 1; score[hillOwner]++; }
            for (Ship s : ships) if (s.alive && s.active && s.team == hillOwner && s.pos.dist2(hillPos) < HILL_RADIUS * HILL_RADIUS) s.goals += DT; }
        if (score[0] >= HILL_LIMIT) state = TEAM0_WON;
        else if (score[1] >= HILL_LIMIT) state = TEAM1_WON;
        else if (timeLeft <= 0) state = onTime();
    }

    // ---- Duel -------------------------------------------------------------------------------
    public static final float ROUND_TIME = 90; public static final int ROUNDS_TO_WIN = 3;
    private float roundBreak = -1;

    /** One life each a round. The last side flying takes it; when time runs out, the healthier side does. */
    private void rulesDuel() {
        if (roundBreak >= 0) {
            roundBreak -= DT;
            if (roundBreak >= 0) return;
            bolts.clear(); missiles.clear();
            timeLeft = ROUND_TIME;
            for (Ship s : ships) if (s.active) spawn(s, true);
            emit(EV_ROUND, 2, 0, 0, 0, 0, 0, 0, 0);
            return;
        }
        timeLeft -= DT;
        float[] left = new float[2]; int[] n = new int[2];
        for (Ship s : ships) if (s.active) { n[s.team]++; if (s.alive) left[s.team] += (s.hull + s.shield) / (s.st.hull + s.st.shield); }
        if (n[0] == 0 || n[1] == 0) return;
        if (left[0] > 0 && left[1] > 0 && timeLeft > 0) return;
        int won = left[0] == left[1] ? -1 : left[0] / n[0] > left[1] / n[1] ? 0 : 1;
        if (won >= 0) score[won]++;
        emit(EV_ROUND, won < 0 ? 3 : won, 0, 0, 0, 0, 0, 0, 0);
        if (won >= 0 && score[won] >= ROUNDS_TO_WIN) state = won == 0 ? TEAM0_WON : TEAM1_WON;
        else roundBreak = 3.5f;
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
                Ship best = null;
                for (int i = 0; i < w[0]; i++) { best = spawnEnemy(Data.DRONE); if (cfg.mission == Data.DOGFIGHTING && wave > 1 && best != null) best.ammo = 3; } // To teach what a lock on you sounds like
                for (int i = 0; i < w[1]; i++) best = spawnEnemy(Data.RAIDER);
                for (int i = 0; i < w[2]; i++) best = spawnEnemy(Data.HUNTER);
                // From the fifth mission on, the last wave is led by an ace.
                if (cfg.twist == Daily.ACES) makeAce(best);
                else if (wave == m.waves.length && (cfg.custom != null || cfg.mission >= Data.FIRST_MISSION + 4)) makeAce(best);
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
            case Data.OBJ_CAPITAL:
                if (!capitalAlive()) state = TEAM0_WON;
                break;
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
            flagCarrier[enemyFlag] = -1; flagPos[enemyFlag].set(flagBase[enemyFlag]); score[s.team]++; s.goals++;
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
        if (e.type == EV_HIT && e.a == 5 && e.b >= 0 && e.b < ships.size()) { // Rammed. The host works it out, and the ship is thrown back here too.
            Ship s = ships.get(e.b); V3 v = new V3(e.vx, e.vy, e.vz), n = v.minus(s.vel).norm();
            s.vel.set(v); knocked(s, n);
        }
    }
}
