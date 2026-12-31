package io.github.lionblaze55.cobaltwing.core;

import java.util.ArrayList;
import java.util.function.ToDoubleFunction;

/**
 * The line about each pilot in the table after a match. First come the titles: each goes to the one pilot who earned it,
 * if they don't have a better one yet. Whoever is left gets a plain fact about their match. The host picks them, and the
 * other phones are only told which.
 */
public enum Remark {
    NONE(""),
    // Titles, best first
    RAILS("LANDED # RAILGUN SHOTS"),
    LIFE("# KILLS IN ONE LIFE"),
    RAMMED("RAMMED # TO PIECES"),
    FARTHEST("LONGEST HIT: # M"),
    RIVAL("SHOT DOWN @ # TIMES"),
    AIM("BEST AIM: #% ON TARGET"),
    DAMAGE("MOST DAMAGE"),
    MISSILES("LANDED # MISSILES"),
    SHAKEN("SHOOK OFF # MISSILES"),
    GOALS("DID THE MOST FOR THE GOAL"),
    FIRST("FIRST KILL OF THE MATCH"),
    UNTOUCHED("NEVER SHOT DOWN"),
    BOOSTER("LONGEST ON BOOST: # S"),
    LAST("LAST KILL OF THE MATCH"),
    ROLLER("MOST ROLLS: #"),
    TRIGGER("MOST SHOTS FIRED: #"),
    LOST("LOST THE MOST SHIPS: #"),
    // Plain facts
    PREY("SHOT DOWN BY @ # TIMES"),
    CRASHED("FLEW INTO THINGS: # SHIPS LOST"),
    GOT("SHOT DOWN @"),
    TRIED("# DAMAGE DONE, NO KILLS"),
    SPRAY("FIRED # SHOTS"),
    QUIET("NEVER FIRED A SHOT");

    /** # is a number and @ the name of another pilot. */
    private final String words;

    Remark(String words) {
        this.words = words;
    }

    public static String of(World w, Ship s) {
        String who = s.remarkWho >= 0 && s.remarkWho < w.ships.size() ? w.ships.get(s.remarkWho).name : "";
        return s.remark.words.replace("#", "" + s.remarkN).replace("@", who);
    }

    /** Finds everyone's line, once. */
    public static void giveAll(World w) {
        ArrayList<Ship> all = w.standings();
        if (all.isEmpty() || all.get(0).remark != NONE) {
            return;
        }
        boolean several = all.size() > 1;
        most(all, RAILS, 2, s -> s.railHits);
        most(all, LIFE, 3, s -> s.bestStreak);
        most(all, RAMMED, 1, s -> s.rams);
        most(all, FARTHEST, 600, s -> s.farthest);
        rival(all);
        if (several) {
            most(all, AIM, 10, s -> s.shots < 40 ? 0 : Math.min(100, 100.0 * s.hits / s.shots));
            most(all, DAMAGE, 100, s -> s.dealt);
        }
        most(all, MISSILES, 3, s -> s.missileHits);
        most(all, SHAKEN, 2, s -> s.shaken);
        if (several) {
            most(all, GOALS, 1, s -> s.goals);
            most(all, FIRST, 1, s -> s.id == w.firstKill ? 1 : 0);
        }
        most(all, UNTOUCHED, 1, s -> s.deaths == 0 && s.dealt > 0 ? 1 : 0);
        if (several) {
            most(all, BOOSTER, 20, s -> s.boosted);
            most(all, LAST, 1, s -> s.id == w.lastKill ? 1 : 0);
            most(all, ROLLER, 5, s -> s.rolls);
            most(all, TRIGGER, 100, s -> s.shots);
            most(all, LOST, 2, s -> s.deaths);
        }
        for (Ship s : all) {
            if (s.remark == NONE) {
                plain(w, s);
            }
        }
    }

    /** Gives a title to whoever has the most of something, if that is enough and they have no line yet. */
    private static void most(ArrayList<Ship> all, Remark title, double enough, ToDoubleFunction<Ship> count) {
        Ship best = null;
        double top = 0;
        for (Ship s : all) {
            double n = count.applyAsDouble(s);
            if (n >= enough && n > top) {
                best = s;
                top = n;
            }
        }
        if (best != null) {
            give(best, title, (int) Math.round(top), -1);
        }
    }

    /** Who shot the same pilot down again and again. */
    private static void rival(ArrayList<Ship> all) {
        Ship best = null;
        int top = 2, whom = -1;
        for (Ship s : all) {
            for (Ship by : all) {
                int n = by.id < s.downedBy.length ? s.downedBy[by.id] : 0;
                if (n > top) {
                    best = by;
                    top = n;
                    whom = s.id;
                }
            }
        }
        if (best != null) {
            give(best, RIVAL, top, whom);
        }
    }

    /** What to say about a pilot who wasn't the best at anything. */
    private static void plain(World w, Ship s) {
        int by = 0;
        for (int i = 1; i < s.downedBy.length; i++) {
            if (s.downedBy[i] > s.downedBy[by]) {
                by = i;
            }
        }
        if (s.downedBy[by] > 1) {
            give(s, PREY, s.downedBy[by], by);
        } else if (s.crashes > 1) {
            give(s, CRASHED, s.crashes, -1);
        } else if (s.kills > 0) {
            for (Ship o : w.ships) {
                if (s.id < o.downedBy.length && o.downedBy[s.id] > 0) {
                    give(s, o.downedBy[s.id] > 1 ? RIVAL : GOT, o.downedBy[s.id], o.id);
                }
            }
        } else if (s.dealt >= 1) {
            give(s, TRIED, Math.round(s.dealt), -1);
        }
        // These always fit.
        if (s.shots > 0) {
            give(s, SPRAY, s.shots, -1);
        } else {
            give(s, QUIET, 0, -1);
        }
    }

    private static void give(Ship s, Remark r, int n, int who) {
        if (s.remark == NONE) {
            s.remark = r;
            s.remarkN = n;
            s.remarkWho = who;
        }
    }
}
