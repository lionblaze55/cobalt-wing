package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.content.ShipModule;
import java.net.SocketAddress;
import java.util.ArrayList;
import java.util.Random;

/**
 * A match before it starts: the mode, the arena and who flies on which side. Bot Battle and the host of a shared game
 * both fill one in, on the same screen.
 */
public final class MatchSetup {
    /** A place in the match, for a person or a bot. The first one belongs to whoever is setting it up. */
    public static final class Seat {
        public final int id;
        public String name;
        public int team;
        public boolean bot;
        public Loadout loadout;
        /** Bots only: CADET, PILOT or ACE. */
        public int skill;

        public final SocketAddress addr; // The phone of a guest

        Seat(int id, String n, int team, Loadout l, boolean bot, SocketAddress a) {
            this.id = id;
            name = n;
            this.team = team;
            loadout = l;
            this.bot = bot;
            addr = a;
        }
    }

    public static final int MAX_SHIPS = 16, TEAM_MAX = MAX_SHIPS / 2, SCORE_LIMIT = 15;
    private static final String[] BOT_NAMES = {
        "ARGUS", "BANE", "CINDER", "DUSK", "EMBER", "FLINT", "GALE", "HAVOC", "IRON", "JINX", "KNAVE", "LYNX", "MORROW",
        "NOVA", "ONYX", "PYRE"
    };

    public int mode = World.MODE_TDM, env = Env.ORBIT;
    /** What new bots get, and how hard the enemy is in co-op. */
    public int difficulty;

    public final ArrayList<Seat> seats = new ArrayList<>();
    private int nextId;
    private final Random dice;

    public MatchSetup(String name, Loadout l, int difficulty, int bots, Random dice) {
        this.dice = dice;
        this.difficulty = difficulty;
        sit(name, 0, l, false, null);
        setBots(bots);
    }

    public Seat own() {
        return seats.get(0);
    }

    public boolean coop() {
        return mode == World.MODE_SURVIVAL;
    }

    public int count(int team) {
        int n = 0;
        for (Seat s : seats) {
            if (s.team == team) {
                n++;
            }
        }
        return n;
    }

    public int smaller() {
        return count(0) <= count(1) ? 0 : 1;
    }

    /** Whether a match can start: against each other, both sides need somebody. */
    public boolean ready() {
        return coop() || count(0) > 0 && count(1) > 0;
    }

    public Seat sit(String name, int team, Loadout l, boolean bot, SocketAddress a) {
        Seat s = new Seat(nextId++, name, team, l, bot, a);
        s.skill = difficulty;
        seats.add(s);
        return s;
    }

    /** Adds a bot to a side, or to the smaller one for -1. Returns null if there is no room. */
    public Seat addBot(int team) {
        if (team < 0) {
            team = smaller();
        }
        if (count(team) >= TEAM_MAX) {
            return null;
        }
        Loadout l = new Loadout(
                dice.nextInt(ShipClass.PLAYABLE),
                dice.nextInt(3),
                dice.nextInt(2),
                ShipModule.SHIELD,
                ShipModule.BURNER,
                ShipModule.THRUST);
        l.fighter = dice.nextBoolean();
        return sit(botName(), team, l, true, null);
    }

    public String botName() {
        for (String n : BOT_NAMES) {
            boolean used = false;
            for (Seat s : seats) {
                used |= s.name.equals(n);
            }
            if (!used) {
                return n;
            }
        }
        return "BOT";
    }

    public void setBots(int n) {
        for (int i = seats.size() - 1; i >= 0; i--) {
            if (seats.get(i).bot) {
                seats.remove(i);
            }
        }
        for (int i = 0; i < n; i++) {
            addBot(-1);
        }
    }

    /** Changes sides, if there is room over there. */
    public boolean switchTeam(Seat s) {
        if (count(1 - s.team) >= TEAM_MAX) {
            return false;
        }
        s.team = 1 - s.team;
        return true;
    }

    /** The skill every bot has, or -1 if they differ. */
    public int skill() {
        for (Seat s : seats) {
            if (s.bot && s.skill != difficulty) {
                return -1;
            }
        }
        return difficulty;
    }

    /** Sets the difficulty and every bot's skill: evens them out first, and then goes up one. */
    public void nextSkill() {
        if (skill() >= 0) {
            difficulty = (difficulty + 1) % 3;
        }
        for (Seat s : seats) {
            s.skill = difficulty;
        }
    }

    /** The seats as the match will have them. */
    public ArrayList<Slot> slots() {
        ArrayList<Slot> list = new ArrayList<>();
        for (Seat s : seats) {
            Slot o = new Slot(s.name, coop() ? 0 : s.team, s.loadout, s.bot);
            if (s.bot) {
                o.skill = s.skill;
            }
            list.add(o);
        }
        return list;
    }

    /** An empty side gets a bot rather than nobody. */
    public Config config(long seed) {
        if (!ready()) {
            addBot(count(0) == 0 ? 0 : 1);
        }
        Config c = new Config();
        c.mode = mode;
        c.env = env;
        c.difficulty = difficulty;
        c.seed = seed;
        c.scoreLimit = SCORE_LIMIT;
        c.roster = slots();
        return c;
    }
}
