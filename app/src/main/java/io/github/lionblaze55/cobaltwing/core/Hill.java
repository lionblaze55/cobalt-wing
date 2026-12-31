package io.github.lionblaze55.cobaltwing.core;

import java.util.Random;

/** King of the hill: a sphere that moves around the arena. */
public final class Hill {
    /** How big it is in meters, and how long it stays in one place in seconds. */
    public static final float RADIUS = 150, TIME = 45;

    public static final int LIMIT = 100;

    private final World world;

    /** Where the hill is, and who holds it: -1 nobody, a team, or 2 while both are inside. */
    public final V3 pos = new V3();

    public int owner = -1;
    private int index = -1;
    private final float[] acc = new float[2];

    Hill(World world) {
        this.world = world;
    }

    /** The hill moves on a timer. Its places come from the match seed, so clients work them out for themselves. */
    void step() {
        int i = Math.max(0, (int) ((world.cfg.timeLimit - world.timeLeft) / TIME));
        if (i != index) {
            if (world.authoritative && index >= 0) {
                world.emit(Event.HILL, 0, 0, 0, 0, 0, 0, 0, 0);
            }
            index = i;
            Random r = new Random(world.cfg.seed * 131 + i);
            r.nextInt();
            double t = r.nextFloat() * 6.2832;
            float d = world.env.arena * (i == 0 ? .1f : .2f + .28f * r.nextFloat());
            if (world.env.station) {
                d = 560;
            }
            float x = (float) Math.cos(t) * d, z = (float) Math.sin(t) * d;
            pos.set(x, world.env.ground ? world.height(x, z) + 230 : (r.nextFloat() - .5f) * 260, z);
        }
        boolean a = false, b = false;
        for (Ship s : world.ships) {
            if (s.alive && s.active && s.pos.dist2(pos) < RADIUS * RADIUS) {
                if (s.team == 0) {
                    a = true;
                } else {
                    b = true;
                }
            }
        }
        owner = a && b ? 2 : a ? 0 : b ? 1 : -1;
    }

    /** A point for every second a team holds the hill alone. */
    void rules() {
        world.timeLeft -= World.DT;
        if (owner == 0 || owner == 1) {
            acc[owner] += World.DT;
            if (acc[owner] >= 1) {
                acc[owner] -= 1;
                world.score[owner]++;
            }
            for (Ship s : world.ships) {
                if (s.alive && s.active && s.team == owner && s.pos.dist2(pos) < RADIUS * RADIUS) {
                    s.goals += World.DT;
                }
            }
        }
        if (world.score[0] >= LIMIT) {
            world.state = World.TEAM0_WON;
        } else if (world.score[1] >= LIMIT) {
            world.state = World.TEAM1_WON;
        } else if (world.timeLeft <= 0) {
            world.state = world.onTime();
        }
    }
}
