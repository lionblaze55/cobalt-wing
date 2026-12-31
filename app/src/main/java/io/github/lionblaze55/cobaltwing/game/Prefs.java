package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.content.PaintJob;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.Names;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.render.Camera;
import java.util.ArrayList;
import java.util.HashMap;

/** Settings and progress, and how they are written to the save: a line each, name=value. */
public final class Prefs {
    // Controls
    public static final int CTRL_TILT = 0, CTRL_TOUCH = 1;
    public int control = CTRL_TILT;
    public float sensitivity = 1, stickSize = 1;
    public boolean tiltInvY, tiltInvX, stickInvY, stickInvX, shakeRoll = true;
    // Picture, sound and the rest of the settings
    public static final float FOV_MIN = 40, FOV_MAX = 90;
    public float fov = Camera.DEFAULT_FOV, volume = .8f, musicVol = .5f;
    /** 0 first person with a clear view (how StarPagga played), 1 cockpit, 2 chase. */
    public int view = 0;

    public boolean killCam = true, vibration = true, maxRefresh = true, autoUpdate = true;
    long lastCheck; // For updates, in milliseconds
    public String callsign = "PILOT";
    boolean named; // Asked for a callsign already
    public int difficulty = 0;
    // Ships and progress
    /** Whether you last flew as a fighter. The next flight starts that way, in any ship. */
    boolean fighter;

    public int currentShip = 1;
    public final Loadout[] hangar = new Loadout[ShipClass.PLAYABLE];
    static final int MOST_SAVED = 5; // For each ship
    final ArrayList<Saved> saved = new ArrayList<>();
    /** The name of the saved loadout each ship was last fitted from, or nothing. */
    final String[] from = new String[ShipClass.PLAYABLE];

    public final int[] medals = new int[Mission.ALL.length]; // 0 none, 1 bronze, 2 silver, 3 gold
    public int totalKills, awards, bestWave;
    long dailyDay;
    int dailyBest, dailyStreak;
    int resets; // Guns reset on time so far: the first few come with instructions.
    static final int AWARD_COUNT = 8;

    /** Loadouts kept under a name, for any ship. */
    record Saved(String name, Loadout fit) {}

    // ---- Asking about it ----

    int awardsHeld() {
        return Integer.bitCount(awards & ((1 << AWARD_COUNT) - 1));
    }

    /** The saved loadout with a name, or null. */
    Saved find(int ship, String name) {
        for (Saved s : saved) {
            if (s.fit.ship == ship && s.name.equals(name)) {
                return s;
            }
        }
        return null;
    }

    /** The saved loadout this ship was last fitted from, whatever was changed since, or null. */
    Saved flown(int ship) {
        return find(ship, from[ship]);
    }

    // ---- Reading the save ----

    /** Whether some text is a save of this game, and not just any file. */
    static boolean isSave(String text) {
        Lines s = new Lines(text);
        return s.has("save") && s.has("control") && s.has("load0");
    }

    /** Reads a save. What is missing or makes no sense keeps its standard value, so older saves work. */
    void read(String text) {
        for (int i = 0; i < hangar.length; i++) {
            hangar[i] = Loadout.standard(i);
            from[i] = "";
        }
        if (text == null) {
            return;
        }
        Lines s = new Lines(text);
        boolean old = !s.has("save"); // From before the mission map and today's ships.
        readSettings(s);
        readProgress(s, old);
        readShips(s, old);
    }

    /** Names and limits of the settings. write has the same names. */
    private void readSettings(Lines s) {
        control = s.number("control", control, CTRL_TILT, CTRL_TOUCH);
        sensitivity = s.number("sens", sensitivity, .5f, 1.75f);
        stickSize = s.number("sticksize", stickSize, .5f, 2);
        tiltInvY = s.on("invert", false);
        tiltInvX = s.on("tiltx", false);
        stickInvY = s.on("sticky", tiltInvY); // One setting covered both before 0.9.0.
        stickInvX = s.on("stickx", false);
        shakeRoll = s.on("shake", true);
        fov = s.number("fov", fov, FOV_MIN, FOV_MAX);
        volume = s.number("vol", volume, 0, 1f);
        musicVol = s.number("music", musicVol, 0, 1f);
        view = s.number("view", s.on("cockpit", false) ? 1 : 0, 0, 2);
        killCam = s.on("killcam", true);
        vibration = s.on("vibration", true);
        maxRefresh = s.on("hz", true);
        autoUpdate = s.on("autoupdate", true);
        try {
            lastCheck = Long.parseLong(s.get("lastcheck", "0"));
        } catch (NumberFormatException e) {
            lastCheck = 0;
        }
        callsign = Names.pilot(s.get("name", callsign));
        named = s.on("named", false);
        difficulty = s.number("difficulty", difficulty, 0, 2);
    }

    /** Medals, records and awards. */
    private void readProgress(Lines s, boolean old) {
        totalKills = s.number("kills", 0, 0, Integer.MAX_VALUE);
        awards = s.number("awards", 0, 0, Integer.MAX_VALUE);
        bestWave = s.number("bestwave", 0, 0, Integer.MAX_VALUE);
        resets = s.number("resets", 0, 0, Integer.MAX_VALUE);
        dailyDay = s.number("dailyday", 0, 0, Integer.MAX_VALUE);
        dailyBest = s.number("dailybest", 0, 0, Integer.MAX_VALUE);
        dailyStreak = s.number("dailystreak", 0, 0, Integer.MAX_VALUE);
        for (int i = 0; i < medals.length; i++) {
            medals[i] = s.number("medal" + (old ? oldPlace(i) : i), 0, 0, 3);
        }
    }

    /** The ships as they are fitted, and the loadouts saved under a name. The medals have to be read by now. */
    private void readShips(Lines s, boolean old) {
        currentShip = old ? ShipClass.TALON : s.number("ship", currentShip, 0, ShipClass.PLAYABLE - 1);
        for (int i = 0; i < hangar.length && !old; i++) {
            if (s.has("load" + i)) {
                try {
                    Loadout l = Loadout.decode(s.get("load" + i, ""));
                    l.ship = i;
                    l.sanitize();
                    hangar[i] = l;
                } catch (RuntimeException e) {
                    /* Damaged: it keeps the standard fit. */
                }
            }
        }
        fighter = s.on("fighter", hangar[currentShip].fighter); // Before 0.17.1 each ship had its own.
        saved.clear();
        for (int i = 0; s.has("fit" + i); i++) {
            String[] fit = s.get("fit" + i, "").split(";", 2);
            Loadout l = Loadout.decode(fit[0]);
            if (fit.length == 2
                    && l.ship < ShipClass.PLAYABLE
                    && saved.stream().filter(o -> o.fit.ship == l.ship).count() < MOST_SAVED) {
                saved.add(new Saved(Names.clean(fit[1], "LOADOUT", 16), l));
            }
        }
        for (int i = 0; i < from.length; i++) {
            from[i] = Names.clean(s.get("from" + i, ""), "", 16);
        }
        saved.forEach(o -> o.fit.fighter = false);
        for (Loadout l : hangar) {
            l.fighter = false;
            if (PaintJob.ALL[l.paint].points() > PaintJob.medalPoints(medals)) {
                l.paint = 0; // Not earned yet
            }
        }
    }

    /** Old saves had no free flight and no second tutorial, so their medals sit two places earlier. */
    private static int oldPlace(int mission) {
        return mission == 1 ? 0 : mission >= Mission.FIRST ? mission - 2 : -1;
    }

    /**
     * The lines of a save. A value that can't be read falls back to its default on its own, so one bad line never costs
     * the rest.
     */
    private static final class Lines {
        private final HashMap<String, String> map = new HashMap<>();

        Lines(String text) {
            for (String line : text.split("\r?\n")) {
                int e = line.indexOf('=');
                if (e > 0) {
                    map.put(line.substring(0, e), line.substring(e + 1));
                }
            }
        }

        boolean has(String name) {
            return map.containsKey(name);
        }

        String get(String name, String other) {
            String v = map.get(name);
            return v == null ? other : v;
        }

        boolean on(String name, boolean other) {
            String v = map.get(name);
            return "1".equals(v) || other && !"0".equals(v);
        }

        int number(String name, int other, int min, int max) {
            try {
                return Math.max(
                        min, Math.min(max, Integer.parseInt(get(name, "").trim())));
            } catch (NumberFormatException e) {
                return other;
            }
        }

        float number(String name, float other, float min, float max) {
            try {
                float v = Float.parseFloat(get(name, "").trim());
                return Float.isNaN(v) ? other : V3.clamp(v, min, max);
            } catch (NumberFormatException e) {
                return other;
            }
        }
    }

    // ---- Writing it ----

    /** Everything as lines of name=value. */
    String write() {
        StringBuilder s = new StringBuilder();
        put(s, "save", 2);
        put(s, "control", control);
        put(s, "sens", sensitivity);
        put(s, "sticksize", stickSize);
        put(s, "invert", tiltInvY);
        put(s, "tiltx", tiltInvX);
        put(s, "sticky", stickInvY);
        put(s, "stickx", stickInvX);
        put(s, "shake", shakeRoll);
        put(s, "fov", fov);
        put(s, "vol", volume);
        put(s, "music", musicVol);
        put(s, "view", view);
        put(s, "killcam", killCam);
        put(s, "vibration", vibration);
        put(s, "hz", maxRefresh);
        put(s, "autoupdate", autoUpdate);
        put(s, "lastcheck", lastCheck);
        put(s, "name", callsign);
        put(s, "named", named);
        put(s, "difficulty", difficulty);
        put(s, "ship", currentShip);
        put(s, "fighter", fighter);
        put(s, "kills", totalKills);
        put(s, "awards", awards);
        put(s, "bestwave", bestWave);
        put(s, "resets", resets);
        put(s, "dailyday", dailyDay);
        put(s, "dailybest", dailyBest);
        put(s, "dailystreak", dailyStreak);
        for (int i = 0; i < hangar.length; i++) {
            put(s, "load" + i, hangar[i].encode());
            put(s, "from" + i, from[i]);
        }
        for (int i = 0; i < saved.size(); i++) {
            put(s, "fit" + i, saved.get(i).fit.encode() + ";" + saved.get(i).name);
        }
        for (int i = 0; i < medals.length; i++) {
            put(s, "medal" + i, medals[i]);
        }
        return s.toString();
    }

    private static void put(StringBuilder s, String name, Object value) {
        s.append(name)
                .append('=')
                .append(value instanceof Boolean ? (Boolean) value ? 1 : 0 : value)
                .append('\n');
    }
}
