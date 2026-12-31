package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.render.Ui;
import io.github.lionblaze55.cobaltwing.sound.Synth;

/** The settings screen, and everything about updates. */
final class Settings extends Part {
    Settings(App a) {
        super(a);
    }

    static final String[] VIEW_NAMES = {"FIRST PERSON", "COCKPIT", "CHASE"}, VIEW_SHORT = {"1ST", "COCKPIT", "CHASE"};
    // Keeps far away from GitHub's limit of 60 requests an hour.
    private static final long CHECK_GAP_MS = 6 * 3600 * 1000L;
    boolean checkedThisRun, askedByHand;

    /**
     * Looks for an update when the game opens on the title screen. After LATER it stays quiet for six hours. A failed
     * check is silent.
     */
    void autoCheck() {
        if (checkedThisRun) {
            return;
        }
        checkedThisRun = true;
        if (prefs.autoUpdate && Math.abs(System.currentTimeMillis() - prefs.lastCheck) > CHECK_GAP_MS) {
            askedByHand = false;
            plat.checkForUpdate();
        }
    }

    /** The first time the game opens, ask for a callsign: the name other players see. It only asks once. */
    void askName() {
        if (prefs.named) {
            return;
        }
        prefs.named = true;
        if (prefs.callsign.equals("PILOT")) {
            askCallsign("Choose your callsign", "");
        }
        save();
    }

    boolean updatePopupOpen() {
        Update.State s = plat.update().state;
        return s == Update.State.AVAILABLE
                || s == Update.State.DOWNLOADING
                || s == Update.State.INSTALLING
                || s == Update.State.FAILED && askedByHand;
    }

    private void closeUpdate() {
        plat.update().state = Update.State.NONE;
        prefs.lastCheck = System.currentTimeMillis();
        save();
    }

    void updatePopup(boolean back) {
        Update u = plat.update();
        float W = ui.w, H = ui.h, w = Math.min(520, W - 40), h = 300, x = (W - w) / 2, y = (H - h) / 2, by = y + h - 52;
        ui.rect(0, 0, W, H, 0x020814, .72f);
        ui.plate(x, y, w, h, 12, 0x071226, .98f);
        ui.plateLine(x, y, w, h, 12, 1, Ui.COBALT, .9f);
        boolean busy = u.state == Update.State.DOWNLOADING || u.state == Update.State.INSTALLING;
        if (u.state == Update.State.FAILED) {
            ui.text("UPDATE FAILED", x + 20, y + 20, 15, Ui.INK, 1, 0);
            ui.wrapped(u.error, x + 20, y + 56, w - 40, 10, Ui.INK, 1);
            if (button("CLOSE", x + w - 160, by, 140, 38, Ui.COBALT, true) || back) {
                u.state = Update.State.NONE;
            }
            return;
        }
        ui.text("COBALT WING " + u.version + " IS OUT", x + 20, y + 20, 15, Ui.INK, 1, 0);
        ui.text("YOU HAVE " + plat.version(), x + 20, y + 44, 8, Ui.DIM, 1, 0);
        float ny = y + 66, end = by - 20;
        notes:
        for (String para : u.notes.split("\n")) {
            for (String line : Ui.lines(para, w - 40, 8)) {
                if (ny > end) {
                    ui.text("MORE IN THE CHANGELOG ON THE WEBSITE", x + 20, ny, 6, Ui.DIM, 1, 0);
                    break notes;
                }
                ui.text(line, x + 20, ny, 8, Ui.INK, 1, 0);
                ny += 12.5f;
            }
            ny += 4;
        }
        if (busy) {
            float p = u.state == Update.State.INSTALLING ? 1 : u.progress, pw = p < 1 ? w - 40 : w - 200;
            // Android doesn't always say when its installer was left without an answer, so there has to be a way out.
            if (u.state == Update.State.INSTALLING
                    && (button("CLOSE", x + w - 160, by, 140, 38, Ui.COBALT, false) || back)) {
                closeUpdate();
                return;
            }
            ui.text(
                    p < 1 ? "DOWNLOADING " + Math.round(p * 100) + "%" : "OPENING THE INSTALLER",
                    x + 20,
                    by + 2,
                    8,
                    Ui.AMBER,
                    1,
                    0);
            ui.rect(x + 20, by + 20, pw, 3, 0x24344C, 1);
            ui.rect(x + 20, by + 20, pw * p, 3, Ui.COBALT, 1);
            return;
        }
        float bw = (w - 56) / 3;
        if (button("LATER", x + 20, by, bw, 38, Ui.COBALT, false) || back) {
            closeUpdate();
        } else if (button("DON'T ASK AGAIN", x + 28 + bw, by, bw, 38, Ui.COBALT, false)) {
            prefs.autoUpdate = false;
            closeUpdate();
        } else if (button("UPDATE", x + 36 + 2 * bw, by, bw, 38, Ui.COBALT, true)) {
            // From here on a failure has to be told.
            askedByHand = true;
            plat.installUpdate();
        }
    }

    // ---- The save as a file ----
    private boolean filesOpen;
    /** How the last export or import went. */
    private String fileNote = "";
    /** A save that was picked and only waits for a yes. */
    private String picked;

    boolean popupOpen() {
        return filesOpen || updatePopupOpen();
    }

    void popup(boolean back) {
        if (filesOpen) {
            filePopup(back);
        } else {
            updatePopup(back);
        }
    }

    private void filePopup(boolean back) {
        float W = ui.w, H = ui.h, w = Math.min(480, W - 40), h = 200, x = (W - w) / 2, y = (H - h) / 2, by = y + h - 56;
        ui.rect(0, 0, W, H, 0x020814, .72f);
        ui.plate(x, y, w, h, 12, 0x071226, .98f);
        ui.plateLine(x, y, w, h, 12, 1, Ui.COBALT, .9f);
        ui.text(picked != null ? "REPLACE EVERYTHING?" : "SAVE FILE", x + 20, y + 20, 15, Ui.INK, 1, 0);
        ui.wrapped(
                picked != null
                        ? "The settings, loadouts and progress on this phone are replaced by the ones in the file."
                        : "Settings, ships, saved loadouts, medals and records, all in one file. Use it as a backup or"
                                + " to move to another phone.",
                x + 20,
                y + 52,
                w - 40,
                9,
                Ui.INK,
                1);
        ui.text(fileNote, x + 20, by - 20, 8, Ui.AMBER, 1, 0);
        float bw = (w - 56) / 3;
        if (picked != null) {
            if (button("CANCEL", x + 20, by, bw, 38, Ui.COBALT, false) || back) {
                picked = null;
            } else if (button("REPLACE", x + 36 + 2 * bw, by, bw, 38, Ui.AMBER, true)) {
                prefs.read(picked);
                picked = null;
                fileNote = "IMPORTED.";
                applyAudio();
                plat.setMaxRefresh(prefs.maxRefresh);
                save();
            }
        } else if (button("CLOSE", x + 20, by, bw, 38, Ui.COBALT, false) || back) {
            filesOpen = false;
        } else if (button("IMPORT", x + 28 + bw, by, bw, 38, Ui.COBALT, false)) {
            fileNote = "";
            plat.importFile(text -> {
                if (text != null && Prefs.isSave(text)) {
                    picked = text;
                } else {
                    fileNote = text == null ? "NOTHING IMPORTED." : "THAT IS NOT A COBALT WING SAVE.";
                }
            });
        } else if (button("EXPORT", x + 36 + 2 * bw, by, bw, 38, Ui.COBALT, true)) {
            fileNote = "";
            plat.exportFile(
                    "cobalt-wing-save.txt", prefs.write(), ok -> fileNote = ok ? "EXPORTED." : "NOTHING EXPORTED.");
        }
    }

    void applyAudio() {
        synth.masterVolume = prefs.volume;
        synth.musicVolume = prefs.musicVol;
    }

    /** When the stick's size was last changed. */
    private float sizeShown = -9;

    // The piece picked in Settings, or -1.
    int musicTest = -1;
    float musicTestAt;

    void settings(boolean back) {
        // Opened from the pause menu, it goes back there.
        boolean paused = app.screen == App.Screen.PAUSE;
        if (header("SETTINGS", back, paused ? App.Screen.PAUSE : App.Screen.TITLE)) {
            pauseSettings = false;
            return;
        }
        if (paused && shared()) {
            headerNote("THE MATCH KEEPS RUNNING", Ui.AMBER);
        }
        // Two columns, some rows of which are split again: a is the wider part, b the rest.
        float left = edge(), w = (ui.w - 2 * left - 8) / 2, right = left + w + 8, a = w * .56f, b = w - a - 5, y = 50;
        boolean sensor = plat.tilt() != null, tilt = tilting();
        if (row("CONTROLS", !sensor ? "TOUCH (NO SENSOR)" : tilt ? "GYRO TILT" : "TOUCH STICK", left, y, w, ROW)) {
            prefs.control = tilt || !sensor ? Prefs.CTRL_TOUCH : Prefs.CTRL_TILT;
            save();
        }
        if (row("CALLSIGN", prefs.callsign, right, y, w, ROW)) {
            askCallsign("Callsign", prefs.callsign);
        }
        y += STEP;
        if (row("SENSITIVITY", percent(prefs.sensitivity), left, y, a, ROW)) {
            prefs.sensitivity = prefs.sensitivity >= 1.75f ? .5f : prefs.sensitivity + .25f;
            save();
        }
        // Only a phone held to steer is shaken to roll.
        if (tilt) {
            prefs.shakeRoll = toggle(w < 340 ? "SHAKE" : "SHAKE TO ROLL", prefs.shakeRoll, left + a + 5, y, b);
        } else if (row(w < 340 ? "SIZE" : "STICK SIZE", percent(prefs.stickSize), left + a + 5, y, b, ROW)) {
            prefs.stickSize = prefs.stickSize >= 2 ? .5f : prefs.stickSize + .25f;
            sizeShown = app.time;
            save();
        }
        if (row("SOUND", percent(prefs.volume), right, y, w, ROW)) {
            prefs.volume = prefs.volume >= .95f ? 0 : prefs.volume + .2f;
            applyAudio();
            save();
        }
        y += STEP;
        invertRow(true, left, y, w);
        if (row("MUSIC", percent(prefs.musicVol), right, y, w, ROW)) {
            prefs.musicVol = prefs.musicVol >= .95f ? 0 : prefs.musicVol + .25f;
            applyAudio();
            save();
        }
        y += STEP;
        invertRow(false, left, y, w);
        difficultyRow(right, y, a);
        prefs.killCam = toggle("KILL CAM", prefs.killCam, right + a + 5, y, b);
        y += STEP;
        if (row("VIEW", VIEW_NAMES[prefs.view], left, y, w, ROW)) {
            prefs.view = (prefs.view + 1) % 3;
            save();
        }
        boolean fast = prefs.maxRefresh, buzzes = prefs.vibration;
        prefs.maxRefresh = toggle("FRAME RATE", fast, "HIGHEST", "60", right, y, a);
        if (prefs.maxRefresh != fast) {
            plat.setMaxRefresh(!fast);
        }
        prefs.vibration = toggle("VIBRATION", buzzes, right + a + 5, y, b);
        if (prefs.vibration && !buzzes) {
            buzz(60);
        }
        y += STEP;
        prefs.fov = slider(
                "VERTICAL FIELD OF VIEW",
                Math.round(prefs.fov) + " DEG",
                prefs.fov,
                Prefs.FOV_MIN,
                Prefs.FOV_MAX,
                left,
                y,
                w,
                44);
        if (row(
                        "MUSIC TEST",
                        prefs.musicVol <= 0
                                ? "MUSIC IS OFF"
                                : musicTest < 0
                                        ? "PLAY"
                                        : (musicTest + 1) + "/" + Synth.M_COUNT + "  "
                                                + Synth.trackName(musicTest).toUpperCase(java.util.Locale.ROOT),
                        right,
                        y,
                        w,
                        44)
                && prefs.musicVol > 0) {
            musicTest = musicTest + 1 >= Synth.M_COUNT ? -1 : musicTest + 1;
            musicTestAt = app.time;
            synth.intensity = 0;
        }
        y += 49;
        // In the middle of a battle is no time to swap the save.
        int cells = paused ? 3 : 4;
        w = (ui.w - 2 * left - 8 * (cells - 1)) / cells;
        prefs.autoUpdate = toggle("UPDATES", prefs.autoUpdate, "ON OPENING", "OFF", left, y, w);
        Update.State us = plat.update().state;
        String found =
                us == Update.State.CHECKING ? "CHECKING" : us == Update.State.CURRENT ? "UP TO DATE" : "CHECK NOW";
        if (row(plat.version(), found, left + w + 8, y, w, ROW) && us != Update.State.CHECKING) {
            askedByHand = true;
            plat.checkForUpdate();
        }
        if (!paused && row("SAVE FILE", "BACK UP", left + 2 * (w + 8), y, w, ROW)) {
            filesOpen = true;
            fileNote = "";
        }
        if (row("SUPPORT", "KO-FI", left + (cells - 1) * (w + 8), y, w, ROW)) {
            plat.openUrl("https://ko-fi.com/lionblaze55");
        }
        ui.text(
                paused
                        ? "DIFFICULTY AND CALLSIGN CHANGE FROM YOUR NEXT MISSION. THE REST CHANGES NOW."
                        : "FREE SOFTWARE, GPL-3.0. SOURCE AND HELP: GITHUB.COM/LIONBLAZE55/COBALT-WING",
                left,
                ui.h - 13,
                6,
                Ui.DIM,
                1,
                0);
        // The new size, for a moment, since the stick itself only shows while flying.
        if (app.time - sizeShown < 1.5f) {
            float r = 52 * prefs.stickSize + 8, x = Math.min(ui.w * .75f, ui.w - r - 4);
            ui.disc(x, ui.h / 2, r, 0x071226, .94f);
            app.controls.stick.drawAt(x, ui.h / 2, 0, 0);
        }
        saveIfDirty();
    }

    private static String percent(float v) {
        return Math.round(v * 100) + "%";
    }

    private void askCallsign(String title, String now) {
        plat.promptText(title, now, s -> {
            prefs.callsign = cleanName(s);
            save();
        });
    }

    /** Inverts one axis of whichever control is in use. Tilt and the stick each remember their own. */
    private void invertRow(boolean vertical, float x, float y, float w) {
        boolean t = tilting(),
                on = t ? vertical ? prefs.tiltInvY : prefs.tiltInvX : vertical ? prefs.stickInvY : prefs.stickInvX;
        if (!row(
                (t ? "TILT " : "STICK ") + (vertical ? "UP/DOWN" : "LEFT/RIGHT"),
                on ? "INVERTED" : "NORMAL",
                x,
                y,
                w,
                ROW)) {
            return;
        }
        if (t) {
            if (vertical) {
                prefs.tiltInvY = !on;
            } else {
                prefs.tiltInvX = !on;
            }
        } else if (vertical) {
            prefs.stickInvY = !on;
        } else {
            prefs.stickInvX = !on;
        }
        save();
    }

    boolean pauseSettings; // The pause menu is showing the settings screen.
}
