package io.github.lionblaze55.cobaltwing.core;

/** What a player tells their wingmen to do. */
public final class Orders {
    public static final int FREE = 0, ATTACK = 1, COVER = 2, REGROUP = 3;
    public static final String[] NAMES = {"FREE", "ATTACK", "COVER ME", "REGROUP"};

    private final World world;

    /** The standing order for each team's bots, who gave it, and the target of an attack order. */
    public final int[] given = new int[2], by = {-1, -1}, target = {-1, -1};

    Orders(World world) {
        this.world = world;
    }

    /** The first of a team's bots still flying: the one who answers on the radio. Null if there are none. */
    public Ship wingman(int team) {
        for (Ship s : world.ships) {
            if (s.bot && s.active && s.alive && s.team == team && !s.name.startsWith("HOLLOW")) {
                return s;
            }
        }
        return null;
    }

    /** Steps through the orders. Asking for an attack again with something new in the sights moves the attack there. */
    void give(Ship s) {
        Ship w = wingman(s.team);
        if (w == null || !s.human) {
            return;
        }
        int t = s.team, next = (given[t] + 1) % 4;
        if (given[t] == ATTACK && s.target >= 0 && s.target != target[t]) {
            next = ATTACK;
        }
        if (next == ATTACK && s.target < 0) {
            next = COVER;
        }
        given[t] = next;
        by[t] = s.id;
        target[t] = next == ATTACK ? s.target : -1;
        for (Ship o : world.ships) {
            if (o.bot && o.team == t) {
                o.thinkT = 0;
            }
        }
        world.emit(Event.ORDER, s.id, next, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
        world.comm(w.name + ": "
                + (next == ATTACK
                        ? "On your target."
                        : next == COVER
                                ? "Covering you."
                                : next == REGROUP ? "Forming up on you." : "Breaking off. Hunting on our own."));
    }
}
