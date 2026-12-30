package io.github.lionblaze55.cobaltwing.core;

/** A place in a match: who sits there and what they fly. World makes a Ship for each. */
public final class Slot {
    public String name;
    public int team;
    public Loadout loadout;
    public boolean bot;
    /** How good a bot is, as a difficulty, or -1 for the one the match is set to. */
    public int skill = -1;

    public Slot(String n, int t, Loadout l, boolean b) {
        name = n;
        team = t;
        loadout = l;
        bot = b;
    }
}
