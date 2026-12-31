package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Difficulty;
import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.content.ShipModule;
import java.util.Random;

/**
 * The daily patrol: one mission a day with a twist, worked out from the date alone. Every phone comes to the
 * same answer on its own, so scores can be compared without a server.
 */
public final class Daily {
    /** The day's twist. NONE is only used outside the daily patrol. */
    public static final int NONE = 0,
            GLASS = 1,
            NO_SHIELDS = 2,
            MISSILES = 3,
            ACES = 4,
            FULL_THROTTLE = 5,
            LOANER = 6,
            SWARM = 7;

    public static final String[] TWIST_NAMES = {
        "", "GLASS CANNONS", "NO SHIELDS", "MISSILE STORM", "ACE HUNT", "FULL THROTTLE", "LOANER SHIP", "SWARM"
    };
    public static final String[] TWIST_INFO = {
        "",
        "Every hit does far more damage, yours and theirs.",
        "Nobody has a shield. Hulls are a little tougher.",
        "Missiles reload themselves. Guns hit half as hard.",
        "An ace leads every wave.",
        "Everyone flies 30% faster.",
        "Everybody flies the same borrowed ship today.",
        "Twice the drones."
    };

    /** Days since 1970. It decides everything else. */
    public final long day;

    public final int twist, env;
    public final long seed;
    public final Mission mission;
    /** The borrowed ship, or null to fly your own. */
    public final Loadout loaner;

    /** day counts from 1 January 1970. */
    public Daily(long day) {
        this.day = day;
        // Stirred well, or neighboring days would come out alike.
        long z = (day + 1) * 0x9E3779B97F4A7C15L;
        z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
        seed = z ^ z >>> 31;
        Random r = new Random(seed);
        r.nextInt();
        // The same twist or arena never comes up two days running.
        twist = 1 + cycle(day, 7, 3);
        env = cycle(day, Env.ALL.length, 5);
        boolean sunday = Math.floorMod(day + 4, 7) == 0; // Day 0 was a Thursday.
        int kind = sunday ? 2 : r.nextInt(3);
        int swarm = twist == SWARM ? 2 : 1;
        int[][] waves = {
            {(2 + r.nextInt(2)) * swarm, 1, 0},
            {r.nextInt(2) * swarm + (swarm - 1), 2 + r.nextInt(2), 0},
            {(swarm - 1) * 2, 2, 1 + r.nextInt(2)}
        };
        String[] first = {"IRON", "SILENT", "BROKEN", "COLD", "DISTANT", "HOLLOW", "SECOND", "BLACK", "LONG", "PALE"};
        String[] second = {
            "LANTERN", "HARBOR", "ANVIL", "VIGIL", "MERIDIAN", "ORCHARD", "SIGNAL", "TIDE", "CORRIDOR", "WINTER"
        };
        String name = first[r.nextInt(first.length)] + " " + second[r.nextInt(second.length)];
        if (kind == 0) {
            mission = new Mission(
                            name,
                            "Three groups of Hollow are crossing our lines. One ship, one life. Make it count.",
                            "Clear three waves")
                    .in(env)
                    .objective(Mission.ELIMINATE)
                    .wingmen(1)
                    .waves(waves);
        } else if (kind == 1) {
            mission = new Mission(
                            name,
                            "The Hollow set up generators here overnight. One ship, one life. Take them all down.",
                            "Destroy all generators")
                    .in(env)
                    .objective(Mission.DESTROY)
                    .wingmen(1)
                    .waves(waves)
                    .generators(3)
                    .turrets(4);
        } else {
            mission = new Mission(
                            name,
                            "A dreadnought is passing through. One ship, one life. Engines first, then the reactor.",
                            "Sink the dreadnought")
                    .in(env)
                    .objective(Mission.CAPITAL)
                    .wingmen(2)
                    .waves(waves[0], waves[1])
                    .capitals(1);
        }
        if (twist == LOANER) {
            loaner = new Loadout(
                    r.nextInt(ShipClass.PLAYABLE),
                    r.nextInt(3),
                    r.nextInt(2),
                    1 + r.nextInt(4),
                    5 + r.nextInt(2),
                    ShipModule.ARMOR);
        } else {
            loaner = null;
        }
    }

    /** Steps through n choices in a scrambled order without repeating until all have been seen. */
    private static int cycle(long day, int n, int salt) {
        long round = Math.floorDiv(day, (long) n);
        int[] order = shuffled(n, round, salt), before = shuffled(n, round - 1, salt);
        if (order[0] == before[n - 1]) {
            int t = order[0];
            order[0] = order[1];
            order[1] = t;
        }
        return order[(int) Math.floorMod(day, (long) n)];
    }

    /** The numbers from 0 to n - 1 in an order that depends on the round. */
    private static int[] shuffled(int n, long round, int salt) {
        Random r = new Random(round * 104729 + salt);
        int[] o = new int[n];
        for (int i = 0; i < n; i++) {
            o[i] = i;
        }
        for (int i = n - 1; i > 1; i--) {
            int j = r.nextInt(i + 1), t = o[i];
            o[i] = o[j];
            o[j] = t;
        }
        // The last two places stay out of the swap that keeps rounds apart, so a round's end is what it says it is.
        return o;
    }

    public Config config(String name, Loadout own) {
        Config c = new Config();
        // Always Pilot, so scores compare.
        c.mode = World.MODE_CAMPAIGN;
        c.custom = mission;
        c.twist = twist;
        c.seed = seed;
        c.difficulty = Difficulty.PILOT;
        c.roster.add(new Slot(name, 0, loaner != null ? loaner : own, false));
        return c;
    }

    /** Kills count, then finishing: speed and what is left of the ship. */
    public static int score(World w, Ship me, boolean won) {
        int s = w.points;
        if (won) {
            s += 1000 + Math.max(0, 300 - (int) w.time) * 5 + Math.round(500 * V3.clamp(me.hull / me.st.hull, 0, 1));
        }
        return s;
    }
}
