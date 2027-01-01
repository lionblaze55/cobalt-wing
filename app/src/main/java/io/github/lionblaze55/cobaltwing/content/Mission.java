package io.github.lionblaze55.cobaltwing.content;

import java.util.Arrays;

/** The campaign, and what a mission is made of. The daily patrol builds its own from the same parts. */
public final class Mission {
    /** What it takes to win. */
    public static final int ELIMINATE = 0, DEFEND = 1, DESTROY = 2, CORE_RUN = 3, FREE = 4, CAPITAL = 5;

    /** Missions before this index are free flight and the tutorials. */
    public static final int FIRST = 3;

    /** The first tutorial. The second one follows it. */
    public static final int BOOT_CAMP = 1, DOGFIGHTING = 2;

    public static final Mission[] ALL = {
        new Mission(
                        "FREE FLIGHT",
                        "Open space and no enemies. Fly as long as you like, then leave from the pause menu.",
                        "Fly freely")
                .in(Env.ORBIT)
                .objective(FREE)
                .tips(
                        "Tilt to steer, or drag on the left half of the screen if you use the stick. The gauge on the"
                                + " right is your speed.",
                        "Slower speeds turn tighter. Tap the button under the view, top left, to change between"
                                + " interceptor and fighter.",
                        "A grid marks the edge of the combat zone. It is solid and flying into it hurts, so turn the"
                                + " way the arrow points."),
        new Mission(
                        "BOOT CAMP",
                        "Welcome to Cobalt Squadron. Learn to steer, set your speed and shoot, one step at a time."
                                + " Nothing here shoots back. It takes about three minutes.",
                        "Finish the lessons")
                .in(Env.ORBIT)
                .lessons(Lesson.BOOT_CAMP),
        new Mission(
                        "DOGFIGHTING",
                        "Lock on, fire missiles, and learn to shake off theirs. Then put it all to use against drones"
                                + " that shoot back.",
                        "Finish the lessons")
                .in(Env.ORBIT)
                .lessons(Lesson.DOGFIGHTING),
        new Mission(
                        "FIRST CONTACT",
                        "Unknown craft crossed the lunar line. We call them the Hollow. Intercept them.",
                        "Destroy all raiders")
                .in(Env.ORBIT)
                .objective(ELIMINATE)
                .wingmen(1)
                .wave(3, 0, 0)
                .tips("Tap WING, top left, to give your wingman orders: attack your target, cover you, or form up."),
        new Mission("OUTER PATROL", "A second group followed the first. Expect a wave behind them.", "Clear both waves")
                .in(Env.ORBIT)
                .objective(ELIMINATE)
                .wingmen(1)
                .wave(3, 0, 0)
                .wave(2, 2, 0),
        new Mission(
                        "ROCK HOPPING",
                        "They are hiding in the Kuiper Belt. Fly tight and watch your nose.",
                        "Clear the asteroid field")
                .in(Env.BELT)
                .objective(ELIMINATE)
                .wingmen(1)
                .wave(2, 2, 0)
                .wave(3, 2, 0),
        new Mission(
                        "SALVAGE RUN",
                        "Our transports are hauling parts out of Luna Shipyard. Keep them alive.",
                        "Protect the transports")
                .in(Env.YARD)
                .objective(DEFEND)
                .wingmen(2)
                .wave(3, 1, 0)
                .wave(2, 3, 0)
                .wave(0, 4, 1)
                .transports(3),
        new Mission(
                        "HOLLOW LIGHT",
                        "Jammer beacons inside the nebula are blinding the fleet. Radar will not help you.",
                        "Destroy the jammer beacons")
                .in(Env.NEBULA)
                .objective(DESTROY)
                .wingmen(1)
                .wave(2, 2, 0)
                .wave(0, 3, 0)
                .generators(4),
        new Mission("RING RUNNERS", "Hunters are using Saturn's rings for cover. Go in after them.", "Clear the rings")
                .in(Env.RINGS)
                .objective(ELIMINATE)
                .wingmen(2)
                .wave(0, 3, 1)
                .wave(2, 2, 2),
        new Mission(
                        "DOCKYARD SIEGE",
                        "The Hollow took the shipyard. Knock out the generators and their guns.",
                        "Destroy all generators")
                .in(Env.YARD)
                .objective(DESTROY)
                .wingmen(2)
                .wave(2, 3, 0)
                .wave(0, 3, 1)
                .generators(3)
                .turrets(5),
        new Mission(
                        "CONVOY HOME",
                        "Civilian ships are running for Earth with nothing but us around them.",
                        "Protect the convoy")
                .in(Env.ORBIT)
                .objective(DEFEND)
                .wingmen(2)
                .wave(4, 2, 0)
                .wave(0, 4, 1)
                .wave(2, 2, 2)
                .transports(4),
        new Mission(
                        "STORM FRONT",
                        "An ion storm covers their fleet's withdrawal. Stop the hunters leaving.",
                        "Clear the storm")
                .in(Env.STORM)
                .objective(ELIMINATE)
                .wingmen(2)
                .wave(0, 3, 2)
                .wave(0, 2, 3),
        new Mission(
                        "LANDFALL",
                        "They have landed on Titan. Stay low and destroy the emplacements.",
                        "Destroy the ground generators")
                .in(Env.SURFACE)
                .objective(DESTROY)
                .wingmen(2)
                .wave(2, 2, 0)
                .wave(0, 3, 1)
                .generators(4)
                .turrets(6),
        new Mission(
                        "CANYON SWEEP",
                        "The remaining raiders are in the ridges. Do not hit the ground.",
                        "Clear the surface")
                .in(Env.SURFACE)
                .objective(ELIMINATE)
                .wingmen(2)
                .wave(0, 4, 1)
                .wave(0, 3, 3),
        new Mission(
                        "FRIGATE HUNT",
                        "A Hollow frigate is anchoring in the rings. Bring torpedoes.",
                        "Destroy the frigates")
                .in(Env.RINGS)
                .objective(DESTROY)
                .wingmen(3)
                .wave(0, 3, 2)
                .wave(0, 2, 3)
                .turrets(2)
                .frigates(2),
        new Mission(
                        "THE CITADEL",
                        "We found their fortress. Drop the shield generators so the fleet can move in.",
                        "Destroy the shield generators")
                .in(Env.CITADEL)
                .objective(DESTROY)
                .wingmen(3)
                .wave(0, 4, 2)
                .wave(0, 3, 3)
                .generators(4)
                .turrets(8),
        new Mission(
                        "HEART OF THE CITADEL",
                        "The turrets on the forts hold a shield around the core. Silence all six, hit the core, then"
                                + " get clear before it blows.",
                        "Destroy the turrets, then the core")
                .in(Env.CITADEL)
                .objective(CORE_RUN)
                .wingmen(3)
                .wave(0, 3, 3)
                .turrets(6),
        new Mission(
                        "FLAGSHIP",
                        "Their flagship got away from the Citadel. Its reactor is shielded while the engines run."
                                + " Knock out all three, then fly the trench.",
                        "Sink the dreadnought")
                .in(Env.ORBIT)
                .objective(CAPITAL)
                .wingmen(3)
                .wave(2, 2, 0)
                .wave(0, 3, 1)
                .capitals(1),
        new Mission(
                        "SHADOW OVER TITAN",
                        "One last dreadnought is holding over Titan with everything they have left. End this.",
                        "Sink the last dreadnought")
                .in(Env.SURFACE)
                .objective(CAPITAL)
                .wingmen(3)
                .wave(0, 3, 1)
                .wave(0, 3, 2)
                .capitals(1),
    };

    public final String name, brief, goal;
    public int env, objective, wingmen;

    /** Each wave: drones, raiders, hunters. */
    public int[][] waves = {};

    public int transports, generators, turrets, frigates;

    /** How many dreadnoughts are on the field. */
    public int capitals;

    /** Radio hints spoken a few seconds apart. */
    public String[] tips;

    /** What a tutorial teaches, or null. */
    public Lesson[] lessons;

    public Mission(String name, String brief, String goal) {
        this.name = name;
        this.brief = brief;
        this.goal = goal;
    }

    // ---- What the missions above are written with ----

    public Mission in(int env) {
        this.env = env;
        return this;
    }

    public Mission objective(int objective) {
        this.objective = objective;
        return this;
    }

    public Mission wingmen(int n) {
        wingmen = n;
        return this;
    }

    public Mission wave(int drones, int raiders, int hunters) {
        waves = Arrays.copyOf(waves, waves.length + 1);
        waves[waves.length - 1] = new int[] {drones, raiders, hunters};
        return this;
    }

    public Mission waves(int[]... waves) {
        this.waves = waves;
        return this;
    }

    public Mission transports(int n) {
        transports = n;
        return this;
    }

    public Mission generators(int n) {
        generators = n;
        return this;
    }

    public Mission turrets(int n) {
        turrets = n;
        return this;
    }

    public Mission frigates(int n) {
        frigates = n;
        return this;
    }

    public Mission capitals(int n) {
        capitals = n;
        return this;
    }

    public Mission lessons(Lesson[] lessons) {
        this.lessons = lessons;
        return this;
    }

    public Mission tips(String... tips) {
        this.tips = tips;
        return this;
    }
}
