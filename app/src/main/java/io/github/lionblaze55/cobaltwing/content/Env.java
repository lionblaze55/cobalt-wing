package io.github.lionblaze55.cobaltwing.content;

/** The places to fight in. */
public final class Env {
    public static final int ORBIT = 0, BELT = 1, YARD = 2, NEBULA = 3, RINGS = 4, STORM = 5, SURFACE = 6, CITADEL = 7;

    /** Which planet hangs in the sky. */
    public static final int EARTH = 1, SATURN = 2, RUST_MOON = 3;

    public static final Env[] ALL = {
        new Env("HIGH ORBIT", "Open space above Earth.", 1500)
                .sky(color(.05f, .10f, .28f), color(.30f, .10f, .34f))
                .sun(color(1.2f, 1.15f, 1f), .55f, .42f, .72f)
                .planet(EARTH),
        new Env("KUIPER BELT", "Dense asteroid field. Watch your nose.", 1300)
                .clutter(170, 0)
                .sky(color(.16f, .08f, .05f), color(.05f, .12f, .20f))
                .sun(color(1.2f, 1f, .85f), -.5f, .3f, .8f),
        new Env("LUNA SHIPYARD", "Orbital construction zone full of girders.", 1300)
                .clutter(18, 90)
                .sky(color(.09f, .10f, .13f), color(.20f, .14f, .10f))
                .sun(color(1.25f, 1.2f, 1.1f), .3f, .7f, -.6f)
                .planet(RUST_MOON),
        new Env("PLASMA NEBULA", "Thick fog. Radar is jammed.", 1200)
                .clutter(40, 0)
                .rockColor(color(.46f, .30f, .50f))
                .sky(color(.45f, .12f, .32f), color(.12f, .10f, .40f))
                .sun(color(1f, .85f, 1f), .1f, .9f, .3f)
                .fog(.0024f, .30f, .10f, .28f)
                .radarJam(),
        new Env("SATURN RINGS", "Ice boulders inside the rings.", 1500)
                .clutter(150, 0)
                .rockColor(color(.72f, .72f, .78f))
                .sky(color(.12f, .10f, .08f), color(.04f, .05f, .12f))
                .sun(color(1.25f, 1.15f, .95f), .75f, .35f, .55f)
                .ring()
                .planet(SATURN),
        new Env("ION STORM", "Lightning and low visibility.", 1200)
                .clutter(30, 0)
                .sky(color(.10f, .20f, .32f), color(.04f, .07f, .14f))
                .sun(color(.85f, .95f, 1.2f), -.4f, .8f, .4f)
                .fog(.0016f, .09f, .16f, .24f)
                .storm(),
        new Env("TITAN SURFACE", "Low flight over rust-colored ridges.", 1400)
                .sky(color(.62f, .36f, .18f), color(.86f, .58f, .28f))
                .sun(color(1.25f, 1.05f, .8f), .5f, .55f, .3f)
                .fog(.0008f, .70f, .44f, .22f)
                .ground(),
        new Env("HOLLOW CITADEL", "Enemy fortress at the edge of the system.", 1400)
                .clutter(24, 30)
                .rockColor(color(.36f, .24f, .26f))
                .sky(color(.22f, .03f, .08f), color(.03f, .03f, .10f))
                .sun(color(1.2f, .85f, .85f), .4f, -.2f, .9f)
                .station(),
    };

    public final String name, blurb;

    /** How far the combat zone reaches from the middle, in meters. */
    public final float arena;

    /** How many asteroids and pieces of the shipyard float around, and the color of the rock. */
    public int rocks, girders;

    public float[] rockColor = color(.50f, .45f, .40f);
    /** How thick the fog is, or 0. */
    public float fog;

    /** Titan's ridges below, Saturn's rings, the Citadel, lightning, and radar that doesn't work. */
    public boolean ground, ring, station, storm, radarJam;

    /** Colors of the sky, the fog and the sun, and where the sun is. */
    public float[] skyA, skyB, fogCol = color(0, 0, 0), sun, sunDir;

    public int planet;

    private Env(String name, String blurb, float arena) {
        this.name = name;
        this.blurb = blurb;
        this.arena = arena;
    }

    private Env clutter(int rocks, int girders) {
        this.rocks = rocks;
        this.girders = girders;
        return this;
    }

    private Env rockColor(float[] color) {
        rockColor = color;
        return this;
    }

    /** The two colors of the clouds behind the stars. */
    private Env sky(float[] a, float[] b) {
        skyA = a;
        skyB = b;
        return this;
    }

    private Env sun(float[] color, float x, float y, float z) {
        sun = color;
        sunDir = new float[] {x, y, z};
        return this;
    }

    private Env fog(float density, float r, float g, float b) {
        fog = density;
        fogCol = color(r, g, b);
        return this;
    }

    private Env ground() {
        ground = true;
        return this;
    }

    private Env ring() {
        ring = true;
        return this;
    }

    private Env station() {
        station = true;
        return this;
    }

    private Env storm() {
        storm = true;
        return this;
    }

    private Env radarJam() {
        radarJam = true;
        return this;
    }

    private Env planet(int planet) {
        this.planet = planet;
        return this;
    }

    private static float[] color(float r, float g, float b) {
        return new float[] {r, g, b};
    }
}
