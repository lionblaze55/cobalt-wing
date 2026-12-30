package io.github.lionblaze55.cobaltwing.core;

/** Static game content: ships, equipment, environments and the campaign. */
public final class Data {
    private Data() {}

    // ---- Pace -----------------------------------------------------------------------------
    /**
     * How fast everything flies and turns, against the numbers in the tables below. Set from StarPagga footage: its
     * hardest steady turns move the stars by about .6 of the screen's height a second (single moments reach .9), and
     * this makes a Talon's full turn .73. Speed and turning go together, so turns are as wide as the tables say.
     */
    public static final float PACE = .7f, PACE_TURN = .65f, BOOST = 1.45f;

    // ---- Ships ----------------------------------------------------------------------------
    public static final class ShipClass {
        public final String name, blurb;
        public final boolean fighter; // false = interceptor (bank to turn), true = fighter (roll and pull)
        public final float hull, shield, speed, turn, roll;
        public final int guns, pylons, modules, shape;
        ShipClass(String n, String b, boolean f, float hull, float shield, float speed, float turn, float roll,
                  int guns, int pylons, int modules, int shape) {
            name = n; blurb = b; fighter = f; this.hull = hull; this.shield = shield; this.speed = speed;
            this.turn = turn; this.roll = roll; this.guns = guns; this.pylons = pylons; this.modules = modules;
            this.shape = shape;
        }
    }

    public static final ShipClass[] SHIPS = {
        // Any of the first four can fly as an interceptor or a fighter.
        new ShipClass("DART", "Gives up heavy weapons and shields for speed and agility.", false, 70, 60, 165, 1.5f, 3.4f, 2, 1, 2, 0),
        new ShipClass("TALON", "Carries more missiles and a targeting system that locks faster.", false, 100, 90, 140, 1.25f, 3f, 2, 2, 2, 3),
        new ShipClass("BROADSIDE", "A bigger reactor powers double the pulse lasers.", false, 110, 85, 136, 1.2f, 2.9f, 4, 1, 2, 5),
        new ShipClass("BULWARK", "Extra shield generators. Takes far more punishment.", false, 150, 180, 118, 1f, 2.6f, 2, 1, 3, 2),
        // Enemy classes
        new ShipClass("DRONE", "", false, 45, 0, 110, 0.9f, 3f, 1, 0, 0, 8),
        new ShipClass("RAIDER", "", false, 70, 35, 130, 1.1f, 3f, 1, 1, 0, 9),
        new ShipClass("HUNTER", "", true, 90, 70, 145, 1.4f, 3f, 2, 1, 0, 10),
    };
    /** Index 0-3 are selectable. 4+ are the Hollow, flown only by the enemy. */
    /**
     * Where each ship's shots start, by shape: x, y, z. They leave its guns in turn. Each is in line with a barrel on
     * the model in Ships, a little way ahead of it, so that a shot isn't born in the pilot's face.
     */
    public static final float[][][] MUZZLES = {
        {{-2.2f, -1.1f, -8}, {2.2f, -1.1f, -8}},
        {},
        {{-.95f, -.52f, -8}, {.95f, -.52f, -8}},
        {{-1.3f, -.5f, -8}, {1.3f, -.5f, -8}},
        {},
        {{-3.5f, 1.64f, -8}, {3.5f, 1.64f, -8}, {-3.5f, .96f, -8}, {3.5f, .96f, -8}},
        {}, {},
        {{0, 0, -3}},
        {{0, -.1f, -6}},
        {{-1.55f, -.1f, -8}, {1.55f, -.1f, -8}}
    };
    public static final int PLAYABLE_SHIPS = 4, DART = 0, TALON = 1, BROADSIDE = 2, BULWARK = 3, DRONE = 4, RAIDER = 5, HUNTER = 6;

    // ---- Equipment ------------------------------------------------------------------------
    public static final int GUN_PULSE = 0, GUN_BEAM = 1, GUN_SCATTER = 2;
    public static final String[] GUN_NAMES = {"PULSE CANNON", "BEAM LASER", "SCATTER GUN"};
    public static final String[] GUN_INFO = {
        "Fast all-rounder. Slow to overheat.", "Heavy, near-instant bolts. Runs hot, tight reset.", "Three bolts per shot. Overheats and cools fast."};
    public static final float[] GUN_DMG = {9, 26, 6}, GUN_ROF = {8, 3, 5}, GUN_SPEED = {330, 680, 285}, GUN_LIFE = {2.35f, 1.4f, 1.55f};
    /**
     * Heat. Seconds of steady fire until a gun cooks off, seconds to cool from full once you let go, and seconds it is
     * out for after cooking off. During those, a tap on the trigger inside the reset window (seconds after cooking off:
     * from, and how long) clears it at once.
     */
    public static final float[] GUN_HEAT = {3.4f, 3, 2.4f}, GUN_COOL = {2.6f, 3.2f, 1.7f}, GUN_VENT = {3, 3.8f, 2.4f}, RESET_AT = {1.2f, 1.6f, .9f}, RESET_FOR = {.4f, .3f, .4f};
    public static final float COOL_WAIT = .4f, RESET_LATE = .06f; // A touch screen reports a tap a little late.

    public static final int SEC_MISSILE = 0, SEC_ANTIMATTER = 1, SEC_TORPEDO = 2;
    public static final String[] SEC_NAMES = {"HOMING MISSILE", "ANTI-MATTER MISSILE", "FUSION TORPEDO"};
    public static final String[] SEC_INFO = {
        "Locks in under a second inside the ring. 4 per pylon, 10 s to reload.", "Huge hit, slower lock. 2 per pylon, 20 s to reload.", "Unguided blast for big targets. 2 per pylon, 15 s to reload."};
    public static final int[] SEC_PER_PYLON = {4, 2, 2};
    /** Seconds until a used missile is back on its rack. They come back one at a time. */
    public static final float[] SEC_RELOAD = {10, 20, 15};
    /**
     * Gun assist for people. A shot fired within ASSIST_NEAR degrees of where it would have to go to meet an enemy bends
     * ASSIST of the way there, fading to nothing at ASSIST_FAR. It moves the shot, never the ship.
     */
    public static final float[] ASSIST = {.85f, .4f, .85f}; // The beam laser is nearly instant and needs less.
    public static final float ASSIST_NEAR = 3.5f, ASSIST_FAR = 7.5f;
    public static final float[] SEC_DMG = {32, 110, 240}, SEC_LOCK = {.8f, 1.6f, 0}, SEC_BLAST = {0, 26, 60};

    public static final int MOD_NONE = 0, MOD_SHIELD = 1, MOD_BATTERY = 2, MOD_MATRIX = 3, MOD_BURNER = 4,
        MOD_THRUST = 5, MOD_COMPUTER = 6, MOD_CLOAK = 7, MOD_ARMOR = 8, MOD_COUNT = 9;
    public static final String[] MOD_NAMES = {"EMPTY", "SHIELD GENERATOR", "SHIELD BATTERY", "DEFENSE MATRIX", "AFTERBURNER",
        "THRUSTERS", "COMPUTER", "CLOAKING DEVICE", "ARMOR PLATE"};
    public static final String[] MOD_INFO = {"No module fitted.", "+45% shield, faster recharge.", "2 instant shield refills. Button in flight.",
        "+2 barrel rolls that recharge faster, 25% less blast damage.", "Twice the boost, and it recharges faster.", "+18% turn and roll rate.",
        "Locks 40% faster. Gun assist reaches wider.", "6 seconds hidden from radar and locks.", "+40% hull."};

    // ---- Survival upgrades ----------------------------------------------------------------
    public static final int PERK_RATE = 0, PERK_DAMAGE = 1, PERK_SHIELD = 2, PERK_PLATING = 3, PERK_MAGAZINE = 4, PERK_TWIN = 5, PERK_ENGINES = 6, PERK_BOOST = 7, PERK_REGEN = 8, PERKS = 9;
    public static final String[] PERK_NAMES = {"RAPID FIRE", "HEAVY ROUNDS", "BIGGER SHIELD", "PLATING", "MAGAZINE", "TWIN RACK", "ENGINES", "BOOST TANK", "FAST RECHARGE"};
    public static final String[] PERK_INFO = {"Guns fire 18% faster.", "Guns hit 20% harder.", "25% more shield.", "25% more hull, and a full repair now.", "50% more missiles, and a refill now.",
        "Missiles launch in pairs.", "7% faster and tighter turns.", "40% more boost.", "Shield comes back 40% faster."};
    /** Each upgrade can be taken this many times. */
    public static final int[] PERK_MAX = {3, 3, 3, 3, 2, 1, 3, 2, 3};

    // ---- Paint ----------------------------------------------------------------------------
    /** A paint job, earned with medal points. Lamps, engine glow and edge light always keep the team's color. */
    public static final class PaintJob {
        public final String name; public final int points;
        public final float[] trim, hull; // Null keeps the squadron's own color.
        PaintJob(String n, int points, float[] trim, float[] hull) { name = n; this.points = points; this.trim = trim; this.hull = hull; }
    }
    private static float[] rgb(float r, float g, float b) { return new float[]{r, g, b}; }
    public static final PaintJob[] PAINTS = {
        new PaintJob("SQUADRON", 0, null, null),
        new PaintJob("JADE", 3, rgb(.03f, .46f, .27f), null),
        new PaintJob("AMBER", 8, rgb(.86f, .43f, .03f), null),
        new PaintJob("VIOLET", 14, rgb(.36f, .12f, .72f), null),
        new PaintJob("ONYX", 21, rgb(.62f, .66f, .72f), rgb(.12f, .13f, .16f)),
        new PaintJob("SANDSTORM", 29, rgb(.30f, .17f, .08f), rgb(.66f, .54f, .36f)),
        new PaintJob("GOLD", 38, rgb(.10f, .10f, .13f), rgb(.86f, .60f, .16f)),
    };
    /** Bronze is worth 1, silver 2 and gold 3. Free flight has no medal. */
    public static int medalPoints(int[] medals) { int n = 0; for (int i = 1; i < medals.length; i++) n += medals[i]; return n; }
    public static final int MOST_POINTS = 54; // Gold in every tutorial and mission.

    /** One saved ship: hull choice plus fitted equipment. */
    public static final class Loadout {
        public String name = "";
        public int ship = 1, gun = GUN_PULSE, secondary = SEC_MISSILE;
        public int[] mods = {MOD_SHIELD, MOD_BURNER, 0, 0};
        /** Flight model: false banks to turn with a level horizon, true rolls and pulls. */
        public boolean fighter;
        /** Which of PAINTS the ship wears. Looks only. */
        public int paint;

        public Loadout() {}
        public Loadout(int ship, int gun, int sec, int... m) {
            this.ship = ship; this.gun = gun; this.secondary = sec;
            mods = new int[4];
            for (int i = 0; i < m.length && i < 4; i++) mods[i] = m[i];
            sanitize();
            fighter = SHIPS[this.ship].fighter;
        }

        public boolean has(int mod) {
            int slots = SHIPS[ship].modules;
            for (int i = 0; i < slots && i < 4; i++) if (mods[i] == mod) return true;
            return false;
        }

        /** Clamp anything out of range, including values that came over the network. */
        public void sanitize() {
            if (ship < 0 || ship >= SHIPS.length) ship = 1;
            if (gun < 0 || gun > 2) gun = 0;
            if (secondary < 0 || secondary > 2) secondary = 0;
            if (paint < 0 || paint >= PAINTS.length) paint = 0;
            for (int i = 0; i < 4; i++) {
                if (mods[i] < 0 || mods[i] >= MOD_COUNT) mods[i] = 0;
                if (i >= SHIPS[ship].modules) mods[i] = 0;
                // One of each module per ship.
                for (int j = 0; j < i; j++) if (mods[i] != 0 && mods[j] == mods[i]) mods[i] = 0;
            }
        }

        public String encode() {
            return ship + "," + gun + "," + secondary + "," + mods[0] + "," + mods[1] + "," + mods[2] + "," + mods[3] + "," + (fighter ? 1 : 0) + "," + paint;
        }

        public static Loadout decode(String s) {
            Loadout l = new Loadout();
            int flight = -1;
            try {
                String[] p = s.split(",");
                l.ship = Integer.parseInt(p[0]); l.gun = Integer.parseInt(p[1]); l.secondary = Integer.parseInt(p[2]);
                for (int i = 0; i < 4; i++) l.mods[i] = Integer.parseInt(p[3 + i]);
                if (p.length > 7) flight = Integer.parseInt(p[7].trim());
                if (p.length > 8) l.paint = Integer.parseInt(p[8].trim());
            } catch (RuntimeException e) { /* keep defaults for corrupt data */ }
            l.sanitize();
            l.fighter = flight < 0 ? SHIPS[l.ship].fighter : flight == 1;
            return l;
        }
    }

    /** Flight stats computed from a loadout. */
    public static final class Stats {
        public float hull, shield, regen, speed, turn, roll, lockScale, blastScale, boostTime, boostRegen, evadeRegen;
        public float gunRate = 1, gunDamage = 1, regenDelay = 4.5f;
        public int ammo, evades, batteries;
        public boolean burner, cloak, twin;
        public Stats(Loadout l, int[] perks, int twist) {
            this(l);
            if (perks != null) {
                gunRate = 1 + .18f * perks[PERK_RATE]; gunDamage = 1 + .2f * perks[PERK_DAMAGE];
                shield *= 1 + .25f * perks[PERK_SHIELD]; hull *= 1 + .25f * perks[PERK_PLATING];
                ammo = Math.round(ammo * (1 + .5f * perks[PERK_MAGAZINE])); twin = perks[PERK_TWIN] > 0;
                speed *= 1 + .07f * perks[PERK_ENGINES]; turn *= 1 + .07f * perks[PERK_ENGINES];
                boostTime *= 1 + .4f * perks[PERK_BOOST]; boostRegen /= 1 + .3f * perks[PERK_BOOST];
                regen *= (1 + .25f * perks[PERK_SHIELD]) * (1 + .4f * perks[PERK_REGEN]); regenDelay = 4.5f / (1 + .4f * perks[PERK_REGEN]);
            }
            if (twist == Daily.NO_SHIELDS) { shield = 0; regen = 0; hull *= 1.3f; }
            if (twist == Daily.FULL_THROTTLE) { speed *= 1.3f; turn *= 1.15f; }
            if (twist == Daily.MISSILES) gunDamage *= .5f;
        }
        public Stats(Loadout l) {
            ShipClass c = SHIPS[l.ship];
            hull = c.hull * (l.has(MOD_ARMOR) ? 1.4f : 1);
            shield = c.shield * (l.has(MOD_SHIELD) ? 1.45f : 1);
            regen = shield * (l.has(MOD_SHIELD) ? 0.10f : 0.06f);
            speed = c.speed * PACE;
            float t = l.has(MOD_THRUST) ? 1.18f : 1;
            turn = c.turn * PACE_TURN * t * (l.fighter && l.ship < PLAYABLE_SHIPS ? 1.2f : 1); roll = c.roll * t;
            lockScale = (l.has(MOD_COMPUTER) ? 0.6f : 1) * (l.ship == TALON ? 0.6f : 1);
            blastScale = l.has(MOD_MATRIX) ? 0.75f : 1;
            ammo = c.pylons * SEC_PER_PYLON[l.secondary];
            evades = 3 + (l.has(MOD_MATRIX) ? 2 : 0); // Barrel rolls. One comes back every evadeRegen seconds.
            evadeRegen = l.has(MOD_MATRIX) ? 5 : 7;
            batteries = l.has(MOD_BATTERY) ? 2 : 0;
            burner = l.has(MOD_BURNER);
            boostTime = burner ? 5.5f : 2.6f; // Seconds of boost in a full tank, and seconds to refill it.
            boostRegen = burner ? 7 : 9;
            cloak = l.has(MOD_CLOAK);
        }
    }

    // ---- Environments ---------------------------------------------------------------------
    public static final class Env {
        public final String name, blurb;
        public final int rocks, girders;
        public final float arena, fog;
        public final boolean ground, ring, station, storm, radarJam;
        public final float[] skyA, skyB, fogCol, sun, sunDir;
        public final int planet; // 0 none, 1 earth, 2 saturn, 3 rust moon
        Env(String n, String b, float arena, int rocks, int girders, float fog, boolean ground, boolean ring, boolean station,
            boolean storm, boolean jam, int planet, float[] a, float[] bb, float[] fc, float[] sun, float[] sd) {
            name = n; blurb = b; this.arena = arena; this.rocks = rocks; this.girders = girders; this.fog = fog; this.ground = ground;
            this.ring = ring; this.station = station; this.storm = storm; radarJam = jam; this.planet = planet;
            skyA = a; skyB = bb; fogCol = fc; this.sun = sun; sunDir = sd;
        }
    }
    private static float[] c(float a, float b, float d) { return new float[]{a, b, d}; }
    public static final int E_ORBIT = 0, E_BELT = 1, E_YARD = 2, E_NEBULA = 3, E_RINGS = 4, E_STORM = 5, E_SURFACE = 6, E_CITADEL = 7;
    public static final Env[] ENVS = {
        new Env("HIGH ORBIT", "Open space above Earth.", 1500, 0, 0, 0, false, false, false, false, false, 1,
            c(.05f, .10f, .28f), c(.30f, .10f, .34f), c(0, 0, 0), c(1.2f, 1.15f, 1f), c(.55f, .42f, .72f)),
        new Env("KUIPER BELT", "Dense asteroid field. Watch your nose.", 1300, 170, 0, 0, false, false, false, false, false, 0,
            c(.16f, .08f, .05f), c(.05f, .12f, .20f), c(0, 0, 0), c(1.2f, 1f, .85f), c(-.5f, .3f, .8f)),
        new Env("LUNA SHIPYARD", "Orbital construction zone full of girders.", 1300, 18, 90, 0, false, false, false, false, false, 3,
            c(.09f, .10f, .13f), c(.20f, .14f, .10f), c(0, 0, 0), c(1.25f, 1.2f, 1.1f), c(.3f, .7f, -.6f)),
        new Env("PLASMA NEBULA", "Thick fog. Radar is jammed.", 1200, 40, 0, .0024f, false, false, false, false, true, 0,
            c(.45f, .12f, .32f), c(.12f, .10f, .40f), c(.30f, .10f, .28f), c(1f, .85f, 1f), c(.1f, .9f, .3f)),
        new Env("SATURN RINGS", "Ice boulders inside the rings.", 1500, 150, 0, 0, false, true, false, false, false, 2,
            c(.12f, .10f, .08f), c(.04f, .05f, .12f), c(0, 0, 0), c(1.25f, 1.15f, .95f), c(.75f, .35f, .55f)),
        new Env("ION STORM", "Lightning and low visibility.", 1200, 30, 0, .0016f, false, false, false, true, false, 0,
            c(.10f, .20f, .32f), c(.04f, .07f, .14f), c(.09f, .16f, .24f), c(.85f, .95f, 1.2f), c(-.4f, .8f, .4f)),
        new Env("TITAN SURFACE", "Low flight over rust-colored ridges.", 1400, 0, 0, .0008f, true, false, false, false, false, 0,
            c(.62f, .36f, .18f), c(.86f, .58f, .28f), c(.70f, .44f, .22f), c(1.25f, 1.05f, .8f), c(.5f, .55f, .3f)),
        new Env("HOLLOW CITADEL", "Enemy fortress at the edge of the system.", 1400, 24, 30, 0, false, false, true, false, false, 0,
            c(.22f, .03f, .08f), c(.03f, .03f, .10f), c(0, 0, 0), c(1.2f, .85f, .85f), c(.4f, -.2f, .9f)),
    };

    // ---- Campaign -------------------------------------------------------------------------
    public static final int OBJ_ELIMINATE = 0, OBJ_DEFEND = 1, OBJ_DESTROY = 2, OBJ_CORE_RUN = 3, OBJ_TRAINING = 4, OBJ_FREE = 5, OBJ_CAPITAL = 6;
    /** Missions before this index are free flight and the tutorials. */
    public static final int FIRST_MISSION = 3;

    public static final class Mission {
        public final String name, brief, goal;
        public final int env, objective, wingmen;
        public final int[][] waves; // each wave: {drones, raiders, hunters}
        public final int transports, generators, turrets, frigates;
        /** Radio hints spoken a few seconds apart. Used by the tutorials. */
        public String[] tips;
        Mission tips(String... t) { tips = t; return this; }
        /** How many dreadnoughts are on the field. */
        public int capitals;
        Mission capitals(int n) { capitals = n; return this; }
        Mission(String n, String brief, String goal, int env, int obj, int wing, int[][] waves, int transports, int gens, int turrets, int frigates) {
            name = n; this.brief = brief; this.goal = goal; this.env = env; objective = obj; wingmen = wing; this.waves = waves;
            this.transports = transports; generators = gens; this.turrets = turrets; this.frigates = frigates;
        }
    }
    private static int[][] w(int... v) {
        int[][] r = new int[v.length / 3][3];
        for (int i = 0; i < r.length; i++) { r[i][0] = v[i * 3]; r[i][1] = v[i * 3 + 1]; r[i][2] = v[i * 3 + 2]; }
        return r;
    }
    /** The mission that teaches missiles and locks. Its last drones carry a few. */
    public static final int DOGFIGHTING = 2;
    public static final Mission[] MISSIONS = {
        new Mission("FREE FLIGHT", "Open space and no enemies. Fly as long as you like, then leave from the pause menu.", "Fly freely", E_ORBIT, OBJ_FREE, 0, w(), 0, 0, 0, 0)
            .tips("Tilt or use the stick to steer. Slide the gauge on the right to change speed.", "Slower speeds turn tighter. Try both flight models from the briefing screen.",
                "A grid marks the edge of the combat zone. Cross it and something pulls you back, so follow the arrow home."),
        new Mission("BOOT CAMP", "Welcome to Cobalt Squadron. Destroy the practice drones. They do not shoot back.", "Destroy all practice drones", E_ORBIT, OBJ_TRAINING, 0, w(4, 0, 0), 0, 0, 0, 0)
            .tips("Steer until a drone sits inside the ring.", "Hold the laser button, bottom right, and aim at the box ahead of the drone. Green means your shots bend toward it.",
                "Hold BOOST to catch a drone that is getting away. It refills when you let go.",
                "Press ROLL while you steer to one side. You slide that way, out of the line of fire.", "The arrows at the edge of the ring point at drones you cannot see.", "Slide the speed gauge down to turn tighter."),
        new Mission("DOGFIGHTING", "These drones shoot back. Use missiles, and break their locks when they fire at you.", "Destroy the live drones", E_ORBIT, OBJ_ELIMINATE, 0, w(1, 0, 0, 2, 0, 0), 0, 0, 0, 0)
            .tips("Keep a drone inside the ring. White brackets will close on it.", "When the brackets stop flashing, press the missile button.", "Slow beeps mean someone is locking on to you. Turn away before they finish. If MISSILE flashes, press ROLL, or turn hard and boost.", "Shields recharge when you stay out of fire for a few seconds."),
        new Mission("FIRST CONTACT", "Unknown craft crossed the lunar line. We call them the Hollow. Intercept them.", "Destroy all raiders", E_ORBIT, OBJ_ELIMINATE, 1, w(3, 0, 0), 0, 0, 0, 0)
            .tips("Tap WING, top left, to give your wingman orders: attack your target, cover you, or form up."),
        new Mission("OUTER PATROL", "A second group followed the first. Expect a wave behind them.", "Clear both waves", E_ORBIT, OBJ_ELIMINATE, 1, w(3, 0, 0, 2, 2, 0), 0, 0, 0, 0),
        new Mission("ROCK HOPPING", "They are hiding in the Kuiper Belt. Fly tight and watch your nose.", "Clear the asteroid field", E_BELT, OBJ_ELIMINATE, 1, w(2, 2, 0, 3, 2, 0), 0, 0, 0, 0),
        new Mission("SALVAGE RUN", "Our transports are hauling parts out of Luna Shipyard. Keep them alive.", "Protect the transports", E_YARD, OBJ_DEFEND, 2, w(3, 1, 0, 2, 3, 0, 0, 4, 1), 3, 0, 0, 0),
        new Mission("HOLLOW LIGHT", "Jammer beacons inside the nebula are blinding the fleet. Radar will not help you.", "Destroy the jammer beacons", E_NEBULA, OBJ_DESTROY, 1, w(2, 2, 0, 0, 3, 0), 0, 4, 0, 0),
        new Mission("RING RUNNERS", "Hunters are using Saturn's rings for cover. Go in after them.", "Clear the rings", E_RINGS, OBJ_ELIMINATE, 2, w(0, 3, 1, 2, 2, 2), 0, 0, 0, 0),
        new Mission("DOCKYARD SIEGE", "The Hollow took the shipyard. Knock out the generators and their guns.", "Destroy all generators", E_YARD, OBJ_DESTROY, 2, w(2, 3, 0, 0, 3, 1), 0, 3, 5, 0),
        new Mission("CONVOY HOME", "Civilian ships are running for Earth with nothing but us around them.", "Protect the convoy", E_ORBIT, OBJ_DEFEND, 2, w(4, 2, 0, 0, 4, 1, 2, 2, 2), 4, 0, 0, 0),
        new Mission("STORM FRONT", "An ion storm covers their fleet's withdrawal. Stop the hunters leaving.", "Clear the storm", E_STORM, OBJ_ELIMINATE, 2, w(0, 3, 2, 0, 2, 3), 0, 0, 0, 0),
        new Mission("LANDFALL", "They have landed on Titan. Stay low and destroy the emplacements.", "Destroy the ground generators", E_SURFACE, OBJ_DESTROY, 2, w(2, 2, 0, 0, 3, 1), 0, 4, 6, 0),
        new Mission("CANYON SWEEP", "The remaining raiders are in the ridges. Do not hit the ground.", "Clear the surface", E_SURFACE, OBJ_ELIMINATE, 2, w(0, 4, 1, 0, 3, 3), 0, 0, 0, 0),
        new Mission("FRIGATE HUNT", "A Hollow frigate is anchoring in the rings. Bring torpedoes.", "Destroy the frigates", E_RINGS, OBJ_DESTROY, 3, w(0, 3, 2, 0, 2, 3), 0, 0, 2, 2),
        new Mission("THE CITADEL", "We found their fortress. Drop the shield generators so the fleet can move in.", "Destroy the shield generators", E_CITADEL, OBJ_DESTROY, 3, w(0, 4, 2, 0, 3, 3), 0, 4, 8, 0),
        new Mission("HEART OF THE CITADEL", "The turrets on the forts hold a shield around the core. Silence all six, hit the core, then get clear before it blows.", "Destroy the turrets, then the core", E_CITADEL, OBJ_CORE_RUN, 3, w(0, 3, 3), 0, 0, 6, 0),
        new Mission("FLAGSHIP", "Their flagship got away from the Citadel. Its reactor is shielded while the engines run. Knock out all three, then fly the trench.", "Sink the dreadnought", E_ORBIT, OBJ_CAPITAL, 3, w(2, 2, 0, 0, 3, 1), 0, 0, 0, 0).capitals(1),
        new Mission("SHADOW OVER TITAN", "One last dreadnought is holding over Titan with everything they have left. End this.", "Sink the last dreadnought", E_SURFACE, OBJ_CAPITAL, 3, w(0, 3, 1, 0, 3, 2), 0, 0, 0, 0).capitals(1),
    };

    public static final String[] DIFFICULTY = {"CADET", "PILOT", "ACE"};
    public static final float[] DIFF_ENEMY_DMG = {0.55f, 0.85f, 1.2f};
    /**
     * How hard computer pilots press a person, by difficulty. Only one of them at a time may go for a missile lock.
     * After a missile, a roll or a broken lock nobody tries again for DIFF_CALM seconds. Their locks take DIFF_LOCK
     * times as long as yours, their missiles turn at CHASE_FAR radians a second from afar and at DIFF_CHASE within
     * CHASE_CLOSE meters (at .06 a hard turn often shakes them, at .15 it takes boost), and DIFF_GUNS of them may shoot
     * at once.
     */
    public static final float[] DIFF_CALM = {25, 16, 9}, DIFF_LOCK = {2.6f, 2, 1.4f}, DIFF_CHASE = {.06f, .1f, .15f};
    public static final float CHASE_FAR = .8f, CHASE_CLOSE = 200;
    public static final int[] DIFF_GUNS = {1, 2, 3};
    public static final float[] DIFF_ENEMY_AIM = {0.55f, 0.8f, 1f};
}
