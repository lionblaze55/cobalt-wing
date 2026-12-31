package io.github.lionblaze55.cobaltwing.content;

import java.util.Arrays;

/** The campaign, and what a mission is made of. The daily patrol builds its own from the same parts. */
public final class Mission {
    /** What it takes to win. */
    public static final int ELIMINATE = 0, DEFEND = 1, DESTROY = 2, CORE_RUN = 3, TRAINING = 4, FREE = 5, CAPITAL = 6;

    /** Missions before this index are free flight and the tutorials. */
    public static final int FIRST = 3;

    /** The mission that teaches missiles and locks. Its last drones carry a few. */
    public static final int DOGFIGHTING = 2;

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
                        "Welcome to Cobalt Squadron. Destroy the practice drones. They do not shoot back.",
                        "Destroy all practice drones")
                .in(Env.ORBIT)
                .objective(TRAINING)
                .wave(4, 0, 0)
                .tips(
                        "Steer until a drone sits inside the ring.",
                        "Hold the laser button, bottom right, and aim at the box ahead of the drone. Green means your"
                                + " shots bend toward it.",
                        "Hold BOOST to catch a drone that is getting away. It refills when you let go.",
                        "Press ROLL while you steer to one side. You slide that way, out of the line of fire.",
                        "The arrows at the edge of the ring point at drones you cannot see.",
                        "Slide the speed gauge down to turn tighter."),
        new Mission(
                        "DOGFIGHTING",
                        "These drones shoot back. Use missiles, and break their locks when they fire at you.",
                        "Destroy the live drones")
                .in(Env.ORBIT)
                .objective(ELIMINATE)
                .wave(1, 0, 0)
                .wave(2, 0, 0)
                .tips(
                        "Keep a drone inside the ring. White brackets will close on it.",
                        "When the brackets stop flashing, press the missile button.",
                        "Slow beeps mean someone is locking on to you. Turn away before they finish. If MISSILE"
                                + " flashes, press ROLL, or turn hard and boost.",
                        "Shields recharge when you stay out of fire for a few seconds."),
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

    /** Radio hints spoken a few seconds apart. Used by the tutorials. */
    public String[] tips;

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

    public Mission tips(String... tips) {
        this.tips = tips;
        return this;
    }
}
