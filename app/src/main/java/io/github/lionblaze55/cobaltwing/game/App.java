package io.github.lionblaze55.cobaltwing.game;

import static android.opengl.GLES30.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import io.github.lionblaze55.cobaltwing.core.Data;
import io.github.lionblaze55.cobaltwing.core.Data.Loadout;
import io.github.lionblaze55.cobaltwing.core.Net;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.Synth;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.core.World.Body;
import io.github.lionblaze55.cobaltwing.core.World.Event;
import io.github.lionblaze55.cobaltwing.core.World.Ship;
import io.github.lionblaze55.cobaltwing.render.Scene;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** The game: screens, input handling, HUD and the frame loop. Runs entirely on the GL thread. */
public final class App {
    // ---- Touch input (fed from the UI thread) ----------------------------------------------
    public static final class Touch { public int id; public float x, y, sx, sy; public boolean down, released, fresh, taken; }
    private final ArrayList<Touch> touches = new ArrayList<>();
    private final ArrayList<float[]> inbox = new ArrayList<>();

    /** kind: 0 down, 1 move, 2 up. Coordinates in pixels. Safe to call from any thread. */
    public void touchEvent(int kind, int id, float px, float py) {
        synchronized (inbox) { inbox.add(new float[]{kind, id, px, py}); }
    }
    private volatile boolean backPressed;
    public void back() { backPressed = true; }
    /** True when the back button should leave the game. */
    public boolean atTitle() { return screen == Screen.TITLE && !updatePopupOpen(); }

    private void pumpTouches() {
        for (int i = touches.size() - 1; i >= 0; i--) {
            Touch t = touches.get(i);
            if (t.released) touches.remove(i); else t.fresh = false;
        }
        float sx = ui.w / Math.max(1, pxW), sy = ui.h / Math.max(1, pxH);
        synchronized (inbox) {
            for (float[] e : inbox) {
                int id = (int) e[1]; float x = e[2] * sx, y = e[3] * sy;
                Touch t = null;
                for (Touch c : touches) if (c.id == id && !c.released) t = c;
                if (e[0] == 0) { t = new Touch(); t.id = id; t.x = t.sx = x; t.y = t.sy = y; t.down = true; t.fresh = true; touches.add(t); }
                else if (t != null) { t.x = x; t.y = y; if (e[0] == 2) { t.released = true; t.down = false; } }
            }
            inbox.clear();
        }
    }

    // ---- Settings and progress -------------------------------------------------------------
    public static final int CTRL_TILT = 0, CTRL_TOUCH = 1;
    public int control = CTRL_TILT, difficulty = 0, currentShip = 1;
    public float sensitivity = 1, volume = .8f, musicVol = .5f;
    public static final float FOV_MIN = 40, FOV_MAX = 90;
    public float fov = Scene.DEFAULT_FOV;
    public boolean tiltInvY, tiltInvX, stickInvY, stickInvX;
    /** 0 first person with a clear view (how StarPagga played), 1 cockpit, 2 chase. */
    public int view = 0;
    private static final String[] VIEW_NAMES = {"FIRST PERSON", "COCKPIT", "CHASE"}, VIEW_SHORT = {"1ST", "COCKPIT", "CHASE"};
    public String callsign = "PILOT";
    public final Loadout[] hangar = new Loadout[Data.PLAYABLE_SHIPS];
    public final int[] medals = new int[Data.MISSIONS.length]; // 0 none, 1 bronze, 2 silver, 3 gold
    public int totalKills, awards;
    private static final int[] AWARD_KILLS = {5, 10, 25, 50, 100, 250};
    private static final int AWARD_COUNT = 8;
    private String awardText = ""; private float awardT;

    private void unlock(int bit, String name) {
        if ((awards >> bit & 1) != 0) return;
        awards |= 1 << bit; awardText = name; awardT = 4.5f;
        synth.play(Synth.S_AWARD, .9f);
        save();
    }
    private int awardsHeld() { return Integer.bitCount(awards & ((1 << AWARD_COUNT) - 1)); }

    private void loadSave() {
        for (int i = 0; i < hangar.length; i++) {
            Loadout l = new Loadout(i, Data.GUN_PULSE, Data.SEC_MISSILE, Data.MOD_SHIELD, Data.MOD_BURNER);
            l.sanitize();
            hangar[i] = l;
        }
        String s = plat.loadSave();
        if (s == null) return;
        HashMap<String, String> m = new HashMap<>();
        for (String line : s.split("\n")) { int e = line.indexOf('='); if (e > 0) m.put(line.substring(0, e), line.substring(e + 1)); }
        try {
            control = ival(m, "control", control); difficulty = ival(m, "difficulty", difficulty); boolean old = !m.containsKey("save"); currentShip = old ? Data.TALON : Math.max(0, Math.min(Data.PLAYABLE_SHIPS - 1, ival(m, "ship", currentShip)));
            totalKills = ival(m, "kills", 0); awards = ival(m, "awards", 0);
            sensitivity = fval(m, "sens", sensitivity); volume = fval(m, "vol", volume); musicVol = fval(m, "music", musicVol);
            fov = V3.clamp(fval(m, "fov", fov), FOV_MIN, FOV_MAX); 
            tiltInvY = "1".equals(m.get("invert")); tiltInvX = "1".equals(m.get("tiltx")); stickInvX = "1".equals(m.get("stickx"));
            stickInvY = "1".equals(m.containsKey("sticky") ? m.get("sticky") : m.get("invert")); // One setting covered both before 0.9.0.
            maxRefresh = !"0".equals(m.get("hz")); autoUpdate = !"0".equals(m.get("autoupdate")); named = "1".equals(m.get("named")); if (m.containsKey("lastcheck")) lastCheck = Long.parseLong(m.get("lastcheck").trim()); view = m.containsKey("view") ? Math.max(0, Math.min(2, ival(m, "view", 0))) : "1".equals(m.get("cockpit")) ? 1 : 0;
            if (m.containsKey("name")) callsign = m.get("name");
            for (int i = 0; i < hangar.length && !old; i++) if (m.containsKey("load" + i)) { hangar[i] = Loadout.decode(m.get("load" + i)); hangar[i].ship = i; hangar[i].sanitize(); }
            // Saves from before the mission map had no free flight or second tutorial, so their medals sit two places earlier.
            for (int i = 0; i < medals.length; i++) { int from = old ? (i == 1 ? 0 : i >= Data.FIRST_MISSION ? i - 2 : -1) : i; medals[i] = from < 0 ? 0 : ival(m, "medal" + from, 0); }
            for (Loadout l : hangar) if (Data.PAINTS[l.paint].points > Data.medalPoints(medals)) l.paint = 0;
        } catch (RuntimeException e) { /* Corrupt save: keep what parsed. */ }
    }
    private static int ival(HashMap<String, String> m, String k, int d) { String v = m.get(k); return v == null ? d : Integer.parseInt(v.trim()); }
    private static float fval(HashMap<String, String> m, String k, float d) { String v = m.get(k); return v == null ? d : Float.parseFloat(v.trim()); }

    private void save() {
        StringBuilder s = new StringBuilder();
        s.append("save=2\nkills=").append(totalKills).append("\nawards=").append(awards).append("\ncontrol=").append(control).append("\ndifficulty=").append(difficulty).append("\nship=").append(currentShip);
        s.append("\nsens=").append(sensitivity).append("\nvol=").append(volume).append("\nmusic=").append(musicVol);
        s.append("\nfov=").append(fov).append("\ninvert=").append(tiltInvY ? 1 : 0).append("\ntiltx=").append(tiltInvX ? 1 : 0).append("\nsticky=").append(stickInvY ? 1 : 0).append("\nstickx=").append(stickInvX ? 1 : 0).append("\nview=").append(view).append("\nhz=").append(maxRefresh ? 1 : 0).append("\nautoupdate=").append(autoUpdate ? 1 : 0).append("\nnamed=").append(named ? 1 : 0).append("\nlastcheck=").append(lastCheck).append("\nname=").append(callsign).append('\n');
        for (int i = 0; i < hangar.length; i++) s.append("load").append(i).append('=').append(hangar[i].encode()).append('\n');
        for (int i = 0; i < medals.length; i++) s.append("medal").append(i).append('=').append(medals[i]).append('\n');
        plat.writeSave(s.toString());
    }

    // ---- Screens ---------------------------------------------------------------------------
    private enum Screen { TITLE, CAMPAIGN, BRIEFING, HANGAR, SETTINGS, HOWTO, SKIRMISH, LOCAL, JOIN, LOBBY, PLAY, PAUSE, RESULT }
    private Screen screen = Screen.TITLE;
    private final Platform plat;
    public final Synth synth = new Synth();
    private Ui ui; private Scene scene;
    private int pxW = 1, pxH = 1;
    private float time, acc;
    public boolean maxRefresh = true;

    // ---- Updates ---------------------------------------------------------------------------
    private static final long CHECK_GAP_MS = 6 * 3600 * 1000L; // Keeps far away from GitHub's limit of 60 requests an hour.
    public boolean autoUpdate = true;
    private long lastCheck;
    private boolean checkedThisRun, askedByHand;

    /** Looks for an update when the game opens on the title screen, at most every six hours. A failed check is silent. */
    private void autoCheck() {
        if (checkedThisRun) return;
        checkedThisRun = true;
        if (autoUpdate && Math.abs(System.currentTimeMillis() - lastCheck) > CHECK_GAP_MS) { askedByHand = false; plat.checkForUpdate(); }
    }

    private boolean named;

    /** The first time the game opens, ask for a callsign: the name other players see. It only asks once. */
    private void askName() {
        if (named) return;
        named = true;
        if (callsign.equals("PILOT")) plat.promptText("Choose your callsign", "", new java.util.function.Consumer<String>() {
            @Override public void accept(String s) { callsign = cleanName(s); save(); }
        });
        save();
    }

    private boolean updatePopupOpen() {
        Update.State s = plat.update().state;
        return s == Update.State.AVAILABLE || s == Update.State.DOWNLOADING || s == Update.State.INSTALLING || s == Update.State.FAILED && askedByHand;
    }

    private void closeUpdate() { plat.update().state = Update.State.NONE; lastCheck = System.currentTimeMillis(); save(); }

    private void updatePopup(boolean back) {
        Update u = plat.update();
        float W = ui.w, H = ui.h, w = Math.min(520, W - 40), h = 300, x = (W - w) / 2, y = (H - h) / 2, by = y + h - 52;
        ui.rect(0, 0, W, H, 0x020814, .72f);
        ui.plate(x, y, w, h, 12, 0x071226, .98f); ui.plateLine(x, y, w, h, 12, 1, Ui.COBALT, .9f);
        boolean busy = u.state == Update.State.DOWNLOADING || u.state == Update.State.INSTALLING;
        if (u.state == Update.State.FAILED) {
            ui.text("UPDATE FAILED", x + 20, y + 20, 15, Ui.INK, 1, 0);
            ui.wrapped(u.error, x + 20, y + 56, w - 40, 10, Ui.INK, 1);
            if (button("CLOSE", x + w - 160, by, 140, 38, Ui.COBALT, true) || back) u.state = Update.State.NONE;
            return;
        }
        ui.text("COBALT WING " + u.version + " IS OUT", x + 20, y + 20, 15, Ui.INK, 1, 0);
        ui.text("YOU HAVE " + plat.version(), x + 20, y + 44, 8, Ui.DIM, 1, 0);
        float ny = y + 66, end = by - 20;
        notes:
        for (String para : u.notes.split("\n")) {
            for (String line : Ui.lines(para, w - 40, 8)) {
                if (ny > end) { ui.text("MORE IN THE CHANGELOG ON THE WEBSITE", x + 20, ny, 6, Ui.DIM, 1, 0); break notes; }
                ui.text(line, x + 20, ny, 8, Ui.INK, 1, 0); ny += 12.5f;
            }
            ny += 4;
        }
        if (busy) {
            float p = u.state == Update.State.INSTALLING ? 1 : u.progress;
            ui.text(p < 1 ? "DOWNLOADING " + Math.round(p * 100) + "%" : "OPENING THE INSTALLER", x + 20, by + 2, 8, Ui.AMBER, 1, 0);
            ui.rect(x + 20, by + 20, w - 40, 3, 0x24344C, 1);
            ui.rect(x + 20, by + 20, (w - 40) * p, 3, Ui.COBALT, 1);
            return;
        }
        float bw = (w - 56) / 3;
        if (button("LATER", x + 20, by, bw, 38, Ui.COBALT, false) || back) closeUpdate();
        else if (button("DON'T ASK AGAIN", x + 28 + bw, by, bw, 38, Ui.COBALT, false)) { autoUpdate = false; closeUpdate(); }
        else if (button("UPDATE", x + 36 + 2 * bw, by, bw, 38, Ui.COBALT, true)) plat.installUpdate();
    }

    // ---- Smooth drawing --------------------------------------------------------------------
    // The simulation runs at a fixed 60 steps per second. On a faster screen each frame is drawn part way between
    // the last two steps: positions are moved back for drawing, then put back before the next step.
    private float[] prevShip = new float[0], held = new float[0];
    private int prevCount, heldShips, heldBolts, heldMissiles, heldBodies;
    private World prevWorld, heldWorld;

    private void rememberShips() {
        int n = world.ships.size();
        if (prevShip.length < n * 7) prevShip = new float[n * 7];
        for (int i = 0; i < n; i++) {
            Ship s = world.ships.get(i); int k = i * 7;
            prevShip[k] = s.pos.x; prevShip[k + 1] = s.pos.y; prevShip[k + 2] = s.pos.z;
            prevShip[k + 3] = s.rot.x; prevShip[k + 4] = s.rot.y; prevShip[k + 5] = s.rot.z; prevShip[k + 6] = s.rot.w;
        }
        prevWorld = world; prevCount = n;
    }

    private final Quat blendQ = new Quat();
    private void blendIn(boolean stepping) {
        World w = world;
        float back = stepping ? 1 - V3.clamp(acc / World.DT, 0, 1) : 0;
        heldWorld = w; heldShips = w.ships.size(); heldBolts = w.bolts.size(); heldMissiles = w.missiles.size(); heldBodies = w.bodies.size();
        int need = heldShips * 7 + (heldBolts + heldMissiles + heldBodies) * 3;
        if (held.length < need) held = new float[need + 256];
        int k = 0;
        for (int i = 0; i < heldShips; i++) {
            Ship s = w.ships.get(i);
            held[k++] = s.pos.x; held[k++] = s.pos.y; held[k++] = s.pos.z; held[k++] = s.rot.x; held[k++] = s.rot.y; held[k++] = s.rot.z; held[k++] = s.rot.w;
            if (prevWorld != w || i >= prevCount || !s.alive) continue;
            int p = i * 7;
            float dx = prevShip[p] - s.pos.x, dy = prevShip[p + 1] - s.pos.y, dz = prevShip[p + 2] - s.pos.z;
            if (dx * dx + dy * dy + dz * dz > 30 * 30) continue; // A respawn or a network correction: no blending across a jump.
            s.pos.x += dx * back; s.pos.y += dy * back; s.pos.z += dz * back;
            blendQ.x = prevShip[p + 3]; blendQ.y = prevShip[p + 4]; blendQ.z = prevShip[p + 5]; blendQ.w = prevShip[p + 6];
            s.rot.nlerp(blendQ, back);
        }
        float t = -World.DT * back;
        for (int i = 0; i < heldBolts; i++) { V3 p = w.bolts.get(i).pos; held[k++] = p.x; held[k++] = p.y; held[k++] = p.z; p.addScaled(w.bolts.get(i).vel, t); }
        for (int i = 0; i < heldMissiles; i++) { V3 p = w.missiles.get(i).pos; held[k++] = p.x; held[k++] = p.y; held[k++] = p.z; p.addScaled(w.missiles.get(i).vel, t); }
        for (int i = 0; i < heldBodies; i++) { World.Body b = w.bodies.get(i); held[k++] = b.pos.x; held[k++] = b.pos.y; held[k++] = b.pos.z; if (b.alive) b.pos.addScaled(b.vel, t); }
    }

    private void blendOut() {
        World w = heldWorld; heldWorld = null;
        if (w == null) return;
        int k = 0;
        for (int i = 0; i < heldShips; i++) {
            Ship s = w.ships.get(i);
            s.pos.x = held[k++]; s.pos.y = held[k++]; s.pos.z = held[k++]; s.rot.x = held[k++]; s.rot.y = held[k++]; s.rot.z = held[k++]; s.rot.w = held[k++];
        }
        for (int i = 0; i < heldBolts; i++) { V3 p = w.bolts.get(i).pos; p.x = held[k++]; p.y = held[k++]; p.z = held[k++]; }
        for (int i = 0; i < heldMissiles; i++) { V3 p = w.missiles.get(i).pos; p.x = held[k++]; p.y = held[k++]; p.z = held[k++]; }
        for (int i = 0; i < heldBodies; i++) { V3 p = w.bodies.get(i).pos; p.x = held[k++]; p.y = held[k++]; p.z = held[k++]; }
    }

    private World world; private Ship me;
    private Net.Host host; private Net.Client client; private Net.Discovery discovery;
    private int missionIdx, page, skirmishMode = World.MODE_TDM, skirmishEnv = Data.E_ORBIT, skirmishBots = 7, resultMedal;
    private boolean resultWon, resultApplied; private String statusLine = ""; private float statusT;
    private final Quat previewRot = new Quat();
    private int hangarDetail = -1;
    private Screen hangarReturn = Screen.TITLE;
    private String joinError = "";

    public App(Platform p) { plat = p; loadSave(); applyAudio(); plat.setMaxRefresh(maxRefresh); }

    private void applyAudio() { synth.masterVolume = volume; synth.musicVolume = musicVol; }

    public void surfaceCreated() {
        ui = new Ui(); scene = new Scene();
        // A new GL context means every mesh is gone; rebuild the current arena if a match is on.
        if (world != null) scene.loadEnv(world.mission != null ? world.mission.env : world.cfg.env, world);
        else scene.loadEnv(titleEnv, null);
    }
    public void surfaceChanged(int w, int h) { pxW = w; pxH = h; ui.size(w, h); scene.setProjection(w, h); glViewport(0, 0, w, h); }

    // ---- Frame -----------------------------------------------------------------------------
    public void frame(float dt) {
        dt = Math.min(dt, .1f);
        time += dt;
        pumpTouches();
        boolean back = backPressed; backPressed = false;
        // Menus keep a fixed framing, so the FOV only changes the view in flight.
        scene.setFov(screen == Screen.PLAY || screen == Screen.PAUSE ? fov : Scene.DEFAULT_FOV);
        switch (screen) {
            case PLAY: case PAUSE: frameGame(dt, back); break;
            case RESULT: frameResult(dt); break;
            default: frameMenu(dt, back);
        }
        updateMusic();
    }

    // ---- Music -----------------------------------------------------------------------------
    /** Which battle piece plays in each arena, in the order of Data.ENVS. */
    private static final int[] BATTLE_MUSIC = {Synth.M_INTERCEPT, Synth.M_SLINGSHOT, Synth.M_INTERCEPT, Synth.M_DRIFT, Synth.M_SLINGSHOT, Synth.M_DRIFT, Synth.M_SIEGE, Synth.M_SIEGE};

    private int musicTest = -1; private float musicTestAt; // The piece picked in Settings, or -1.

    /** Picks the piece of music for where the player is. How hot a battle piece plays is set in updateAudio. */
    private void updateMusic() {
        int piece = Synth.M_HANGAR;
        float tension = 0;
        switch (screen) {
            case TITLE: case HOWTO: piece = Synth.M_TITLE; break;
            case SETTINGS: piece = musicTest >= 0 ? musicTest : Synth.M_TITLE; break;
            case CAMPAIGN: case BRIEFING: piece = Synth.M_BRIEF; break;
            case PLAY: case PAUSE:
                if (world == null || me == null) break;
                for (int i = 0; i < Data.ENVS.length; i++) if (Data.ENVS[i] == world.env) piece = BATTLE_MUSIC[i];
                // An enemy ace, or a ship that is close to breaking up, puts an edge on the music.
                for (Ship s : world.ships) if (s.alive && s.active && s.ace && s.team != me.team) tension = 1;
                if (me.alive && me.hull < me.st.hull * .3f) tension = Math.max(tension, .6f);
                break;
            case RESULT:
                if (world == null) break;
                piece = resultWon || world.cfg.mode == World.MODE_SURVIVAL && world.wave >= 4 ? Synth.M_VICTORY : Synth.M_DEFEAT;
                break;
            default:
        }
        if (screen != Screen.SETTINGS) musicTest = -1;
        // While testing, a battle piece builds up from quiet to full, as it would in a fight.
        else if (musicTest >= 0) synth.intensity = V3.clamp((time - musicTestAt - 4) / 16, 0, 1);
        synth.track = piece; synth.tension = tension; synth.muffle = screen == Screen.PAUSE ? 1 : 0;
    }

    // ---- Immediate-mode widgets ------------------------------------------------------------
    private boolean tappedIn(float x, float y, float w, float h) {
        for (Touch t : touches) if (t.released && !t.taken && t.x >= x && t.x <= x + w && t.y >= y && t.y <= y + h && t.sx >= x - 8 && t.sx <= x + w + 8 && t.sy >= y - 8 && t.sy <= y + h + 8) {
            t.taken = true;
            synth.play(Synth.S_CLICK, .6f);
            return true;
        }
        return false;
    }
    private boolean hovering(float x, float y, float w, float h) {
        for (Touch t : touches) if (t.down && t.x >= x && t.x <= x + w && t.y >= y && t.y <= y + h) return true;
        return false;
    }

    /** Flat button with two cut corners. Primary buttons are filled with their color. */
    private boolean button(String label, float x, float y, float w, float h, int color, boolean primary) {
        boolean press = hovering(x, y, w, h);
        float c = Math.min(8, h * .28f);
        if (primary) ui.plate(x, y, w, h, c, press ? Ui.mix(color, 0xFFFFFF, .3f) : color, .94f);
        else { ui.plate(x, y, w, h, c, press ? 0x1C3F7A : 0x0A1830, press ? .95f : .8f); ui.plateLine(x, y, w, h, c, 1, color, press ? 1 : .7f); }
        float size = Math.min(h * .32f, Math.max(7, (w - 16) / Math.max(1, label.length()) / .92f));
        // Dark lettering on the filled buttons: it reads better than white on blue or amber.
        ui.textT(label, x + w / 2, y + h / 2 - size / 2, size, primary ? 0x041226 : Ui.INK, 1, 1, primary ? 1.25f : 1);
        boolean tapped = tappedIn(x, y, w, h);
        if (tapped && primary) synth.play(Synth.S_CONFIRM, .7f); // The buttons that start something get a heavier sound.
        return tapped;
    }

    /** Label on the left, current value on the right. Tapping cycles forward. */
    private boolean row(String label, String value, float x, float y, float w, float h) {
        boolean press = hovering(x, y, w, h);
        ui.rect(x, y, w, h, press ? 0x1C3F7A : 0x0A1830, press ? .9f : .62f);
        ui.rect(x, y + h - 1, w, 1, Ui.COBALT, press ? 1 : .4f);
        ui.rect(x, y, 2, h, Ui.COBALT, .9f);
        ui.text(label, x + 11, y + h / 2 - 4, 8, Ui.DIM, 1, 0);
        ui.text(value, x + w - 20, y + h / 2 - 5, 10, Ui.INK, 1, 2);
        ui.line(x + w - 13, y + h / 2 - 4, x + w - 9, y + h / 2, 1.2f, Ui.COBALT, 1); ui.line(x + w - 9, y + h / 2, x + w - 13, y + h / 2 + 4, 1.2f, Ui.COBALT, 1);
        return tappedIn(x, y, w, h);
    }

    private int sliderTouch = -1;

    /** Draggable slider. Returns the new value, and saves when the finger lifts. */
    private float slider(String label, String value, float v, float min, float max, float x, float y, float w, float h) {
        ui.rect(x, y, w, h, 0x0A1830, .62f); ui.rect(x, y + h - 1, w, 1, Ui.COBALT, .4f); ui.rect(x, y, 2, h, Ui.COBALT, .9f);
        ui.text(label, x + 11, y + 7, 8, Ui.DIM, 1, 0);
        ui.text(value, x + w - 9, y + 6, 10, Ui.INK, 1, 2);
        float tx = x + 12, tw = w - 24, ty = y + h - 13;
        for (Touch t : touches) {
            if (t.fresh && !t.taken && t.x >= x && t.x <= x + w && t.y >= y && t.y <= y + h) { sliderTouch = t.id; }
            if (t.id == sliderTouch) {
                t.taken = true;
                v = Math.round(min + V3.clamp((t.x - tx) / tw, 0, 1) * (max - min));
                if (t.released) { sliderTouch = -1; save(); }
            }
        }
        float k = (v - min) / (max - min);
        ui.rect(tx, ty - .75f, tw, 1.5f, 0x2C3F5C, 1);
        ui.rect(tx, ty - .75f, tw * k, 1.5f, Ui.COBALT, 1);
        ui.rect(tx + tw * k - 1.5f, ty - 7, 3, 14, sliderTouch >= 0 ? Ui.AMBER : Ui.INK, 1);
        return v;
    }

    private void headerBar(String title, Screen backTo) {
        ui.gradV(0, 0, ui.w, 46, 0x000000, .75f, 0);
        ui.text(title, 62, 15, 15, Ui.INK, 1, 0);
        ui.gradH(62, 37, 220, 1, Ui.COBALT, .9f, 0);
        if (button("<", 12, 9, 38, 30, Ui.COBALT, false)) goBack(backTo);
    }
    private void goBack(Screen to) { save(); screen = to; }

    // ---- Menu scene ------------------------------------------------------------------------
    private final int titleEnv = Data.E_ORBIT;
    private void menuBackdrop(float dt) {
        scene.loadEnv(titleEnv, null);
        float t = time * .05f;
        scene.lookAt(new V3((float) Math.sin(t) * 30, 8 + (float) Math.sin(t * .7f) * 3, (float) Math.cos(t) * 30), new V3(0, -1, 0));
        scene.drawBackdrop(Data.ENVS[titleEnv]);
    }

    private void frameMenu(float dt, boolean back) {
        if (screen == Screen.HANGAR) {
            keepLobbyAlive(dt);
            if (screen == Screen.PLAY) return;
        }
        menuBackdrop(dt);
        Quat spin = Quat.axis(0, 1, 0, time * .35f).mul(Quat.axis(1, 0, 0, -.12f)).mul(Quat.axis(0, 0, 1, (float) Math.sin(time * .5f) * .2f));
        previewRot.set(spin);
        // In the hangar, shift the model to the left panel by moving the camera.
        if (screen == Screen.HANGAR) {
            V3 target = new V3(8.8f, -1.9f, 0);
            scene.lookAt(new V3(8.8f, 6.2f, 23), target);
            scene.drawShipPreview(debugShape >= 0 ? debugShape : Data.SHIPS[currentShip].shape, debugTeam, hangar[currentShip].paint, previewRot);
        } else if (screen == Screen.TITLE) {
            scene.lookAt(new V3(-6.2f, 7.5f, 24), new V3(-3.6f, 1.9f, 0));
            scene.drawShipPreview(Data.SHIPS[currentShip].shape, 0, hangar[currentShip].paint, Quat.axis(0, 1, 0, .9f).mul(Quat.axis(0, 0, 1, (float) Math.sin(time * .6f) * .18f - .25f)));
        }
        ui.begin();
        if (screen == Screen.TITLE) { askName(); autoCheck(); }
        boolean popup = (screen == Screen.TITLE || screen == Screen.SETTINGS) && updatePopupOpen(), popupBack = popup && back;
        ArrayList<Touch> held = new ArrayList<>();
        if (popup) { held.addAll(touches); touches.clear(); back = false; } // The screen behind the popup gets no input.
        switch (screen) {
            case TITLE: title(); break;
            case CAMPAIGN: campaign(back); break;
            case BRIEFING: briefing(back); break;
            case HANGAR: hangar(back); break;
            case SETTINGS: settings(back); break;
            case HOWTO: howTo(back); break;
            case SKIRMISH: skirmish(back); break;
            case LOCAL: local(back); break;
            case JOIN: join(dt, back); break;
            case LOBBY: lobby(dt, back); break;
            default:
        }
        if (popup) { touches.addAll(held); updatePopup(popupBack); }
        ui.end();
    }

    private void title() {
        float W = ui.w, H = ui.h;
        ui.gradH(W * .36f, 0, W * .64f, H, 0x020814, 0, .86f);
        ui.gradV(0, H - 60, W, 60, 0x000000, 0, .7f);
        // The name is the design: wide-set vector capitals with a scan line through them.
        ui.text("COBALT", 22, 22, 46, 0xFFFFFF, 1, 0);
        ui.text("WING", 22, 76, 46, Ui.COBALT, 1, 0);
        ui.gradH(22, 130, 270, 1, Ui.AMBER, 1, 0);
        ui.text("3D SPACE DOGFIGHTING", 22, 137, 8, Ui.AMBER, 1, 0);
        float bx = W - 214, bw = 196, y = 22, bh = 42, gap = 7;
        if (button("CAMPAIGN", bx, y, bw, bh, Ui.COBALT, true)) screen = Screen.CAMPAIGN; y += bh + gap;
        if (button("LOCAL MULTIPLAYER", bx, y, bw, bh, Ui.AMBER, true)) { plat.requestP2pPermission(); screen = Screen.LOCAL; } y += bh + gap;
        if (button("BOT BATTLE", bx, y, bw, bh, Ui.COBALT, false)) screen = Screen.SKIRMISH; y += bh + gap;
        if (button("HANGAR", bx, y, bw, bh, Ui.COBALT, false)) openHangar(); y += bh + gap;
        if (button("SETTINGS", bx, y, (bw - 7) / 2, bh, Ui.COBALT, false)) screen = Screen.SETTINGS;
        if (button("HOW TO FLY", bx + (bw + 7) / 2, y, (bw - 7) / 2, bh, Ui.COBALT, false)) screen = Screen.HOWTO;
        ui.text(callsign + "  /  " + Data.SHIPS[currentShip].name + "  /  AWARDS " + awardsHeld() + " OF " + AWARD_COUNT, 22, H - 22, 8, Ui.DIM, 1, 0);
    }

    // The mission map: a star chart you drag around, with every mission open from the start.
    private static final float MAP_W = 2560, MAP_H = 560;
    private float mapX, mapY, mapMoved, mapLastX, mapLastY; private int mapTouch = -1; private boolean mapPlaced;
    private static float nodeX(int i) { return 170 + i * 140; }
    private static float nodeY(int i) { return 280 + 150 * (float) Math.sin(i * 1.25f + .5f); }
    private static String missionLabel(int i) { return i == 0 ? "PRACTICE" : i < Data.FIRST_MISSION ? "TUTORIAL" : "MISSION " + (i - Data.FIRST_MISSION + 1); }

    private void campaign(boolean back) {
        float W = ui.w, H = ui.h;
        if (back) { mapPlaced = false; goBack(Screen.TITLE); return; }
        if (!mapPlaced) { // Open on the first mission without a medal.
            int next = 1;
            while (next < medals.length - 1 && medals[next] > 0) next++;
            mapX = nodeX(next) - W / 2; mapY = nodeY(next) - H / 2; mapPlaced = true; mapTouch = -1;
        }
        float tapX = -1, tapY = -1;
        for (Touch t : touches) {
            if (t.fresh && t.y > 46 && mapTouch < 0) { mapTouch = t.id; mapMoved = 0; mapLastX = t.x; mapLastY = t.y; }
            if (t.id == mapTouch) {
                float dx = t.x - mapLastX, dy = t.y - mapLastY;
                mapX -= dx; mapY -= dy; mapMoved += Math.abs(dx) + Math.abs(dy); mapLastX = t.x; mapLastY = t.y;
                if (t.released) { mapTouch = -1; if (mapMoved < 10) { tapX = t.x; tapY = t.y; } }
            }
        }
        mapX = V3.clamp(mapX, 0, Math.max(0, MAP_W - W)); mapY = V3.clamp(mapY, 0, Math.max(0, MAP_H - H));
        // Worlds along the route, drawn behind the nodes.
        float[][] worlds = {{300, 150, 46, 0x2F6FD0, 0x3FA060}, {760, 420, 20, 0x8A8F98, 0x6A6F78}, {1180, 130, 30, 0xB5622E, 0x8A4420}, {1650, 400, 40, 0xD9B36A, 0xB08A48}, {2130, 170, 34, 0x7A3FA8, 0x4A2A78}, {2420, 430, 26, 0xA02838, 0x601020}};
        for (float[] p : worlds) {
            float x = p[0] - mapX, y = p[1] - mapY, r = p[2];
            if (x < -80 || x > W + 80) continue;
            ui.disc(x, y, r, (int) p[3], .85f);
            ui.disc(x - r * .22f, y - r * .2f, r * .62f, (int) p[4], .55f);
            ui.disc(x + r * .3f, y + r * .28f, r * .78f, 0x020814, .45f); // Night side
            if (p[2] == 40) ui.line(x - r * 1.7f, y + r * .25f, x + r * 1.7f, y - r * .25f, 3, 0xD9C8A0, .6f);
        }
        for (int i = 2; i + 1 < Data.MISSIONS.length; i++) {
            ui.line(nodeX(i) - mapX, nodeY(i) - mapY, nodeX(i + 1) - mapX, nodeY(i + 1) - mapY, 1, Ui.COBALT, .35f);
        }
        for (int i = 0; i < Data.MISSIONS.length; i++) {
            String name = Data.MISSIONS[i].name;
            float w = Math.max(118, Ui.textW(name, 9) + 34), h = 26, x = nodeX(i) - mapX - w / 2, y = nodeY(i) - mapY - h / 2;
            if (x > W || x + w < 0) continue;
            boolean press = mapTouch >= 0 && mapMoved < 10 && mapLastX >= x && mapLastX <= x + w && mapLastY >= y && mapLastY <= y + h;
            ui.text(missionLabel(i), x + w / 2, y - 10, 6.5f, i < Data.FIRST_MISSION ? Ui.GREEN : Ui.DIM, 1, 1);
            ui.plate(x, y, w, h, 7, press ? 0x1C3F7A : 0x0A1830, .9f);
            ui.plateLine(x, y, w, h, 7, 1, Ui.COBALT, press ? 1 : .75f);
            ui.text(name, x + w / 2, y + h / 2 - 4.5f, 9, Ui.INK, 1, 1);
            if (medals[i] > 0) ui.disc(x + w - 4, y + 2, 5, medalColor(medals[i]), 1);
            if (tapX >= x && tapX <= x + w && tapY >= y && tapY <= y + h) { synth.play(Synth.S_CLICK, .6f); missionIdx = i; screen = Screen.BRIEFING; }
        }
        ui.gradV(0, 0, W, 46, 0x000000, .75f, 0);
        ui.text("SELECT MISSION", 62, 15, 15, Ui.INK, 1, 0);
        if (button("<", 12, 9, 38, 30, Ui.COBALT, false)) { mapPlaced = false; goBack(Screen.TITLE); }
        ui.text("MEDAL POINTS " + Data.medalPoints(medals) + "/" + Data.MOST_POINTS, W - 14, 18, 7, Ui.AMBER, 1, 2);
        ui.text("DRAG TO EXPLORE", W - 14, H - 18, 7, Ui.COBALT, 1, 2);
    }
    private static int medalColor(int m) { return m == 3 ? 0xFFD54A : m == 2 ? 0xC8D4E0 : 0xC9803F; }

    private void briefing(boolean back) {
        Data.Mission m = Data.MISSIONS[missionIdx];
        headerBar(m.name, Screen.CAMPAIGN);
        if (back) { goBack(Screen.CAMPAIGN); return; }
        float W = ui.w, H = ui.h;
        ui.panel(14, 54, W * .56f, H - 68, .86f);
        ui.text(missionLabel(missionIdx) + "  /  " + Data.ENVS[m.env].name, 26, 64, 8, Ui.AMBER, 1, 0);
        ui.wrapped(m.brief, 26, 82, W * .56f - 26, 10, Ui.INK, 1);
        if (missionIdx > 0) {
            String[] need = {"FINISH THE MISSION", "WITHOUT LOSING YOUR SHIP", "SAME, OVER HALF HULL, PILOT OR ACE"};
            for (int i = 0; i < 3; i++) {
                boolean got = medals[missionIdx] > i;
                ui.disc(31, H - 135 + i * 12, 3.5f, medalColor(i + 1), got ? 1 : .3f);
                ui.text(need[i], 41, H - 138 + i * 12, 6, got ? Ui.INK : Ui.DIM, 1, 0);
            }
        }
        ui.rect(26, H - 94, W * .56f - 24, 1, Ui.DIM, .6f);
        ui.text("OBJECTIVE", 26, H - 86, 7, Ui.DIM, 1, 0);
        ui.wrapped(m.goal, 26, H - 73, W * .56f - 26, 9, Ui.GREEN, 1);
        ui.text(Data.ENVS[m.env].blurb.toUpperCase(java.util.Locale.ROOT), 26, H - 38, 7, Ui.DIM, 1, 0);
        float x = W * .56f + 24, w = W - x - 14;
        Data.ShipClass c = Data.SHIPS[currentShip];
        Loadout lo = hangar[currentShip];
        if (row("SHIP", c.name, x, 54, w, 34)) openHangar();
        if (row("FLIGHT", lo.fighter ? "FIGHTER" : "INTERCEPTOR", x, 92, w, 34)) { lo.fighter = !lo.fighter; save(); }
        if (row("DIFFICULTY", Data.DIFFICULTY[difficulty], x, 130, w, 34)) { difficulty = (difficulty + 1) % 3; save(); }
        ui.text(lo.fighter ? "ROLL AND PULL. NO LEVEL HORIZON." : "BANK TO TURN. HORIZON STAYS LEVEL.", x + 4, 174, 6.5f, lo.fighter ? Ui.AMBER : Ui.GREEN, 1, 0);
        ui.text(Data.GUN_NAMES[lo.gun], x + 4, 188, 7, Ui.DIM, 1, 0);
        ui.text(Data.SEC_NAMES[lo.secondary], x + 4, 200, 7, Ui.DIM, 1, 0);
        if (button("LAUNCH", x, H - 66, w, 52, Ui.AMBER, true)) startMission(missionIdx);
    }

    private void openHangar() { hangarReturn = screen; screen = Screen.HANGAR; }

    /** The lobby stays connected while a player is fitting a ship. */
    private void keepLobbyAlive(float dt) {
        if (host != null) { host.hostLoadout = hangar[currentShip]; host.update(dt); }
        if (client != null) {
            client.setLoadout(hangar[currentShip]);
            client.update(dt, idleInput);
            if (client.hostLeft) { closeNet(); plat.p2pStop(); joinError = "The host closed the game."; screen = Screen.LOCAL; }
            else if (client.world != null) beginMatch(client.world, client.world.ships.get(client.myShip));
        }
    }

    private void hangar(boolean back) {
        headerBar("HANGAR", hangarReturn);
        if (back) { goBack(hangarReturn); return; }
        float W = ui.w, H = ui.h;
        Loadout l = hangar[currentShip];
        Data.ShipClass c = Data.SHIPS[currentShip];
        Data.Stats st = new Data.Stats(l);
        // Ship tabs
        float tw = Math.min(84, (W * .47f - 12) / 4), tx0 = 14, ty0 = 48;
        for (int i = 0; i < Data.PLAYABLE_SHIPS; i++) {
            float x = tx0 + (i % 4) * (tw + 3), y = ty0 + (i / 4) * 24;
            boolean sel = i == currentShip, press = hovering(x, y, tw, 21);
            ui.rect(x, y, tw, 21, sel ? 0x16386E : 0x0A1830, sel || press ? .9f : .5f); ui.rect(x, y + 20, tw, sel ? 2 : 1, Ui.COBALT, sel ? 1 : .35f);
            ui.text(Data.SHIPS[i].name, x + tw / 2, y + 7, Math.min(7, (tw - 4) / Data.SHIPS[i].name.length() / .92f), sel ? 0xFFFFFF : Ui.INK, 1, 1);
            if (tappedIn(x, y, tw, 21)) { currentShip = i; hangarDetail = -1; save(); }
        }
        // Bottom-left: class and stats, left of the preview ship
        float sx = 14, sy = H - 120;
        ui.panel(sx, sy - 8, 164, 120, .8f);
        ui.text(l.fighter ? "FIGHTER" : "INTERCEPTOR", sx + 8, sy - 1, 7, l.fighter ? Ui.AMBER : Ui.GREEN, 1, 0);
        ui.text(l.fighter ? "ROLL AND PULL" : "BANK TO TURN", sx + 156, sy - 1, 6.5f, Ui.DIM, 1, 2);
        statBar("HULL", st.hull / 240, sx + 8, sy + 12);
        statBar("SHIELD", st.shield / 250, sx + 8, sy + 26);
        statBar("SPEED", st.speed / 170, sx + 8, sy + 40);
        statBar("TURN", st.turn / 2.1f, sx + 8, sy + 54);
        ui.text("GUNS " + c.guns + "  PYLONS " + c.pylons + "  BAYS " + c.modules, sx + 8, sy + 70, 6.5f, Ui.DIM, 1, 0);
        ui.text("AMMO " + st.ammo + "  ROLLS " + st.evades, sx + 8, sy + 84, 6.5f, Ui.DIM, 1, 0);
        // Right: fitting
        float x = W * .53f, w = W - x - 14, y = 48, rh = c.modules > 2 ? 32 : 33;
        if (row("FLIGHT", l.fighter ? "FIGHTER" : "INTERCEPTOR", x, y, w, rh)) { l.fighter = !l.fighter; hangarDetail = 9; save(); } y += rh + 4;
        if (row("GUN", Data.GUN_NAMES[l.gun], x, y, w, rh)) { l.gun = (l.gun + 1) % 3; hangarDetail = 0; save(); } y += rh + 4;
        if (row("PYLON", Data.SEC_NAMES[l.secondary], x, y, w, rh)) { l.secondary = (l.secondary + 1) % 3; hangarDetail = 1; save(); } y += rh + 4;
        for (int i = 0; i < c.modules; i++) {
            if (row("BAY " + (i + 1), Data.MOD_NAMES[l.mods[i]], x, y, w, rh)) { cycleModule(l, i); hangarDetail = 2 + i; save(); }
            y += rh + 4;
        }
        int points = Data.medalPoints(medals);
        if (row("PAINT", Data.PAINTS[l.paint].name, x, y, w, rh)) {
            do l.paint = (l.paint + 1) % Data.PAINTS.length; while (Data.PAINTS[l.paint].points > points);
            hangarDetail = 10; save();
        }
        y += rh + 4;
        String info = hangarDetail == 10 ? paintInfo(points) : hangarDetail == 9 ? (l.fighter ? "Fighter: rolls and pulls with no level flight. Harder, and turns tighter." : "Interceptor: banks to turn and keeps the horizon level.") : hangarDetail == 0 ? Data.GUN_INFO[l.gun] : hangarDetail == 1 ? Data.SEC_INFO[l.secondary] : hangarDetail >= 2 && hangarDetail - 2 < c.modules ? Data.MOD_INFO[l.mods[hangarDetail - 2]] : c.blurb;
        ui.wrapped(info, x + 2, y + 5, w, 8, Ui.AMBER, 1);
    }
    private static String paintInfo(int points) {
        for (Data.PaintJob p : Data.PAINTS) if (p.points > points) return "Next: " + p.name + " at " + p.points + " medal points. You have " + points + ". Bronze is 1, silver 2, gold 3.";
        return "Every paint earned.";
    }
    private void cycleModule(Loadout l, int slot) {
        int v = l.mods[slot];
        for (int tries = 0; tries < Data.MOD_COUNT; tries++) {
            v = (v + 1) % Data.MOD_COUNT;
            boolean dup = false;
            for (int k = 0; k < 4; k++) if (k != slot && l.mods[k] == v && v != 0) dup = true;
            if (!dup) break;
        }
        l.mods[slot] = v;
    }
    private void statBar(String name, float v, float x, float y) {
        ui.text(name, x, y, 6, Ui.DIM, 1, 0);
        float bx = x + 50, bw = 98;
        ui.rect(bx, y + 2, bw, 3, 0x24344C, 1);
        ui.rect(bx, y + 2, bw * Math.min(1, v), 3, Ui.COBALT, 1);
    }

    private void settings(boolean back) {
        headerBar("SETTINGS", Screen.TITLE);
        if (back) { goBack(Screen.TITLE); return; }
        float W = ui.w, H = ui.h, colW = (W - 36) / 2, x0 = 14, x1 = x0 + colW + 8, rh = 36, y0 = 50, g = 5;
        String tilt = plat.tilt() == null ? "TOUCH (NO SENSOR)" : control == CTRL_TILT ? "GYRO TILT" : "TOUCH STICK";
        if (row("CONTROLS", tilt, x0, y0, colW, rh)) { control = plat.tilt() == null ? CTRL_TOUCH : 1 - control; save(); }
        if (row("SENSITIVITY", Math.round(sensitivity * 100) + "%", x0, y0 + rh + g, colW, rh)) { sensitivity = sensitivity >= 1.75f ? .5f : sensitivity + .25f; save(); }
        invertRow(true, x0, y0 + 2 * (rh + g), colW, rh);
        invertRow(false, x0, y0 + 3 * (rh + g), colW, rh);
        if (row("VIEW", VIEW_NAMES[view], x0, y0 + 4 * (rh + g), colW, rh)) { view = (view + 1) % 3; save(); }
        if (row("CALLSIGN", callsign, x1, y0, colW, rh)) plat.promptText("Callsign", callsign, new java.util.function.Consumer<String>() {
            @Override public void accept(String s) { callsign = cleanName(s); save(); }
        });
        if (row("SOUND", Math.round(volume * 100) + "%", x1, y0 + rh + g, colW, rh)) { volume = volume >= .95f ? 0 : volume + .2f; applyAudio(); save(); }
        if (row("MUSIC", Math.round(musicVol * 100) + "%", x1, y0 + 2 * (rh + g), colW, rh)) { musicVol = musicVol >= .95f ? 0 : musicVol + .25f; applyAudio(); save(); }
        if (row("DIFFICULTY", Data.DIFFICULTY[difficulty], x1, y0 + 3 * (rh + g), colW, rh)) { difficulty = (difficulty + 1) % 3; save(); }
        if (row("FRAME RATE", maxRefresh ? "DISPLAY MAXIMUM" : "60", x1, y0 + 4 * (rh + g), colW, rh)) { maxRefresh = !maxRefresh; plat.setMaxRefresh(maxRefresh); save(); }
        fov = slider("VERTICAL FIELD OF VIEW", Math.round(fov) + " DEG", fov, FOV_MIN, FOV_MAX, x0, y0 + 5 * (rh + g), colW, 44);
        if (row("MUSIC TEST", musicVol <= 0 ? "MUSIC IS OFF" : musicTest < 0 ? "PLAY" : (musicTest + 1) + "/" + Synth.M_COUNT + "  " + Synth.trackName(musicTest).toUpperCase(java.util.Locale.ROOT), x1, y0 + 5 * (rh + g), colW, 44)) {
            musicTest = musicTest + 1 >= Synth.M_COUNT ? -1 : musicTest + 1; musicTestAt = time; synth.intensity = 0;
        }
        float y1 = y0 + 5 * (rh + g) + 49, w3 = (W - 28 - 16) / 3;
        if (row("UPDATE CHECK", autoUpdate ? "ON OPENING" : "OFF", x0, y1, w3, rh)) { autoUpdate = !autoUpdate; save(); }
        Update.State us = plat.update().state;
        String found = us == Update.State.CHECKING ? "CHECKING" : us == Update.State.CURRENT ? "UP TO DATE" : "CHECK NOW";
        if (row("VERSION " + plat.version(), found, x0 + w3 + 8, y1, w3, rh) && us != Update.State.CHECKING) { askedByHand = true; plat.checkForUpdate(); }
        if (row("SUPPORT", "KO-FI", x0 + 2 * (w3 + 8), y1, w3, rh)) plat.openUrl("https://ko-fi.com/lionblaze55");
        ui.text("FREE SOFTWARE, GPL-3.0. SOURCE AND HELP: GITHUB.COM/LIONBLAZE55/COBALT-WING", 14, H - 13, 6, Ui.DIM, 1, 0);
    }
    private boolean tilting() { return control == CTRL_TILT && plat.tilt() != null; }

    /** Inverts one axis of whichever control is in use. Tilt and the stick each remember their own. */
    private void invertRow(boolean vertical, float x, float y, float w, float h) {
        boolean t = tilting(), on = t ? vertical ? tiltInvY : tiltInvX : vertical ? stickInvY : stickInvX;
        if (!row((t ? "TILT " : "STICK ") + (vertical ? "UP/DOWN" : "LEFT/RIGHT"), on ? "INVERTED" : "NORMAL", x, y, w, h)) return;
        if (t) { if (vertical) tiltInvY = !on; else tiltInvX = !on; } else if (vertical) stickInvY = !on; else stickInvX = !on;
        save();
    }

    private static String cleanName(String s) {
        String t = s == null ? "" : s.replaceAll("[^A-Za-z0-9 _\\-]", "").trim().toUpperCase(java.util.Locale.ROOT);
        if (t.isEmpty()) t = "PILOT";
        return t.length() > 12 ? t.substring(0, 12) : t;
    }

    private void howTo(boolean back) {
        headerBar("HOW TO FLY", Screen.TITLE);
        if (back) { goBack(Screen.TITLE); return; }
        float W = ui.w, x = 16, w = W * .46f, y = 54;
        y += heading("STEERING", x, y);
        y += ui.wrapped("Turn the phone like a steering wheel. Tip the top edge toward you to climb. Press CENTER to reset neutral. Switch to a touch stick in Settings.", x, y, w, 8, Ui.INK, 1) + 6;
        y += heading("INTERCEPTORS", x, y);
        y += ui.wrapped("Bank left or right to turn. The horizon stays level, so you always know which way is up.", x, y, w, 8, Ui.INK, 1) + 6;
        y += heading("FIGHTERS", x, y);
        ui.wrapped("Harder, with no level flight. Roll until the enemy is above you, then pull back toward them.", x, y, w, 8, Ui.INK, 1);
        float x2 = W * .52f; w = W - x2 - 14; y = 54;
        y += heading("GUNS", x2, y);
        y += ui.wrapped("Put the crosshair on the amber box ahead of the target. The box shows where your shots will land.", x2, y, w, 8, Ui.INK, 1) + 6;
        y += heading("MISSILES", x2, y);
        y += ui.wrapped("Bring a target inside the ring. White brackets close on it in about a second. When they stop flashing and the missile button lights up, fire. Torpedoes need no lock.", x2, y, w, 8, Ui.INK, 1) + 6;
        y += heading("ROLL AND BOOST", x2, y);
        y += ui.wrapped("ROLL is a barrel roll to the side you are steering. It dodges fire and shakes off missiles: when MISSILE flashes, press it or shake the phone. Rolls and BOOST both recharge.", x2, y, w, 8, Ui.INK, 1) + 6;
        y += heading("THROTTLE", x2, y);
        ui.wrapped("Slide on the gauge at the right edge. Slower turns tighter.", x2, y, w, 8, Ui.INK, 1);
    }
    private float heading(String s, float x, float y) { ui.text(s, x, y, 9, Ui.AMBER, 1, 0); return 15; }

    private void skirmish(boolean back) {
        headerBar("BOT BATTLE", Screen.TITLE);
        if (back) { goBack(Screen.TITLE); return; }
        float W = ui.w, H = ui.h, x = 14, w = W * .56f, rh = 44, y = 54, g = 6;
        if (row("MODE", World.MODE_NAMES[skirmishMode], x, y, w, rh)) { skirmishMode = skirmishMode == World.MODE_CTF ? World.MODE_SURVIVAL : skirmishMode + 1; }
        y += rh + g;
        if (row("ARENA", Data.ENVS[skirmishEnv].name, x, y, w, rh)) skirmishEnv = (skirmishEnv + 1) % Data.ENVS.length;
        y += rh + g;
        if (row("BOTS", "" + skirmishBots, x, y, w, rh)) skirmishBots = skirmishBots >= 11 ? 1 : skirmishBots + 1;
        y += rh + g;
        if (row("SHIP", Data.SHIPS[currentShip].name, x, y, w, rh)) openHangar();
        ui.wrapped(Data.ENVS[skirmishEnv].blurb, x + w + 14, 58, W - x - w - 28, 9, Ui.INK, 1);
        if (button("START", x + w + 14, H - 70, W - x - w - 28, 54, Ui.AMBER, true)) startSkirmish();
    }

    private void local(boolean back) {
        headerBar("LOCAL MULTIPLAYER", Screen.TITLE);
        if (back) { goBack(Screen.TITLE); return; }
        float W = ui.w, H = ui.h, w = (W - 42) / 2, h = 112, y = 62;
        if (button("HOST A GAME", 14, y, w, h, Ui.AMBER, true)) startHosting();
        if (button("JOIN A GAME", 28 + w, y, w, h, Ui.COBALT, true)) startJoining();
        ui.wrapped("Phones connect directly over Wi-Fi Direct. You need no router, server or internet. One phone hosts and up to seven can join.", 14, y + h + 14, W - 28, 9, Ui.INK, 1);
        ui.wrapped("It also works on a shared Wi-Fi network or a phone hotspot. Keep Wi-Fi and location on, and allow location if Android asks. The game only uses it to find phones.", 14, y + h + 46, W - 28, 9, Ui.DIM, 1);
        ui.text("YOUR SHIP: " + Data.SHIPS[currentShip].name, 14, H - 26, 9, Ui.DIM, 1, 0);
        if (!joinError.isEmpty()) ui.text(joinError, W - 14, H - 26, 7.5f, Ui.RED, 1, 2);
    }

    private void startHosting() {
        try {
            host = new Net.Host(callsign, hangar[currentShip], Net.GAME_PORT);
            plat.p2pStartHost();
            screen = Screen.LOBBY;
        } catch (IOException e) { joinError = "Could not open the game port. Close other games and try again."; }
    }
    private void startJoining() {
        try {
            discovery = new Net.Discovery();
            plat.p2pStartScan();
            joinError = "";
            screen = Screen.JOIN;
        } catch (IOException e) { joinError = "Could not listen for games. Try again."; }
    }

    private String pendingP2p;
    private void join(float dt, boolean back) {
        headerBar("JOIN A GAME", Screen.LOCAL);
        boolean leave = back || screen != Screen.JOIN;
        if (leave) { closeNet(); plat.p2pStop(); screen = Screen.LOCAL; return; }
        discovery.update(dt);
        float W = ui.w, H = ui.h, y = 54, rh = 40;
        ui.text(plat.p2pStatus(), 14, H - 22, 7, Ui.DIM, 1, 0);
        if (!joinError.isEmpty()) ui.text(joinError, 14, H - 36, 7, Ui.RED, 1, 0);
        for (Net.Discovery.Found f : discovery.found) {
            if (row(f.name + " (SAME NETWORK)", World.MODE_NAMES[f.mode] + "  " + f.humans + "P", 14, y, W - 28, rh)) { connectTo(f.addr); return; }
            y += rh + 5;
        }
        List<Platform.Peer> peers = plat.p2pPeers();
        for (int i = 0; i < peers.size() && y < H - 80; i++) {
            Platform.Peer p = peers.get(i);
            if (row(p.name, p.isHost ? "GAME HOST" : "NEARBY PHONE", 14, y, W - 28, rh)) { pendingP2p = p.address; plat.p2pConnect(p.address); }
            y += rh + 5;
        }
        if (discovery.found.isEmpty() && peers.isEmpty()) {
            float a = .6f + .4f * (float) Math.sin(time * 3);
            ui.text("LOOKING FOR GAMES", W / 2, 120, 14, Ui.INK, a, 1);
            ui.text("ASK THE OTHER PLAYER TO TAP HOST A GAME", W / 2, 150, 8, Ui.DIM, 1, 1);
        }
        java.net.InetAddress owner = plat.p2pOwnerAddress();
        if (owner != null && pendingP2p != null) { pendingP2p = null; connectTo(owner); }
    }
    private void connectTo(java.net.InetAddress a) {
        try {
            client = new Net.Client(a, Net.GAME_PORT, callsign, hangar[currentShip]);
            if (discovery != null) { discovery.close(); discovery = null; }
            screen = Screen.LOBBY;
        } catch (IOException e) { joinError = "Could not connect. Try again."; }
    }
    private void closeNet() {
        if (host != null) { host.close(); host = null; }
        if (client != null) { client.close(); client = null; }
        if (discovery != null) { discovery.close(); discovery = null; }
    }

    private void lobby(float dt, boolean back) {
        headerBar(host != null ? "HOST LOBBY" : "LOBBY", Screen.LOCAL);
        if (back) { closeNet(); plat.p2pStop(); screen = Screen.LOCAL; return; }
        if (screen != Screen.LOBBY) { closeNet(); plat.p2pStop(); return; }
        float W = ui.w, H = ui.h;
        Net.Lobby l;
        if (host != null) {
            host.hostLoadout = hangar[currentShip];
            host.update(dt);
            l = host.lobby;
        } else {
            client.setLoadout(hangar[currentShip]);
            client.update(dt, idleInput);
            l = client.lobby;
            if (client.hostLeft) { closeNet(); plat.p2pStop(); joinError = "The host closed the game."; screen = Screen.LOCAL; return; }
            if (client.world != null) { beginMatch(client.world, client.world.ships.get(client.myShip)); return; }
        }
        float x = 14, w = W * .46f, y = 54;
        ui.text("PILOTS " + l.names.size() + "/" + Net.MAX_HUMANS, x, y, 8, Ui.AMBER, 1, 0); y += 15;
        for (String n : l.names) { ui.rect(x, y, w, 22, Ui.PANEL, .75f); ui.text(n, x + 8, y + 7, 9, Ui.INK, 1, 0); y += 25; }
        if (client != null && !client.connected) { ui.text("CONNECTING", x, y + 8, 10, Ui.AMBER, .7f + .3f * (float) Math.sin(time * 4), 0); }
        float rx = x + w + 12, rw = W - rx - 14, rh = 36, ry = 54;
        if (host != null) {
            if (row("MODE", World.MODE_NAMES[l.mode], rx, ry, rw, rh)) l.mode = l.mode == World.MODE_CTF ? World.MODE_SURVIVAL : l.mode + 1;
            ry += rh + 5;
            if (row("ARENA", Data.ENVS[l.env].name, rx, ry, rw, rh)) l.env = (l.env + 1) % Data.ENVS.length;
            ry += rh + 5;
            if (row("BOTS", "" + l.bots, rx, ry, rw, rh)) l.bots = l.bots >= 8 ? 0 : l.bots + 1;
            ry += rh + 5;
            if (row("SHIP", Data.SHIPS[currentShip].name, rx, ry, rw, rh)) openHangar();
            ui.text(plat.p2pStatus(), 14, H - 22, 7, Ui.DIM, 1, 0);
            if (button("START MATCH", rx, H - 58, rw, 44, Ui.AMBER, true)) { host.start(); beginMatch(host.world, host.world.ships.get(0)); }
        } else {
            ui.text(World.MODE_NAMES[l.mode], rx, ry + 4, 10, Ui.INK, 1, 0);
            ui.text(Data.ENVS[l.env].name, rx, ry + 22, 9, Ui.DIM, 1, 0);
            ui.text("BOTS " + l.bots, rx, ry + 38, 9, Ui.DIM, 1, 0);
            if (row("SHIP", Data.SHIPS[currentShip].name, rx, ry + 60, rw, rh)) openHangar();
            ui.text("WAITING FOR THE HOST TO START", rx, H - 44, 7.5f, Ui.AMBER, .7f + .3f * (float) Math.sin(time * 3), 0);
        }
    }
    private final World.Input idleInput = new World.Input();

    // ---- Starting a match ------------------------------------------------------------------
    private void startMission(int m) {
        World.Config c = new World.Config();
        c.mode = World.MODE_CAMPAIGN; c.mission = m; c.difficulty = difficulty; c.seed = 1000 + m;
        c.roster.add(new World.Slot(callsign, 0, hangar[currentShip], false));
        World w = new World(c, true);
        Ship p = w.ships.get(0);
        p.lives = w.mission.objective == Data.OBJ_FREE ? -1 : difficulty == 0 ? 3 : difficulty == 1 ? 2 : 1;
        beginMatch(w, p);
    }

    private void startSkirmish() {
        World.Config c = new World.Config();
        c.mode = skirmishMode; c.env = skirmishEnv; c.difficulty = difficulty; c.seed = System.nanoTime() & 0xffff;
        c.scoreLimit = 15;
        c.roster.add(new World.Slot(callsign, 0, hangar[currentShip], false));
        java.util.Random r = new java.util.Random(c.seed);
        String[] n = {"ARGUS", "BANE", "CINDER", "DUSK", "EMBER", "FLINT", "GALE", "HAVOC", "IRON", "JINX", "KNAVE"};
        int[] counts = {1, 0};
        for (int i = 0; i < skirmishBots; i++) {
            int team = skirmishMode == World.MODE_SURVIVAL ? 0 : counts[0] <= counts[1] ? 0 : 1;
            counts[team]++;
            Loadout l = new Loadout(r.nextInt(Data.PLAYABLE_SHIPS), r.nextInt(3), r.nextInt(2), Data.MOD_SHIELD, Data.MOD_BURNER);
            l.fighter = r.nextBoolean();
            c.roster.add(new World.Slot(n[i], team, l, true));
        }
        World w = new World(c, true);
        for (Ship s : w.ships) if (s.bot) s.aim = Data.DIFF_ENEMY_AIM[difficulty];
        beginMatch(w, w.ships.get(0));
    }

    private void beginMatch(World w, Ship m) {
        world = w; me = m; acc = 0; screen = Screen.PLAY; resultApplied = false;
        throttleSet = .7f; lastComm = w.commSeq - w.comm.size(); commQueue.clear(); feed.clear(); edgeTaught = false;
        heardAlive = m.alive; heardShield = m.shield; heardSpeed = 0; heardCloak = false; heardLowHull = false; heardButtons = 0; heardNear = 0;
        scene.loadEnv(w.mission != null ? w.mission.env : w.cfg.env, w);
        scene.snapCamera(m);
        plat.recenterTilt();
        statusT = 0; awardT = 0; commT = 0; commNow = "";
        introT = w.mission != null && host == null && client == null ? 5.5f : 0;
    }

    // ---- Flying ----------------------------------------------------------------------------
    private static final float GAUGE_Y = 86, GAUGE_H = 148;
    private float throttleSet = .7f; private int lastComm;
    private int stickId = -1, gaugeId = -1; private float stickX, stickY, stickCX, stickCY;
    private final ArrayList<String> commQueue = new ArrayList<>(); private String commNow = ""; private float commT;
    private final ArrayList<String[]> feed = new ArrayList<>(); private final ArrayList<Float> feedT = new ArrayList<>();
    private float missileWarn, lockSoundT, hurtFlash; private float lastHull, lastShield; private boolean wasLocked;
    private int latch; private float latchT;

    private void readControls(float dt) {
        World.Input in = me.in;
        float W = ui.w, H = ui.h;
        // Fire buttons and gauge claim their touches first; whatever is left can steer.
        int btn = 0;
        float gunX = W - 74, gunY = H - 70, gunR = 50;
        boolean tiltMode = control == CTRL_TILT && plat.tilt() != null;
        // Tilt mode uses the original layout: missiles bottom left, laser bottom right. The touch stick needs the left thumb, so missiles stay right there.
        float mslX = tiltMode ? 62 : W - 170, mslY = tiltMode ? H - 62 : H - 48, mslR = tiltMode ? 46 : 35;
        float evX = W - 158, evY = H - 134, evR = 30;
        for (Touch t : touches) {
            if (!t.down) continue;
            if (near(t, gunX, gunY, gunR)) btn |= World.BTN_FIRE;
            else if (near(t, mslX, mslY, mslR)) btn |= World.BTN_MISSILE;
            else if (near(t, evX, evY, evR)) btn |= World.BTN_EVADE;
            else if (near(t, W - 98, H - 150, 28)) btn |= World.BTN_BOOST;
            else if (me.st.cloak && near(t, W - 228, H - 104, 25)) btn |= World.BTN_CLOAK;
            else if (me.st.batteries > 0 && near(t, W - 228, H - 158, 25)) btn |= World.BTN_BATTERY;
        }
        // Throttle gauge
        float gx = W - 44, gy = GAUGE_Y, gh = GAUGE_H;
        if (gaugeId >= 0) {
            boolean alive = false;
            for (Touch t : touches) if (t.id == gaugeId && t.down) alive = true;
            if (!alive) gaugeId = -1;
        }
        for (Touch t : touches) if (t.fresh && t.x > gx - 14 && t.y > gy - 12 && t.y < gy + gh + 12 && gaugeId < 0) { gaugeId = t.id; }
        boolean boostZone = false;
        for (Touch t : touches) if (t.id == gaugeId && t.down) {
            float v = 1 - (t.y - gy - gh * .14f) / (gh * .86f);
            throttleSet = V3.clamp(v, 0, 1);
            if (t.y < gy + gh * .14f) boostZone = true;
        }
        if (boostZone) btn |= World.BTN_BOOST;
        // Steering
        float pitch = 0, roll = 0;
        boolean useTilt = control == CTRL_TILT && plat.tilt() != null;
        if (useTilt) {
            float[] tl = plat.tilt();
            pitch = shapeTilt(tl[0]); roll = shapeTilt(tl[1]);
        } else {
            // How far the thumb travels for full deflection. Sensitivity shortens it; it never caps the turn.
            float R = stickTravel();
            if (stickId >= 0) {
                boolean alive = false;
                for (Touch t : touches) if (t.id == stickId && t.down) { alive = true; stickX = t.x; stickY = t.y; }
                if (!alive) stickId = -1;
            }
            // Any finger that went down on the left part of the screen steers, even one already resting there.
            if (stickId < 0) for (Touch t : touches) if (t.down && t.sx < W * .46f && t.sy > 100) {
                stickId = t.id; stickX = t.x; stickY = t.y;
                // Keep the whole stick on the screen, so full deflection is always within reach.
                stickCX = Math.max(R + 6, t.sx); stickCY = V3.clamp(t.sy, R + 6, H - R - 6);
                break;
            }
            if (stickId >= 0) {
                // The base follows a thumb that slides past the edge, so reversing responds at once.
                if (stickX - stickCX > R) stickCX = stickX - R; else if (stickX - stickCX < -R) stickCX = stickX + R;
                if (stickY - stickCY > R) stickCY = stickY - R; else if (stickY - stickCY < -R) stickCY = stickY + R;
                roll = shapeStick((stickX - stickCX) / R); pitch = shapeStick((stickY - stickCY) / R);
            }
        }
        if (useTilt && plat.consumeShake()) { btn |= World.BTN_EVADE; } // Shaking the phone breaks missile locks.
        if (useTilt ? tiltInvY : stickInvY) pitch = -pitch;
        if (useTilt ? tiltInvX : stickInvX) roll = -roll;
        in.pitch = pitch; in.roll = roll; in.throttle = throttleSet;
        if (debugThrottle >= 0) { in.pitch = 0; in.roll = 0; in.throttle = Math.min(1, debugThrottle); btn = debugThrottle > 1 ? World.BTN_BOOST : 0; }
        // Brief taps of edge buttons must survive until the next network send.
        int edge = btn & (World.BTN_MISSILE | World.BTN_EVADE | World.BTN_CLOAK | World.BTN_BATTERY);
        if (edge != 0) { latch |= edge; latchT = .08f; }
        else if (latchT > 0) { latchT -= dt; if (latchT <= 0) latch = 0; }
        in.buttons = btn | latch;
    }
    private float stickTravel() { return V3.clamp(52 / sensitivity, 30, 104); }

    /** A small dead zone, then a gentle curve: fine aim near the middle, full turn at the rim. */
    private static float shapeStick(float v) {
        float a = Math.min(1, Math.abs(v));
        if (a < .08f) return 0;
        a = (a - .08f) / .92f;
        a *= .55f + .45f * a;
        return v < 0 ? -a : a;
    }

    private static boolean near(Touch t, float x, float y, float r) { float a = t.x - x, b = t.y - y; return a * a + b * b < r * r; }

    /** Small dead zone and a gentle curve: fine aim near center, full stick at about 25 degrees. */
    private float shapeTilt(float rad) {
        float full = .31f / sensitivity, dead = .02f; // Full turn at about 18 degrees: players in StarPagga footage steer with 10 to 15.
        float a = Math.abs(rad);
        if (a < dead) return 0;
        float v = Math.min(1, (a - dead) / (full - dead));
        v = v * (.45f + .55f * v);
        return rad < 0 ? -v : v;
    }

    private float introT;

    /** Mission opening: the camera sweeps around your ship while the title shows. The battle waits. */
    private void introFrame(float dt) {
        float total = 5.5f;
        introT -= dt;
        for (Touch t : touches) if (t.fresh) { t.taken = true; introT = 0; }
        float k = 1 - Math.max(0, introT) / total, a = 2.7f - k * 2.4f, dist = 44 - k * 12;
        V3 cam = me.pos.plus(me.rot.rot((float) Math.sin(a) * dist, 7 + k * 3, (float) Math.cos(a) * dist));
        scene.lookAt(cam, me.pos.plus(me.rot.forward().times(6)));
        Data.Env e = world.env;
        scene.drawBackdrop(e);
        scene.drawWorld(world);
        scene.drawEffects(world, null);
        ui.begin();
        float W = ui.w, H = ui.h, fade = Math.min(1, Math.min(k * 6, introT * 2.5f));
        ui.rect(0, 0, W, 30, 0x000000, 1); ui.rect(0, H - 30, W, 30, 0x000000, 1);
        ui.text(missionLabel(missionIdx), W / 2, H * .62f, 9, Ui.AMBER, fade, 1);
        ui.text(world.mission.name, W / 2, H * .62f + 16, 20, Ui.INK, fade, 1);
        ui.text("COBALT SQUADRON", 16, H - 62, 8, Ui.COBALT, fade, 0);
        ui.text(e.name, 16, H - 49, 7, Ui.DIM, fade, 0);
        ui.text("TAP TO SKIP", W - 16, H - 20, 6.5f, Ui.DIM, 1, 2);
        ui.end();
        if (introT <= 0) { scene.snapCamera(me); plat.recenterTilt(); }
    }

    private void frameGame(float dt, boolean back) {
        boolean paused = screen == Screen.PAUSE;
        if (back) { if (paused) screen = Screen.PLAY; else screen = Screen.PAUSE; paused = screen == Screen.PAUSE; }
        if (introT > 0 && !paused) { introFrame(dt); return; }
        boolean networked = host != null || client != null;
        if (!paused || networked) {
            if (!paused) readControls(dt);
            else { me.in.pitch = 0; me.in.roll = 0; me.in.buttons = 0; }
            if (host != null) host.update(dt);
            if (client != null) {
                client.update(dt, me.in);
                if (client.hostLeft) { endToMenu("The host left the game."); return; }
                if (client.world == null) { world = null; me = null; screen = Screen.LOBBY; return; }
            }
            acc += dt;
            int steps = 0;
            while (acc >= World.DT && steps < 6) {
                rememberShips();
                if (client != null) client.smooth(World.DT);
                world.step();
                acc -= World.DT; steps++;
            }
            if (steps == 6) acc = 0;
            scene.stepParticles(dt);
            scene.emitTrails(world, dt);
        }
        scene.consumeEvents(world, me.id);
        reactToEvents();
        updateAudio(dt);
        if (world.state != World.RUNNING && screen == Screen.PLAY) { endMatch(); }

        blendIn(!paused || networked);
        if (debugDrawn != null && world.ships.size() > 1) { V3 q = world.ships.get(1).pos; debugDrawn[0] = q.x; debugDrawn[1] = q.y; debugDrawn[2] = q.z; }
        boolean inside = view < 2 && me.alive; // After a kill, pull back outside to watch the respawn.
        scene.chase(me, dt, inside);
        Data.Env e = world.env;
        scene.drawBackdrop(e);
        scene.drawWorld(world);
        scene.drawEffects(world, me);
        scene.drawLensFlare(e);
        if (inside && view == 1) scene.drawCockpit(me, e);
        ui.begin();
        if (!debugNoHud) hud(dt);
        if (screen == Screen.PAUSE) pauseMenu();
        ui.end();
        blendOut();
    }

    private boolean wasBoosting;
    private float hitMarkT, hitSoundAt, killT, killAt = -99;
    private int streak;
    private String killText = "";
    // What the ship was doing last frame, so a change can be given its sound.
    private float heardShield, heardSpeed, lastGunAt = -9, lastOtherShotAt = -9, lastWhizAt = -9, myLaunchAt = -9;
    private boolean heardAlive = true, heardCloak, heardLowHull;
    private int heardButtons, heardNear;

    /**
     * The sounds that follow from what the ship is doing, rather than from an event: the engine, boost, the
     * shield going down and coming back, cloak, bumps, buttons that can't do anything, near misses and locks.
     */
    private void updateAudio(float dt) {
        synth.engineLevel = me.alive ? .55f + me.throttle * .45f : 0;
        synth.engineBoost = me.alive && me.boosting ? 1 : 0;
        boolean boosting = synth.engineBoost > 0;
        if (boosting && !wasBoosting) synth.play(Synth.S_BOOST, .55f);
        if (!boosting && wasBoosting && me.alive) synth.play(Synth.S_BOOST_END, .4f);
        wasBoosting = boosting;
        synth.enginePitch = me.alive ? me.speed / 220f : 0;
        float danger = 0;
        for (Ship s : world.ships) if (s.alive && s.team != me.team && s.pos.dist(me.pos) < 600) danger += .3f;
        for (World.Missile m : world.missiles) if (m.target == me.id && me.alive) danger += .4f;
        synth.intensity += (Math.min(1, danger) - synth.intensity) * Math.min(1, dt * .8f);

        if (me.alive && !heardAlive) synth.play(Synth.S_SPAWN, .7f);
        if (!me.alive && heardAlive) synth.play(Synth.S_DEATH, .9f);
        if (me.alive && heardAlive) {
            if (heardShield > 0 && me.shield <= 0) synth.play(Synth.S_SHIELD_DOWN, .8f);
            else if (me.shield - heardShield > me.st.shield * .3f) synth.play(Synth.S_CELL, .7f); // Only a cell fills it that fast.
            else if (heardShield <= 0 && me.shield > 0) synth.play(Synth.S_SHIELD_UP, .5f);
            boolean low = me.hull < me.st.hull * .3f;
            if (low && !heardLowHull) synth.play(Synth.S_ALARM, .7f);
            heardLowHull = low;
            if (me.cloaked() != heardCloak) synth.play(Synth.S_CLOAK, .6f, 0, me.cloaked() ? 1 : 1.35f);
            // Losing a third of your speed in an instant only happens by flying into something.
            if (heardSpeed > 30 && me.speed < heardSpeed * .72f) { synth.play(Synth.S_BUMP, .95f); plat.vibrate(40); scene.addShake(.3f); }
            // A press that could do nothing gets a flat knock, so it doesn't feel ignored.
            int pressed = me.in.buttons & ~heardButtons;
            if ((pressed & World.BTN_EVADE) != 0 && me.rollT < World.ROLL_TIME - .2f) synth.play(Synth.S_DENY, .6f);
            if ((pressed & World.BTN_MISSILE) != 0 && time - myLaunchAt > .3f && me.missileCd <= 0) synth.play(Synth.S_DENY, .6f);
            // Enemy shots passing close by.
            int near = 0; float side = 0;
            for (World.Bolt b : world.bolts) if (b.team != me.team && b.pos.dist2(me.pos) < 18 * 18) { near++; side = b.pos.minus(me.pos).dot(scene.camRight); }
            if (near > heardNear && time - lastWhizAt > .11f) { synth.play(Synth.S_WHIZ, .5f, V3.clamp(side / 10, -1, 1)); lastWhizAt = time; }
            heardNear = near;
        } else { heardLowHull = false; heardNear = 0; }
        heardAlive = me.alive; heardShield = me.shield; heardSpeed = me.speed; heardCloak = me.cloaked(); heardButtons = me.in.buttons;

        lockSoundT -= dt;
        if (me.alive && me.lockT > 0 && me.lockT < 1 && lockSoundT <= 0) { lockSoundT = .32f - me.lockT * .22f; synth.play(Synth.S_LOCK, .5f, 0, 1 + me.lockT * .25f); } // The pips climb as it closes.
        boolean locked = me.alive && me.lockT >= 1;
        if (locked && !wasLocked) synth.play(Synth.S_LOCKED, .7f);
        wasLocked = locked;
        missileWarn = 0;
        for (World.Missile m : world.missiles) if (m.target == me.id && me.alive) missileWarn = 1;
        if (missileWarn > 0 && ((int) (time * 6)) != ((int) ((time - dt) * 6)) && ((int) (time * 6)) % 2 == 0) synth.play(Synth.S_WARN, .6f);
    }

    /** The sounds of things that happen in the world, placed left or right and quieter with distance. */
    private void reactToEvents() {
        for (Event e : scene.freshEvents) {
            float d = me.pos.dist(new V3(e.x, e.y, e.z));
            float g = Math.max(.05f, 1 - d / 900f);
            float pan = d < 1 ? 0 : new V3(e.x, e.y, e.z).minus(me.pos).dot(scene.camRight) / d;
            Ship by = e.a >= 0 && e.a < world.ships.size() ? world.ships.get(e.a) : null;
            switch (e.type) {
                case World.EV_SHOT: {
                    int kind = e.b & 15, team = (e.b >> 4) & 15;
                    if (e.a == me.id) {
                        // A ship with four guns fires them together: that is one sound, not four on top of each other.
                        if (time - lastGunAt < .045f) break;
                        lastGunAt = time;
                        synth.play(kind == Data.GUN_BEAM ? Synth.S_BEAM : kind == Data.GUN_SCATTER ? Synth.S_SCATTER : Synth.S_PULSE, kind == Data.GUN_PULSE ? .6f : .72f);
                    } else if (d < 500 && time - lastOtherShotAt > .03f) {
                        lastOtherShotAt = time;
                        if (team == me.team) synth.play(kind == Data.GUN_BEAM ? Synth.S_BEAM : kind == Data.GUN_SCATTER ? Synth.S_SCATTER : Synth.S_PULSE, g * .28f, pan);
                        else {
                            // Bigger enemies fire deeper: drones yap, hunters and aces bark, turrets thud.
                            float pitch = by == null ? .7f : by.loadout.ship == Data.DRONE ? 1.25f : by.loadout.ship == Data.HUNTER ? .82f : 1;
                            synth.play(Synth.S_ENEMY, g * .34f, pan, by != null && by.ace ? pitch * .85f : pitch);
                        }
                    }
                    break;
                }
                case World.EV_BOOM: synth.play(e.b < 30 ? Synth.S_POP : e.b > 90 ? Synth.S_BIG_BOOM : Synth.S_BOOM, e.a == me.id ? 1 : Math.max(.2f, g), pan); break;
                case World.EV_HIT:
                    if (e.a >= 2 && e.b == me.id) { // Something hit me: the shield takes it with a buzz, the hull with a crunch.
                        synth.play(me.shield > 0 ? Synth.S_SHIELD_HIT : Synth.S_HIT, e.a == 3 ? 1 : .85f, pan * .6f, e.a == 3 ? .8f : 1);
                        plat.vibrate(e.a == 3 ? 60 : 25); hurtFlash = 1;
                    } else if ((int) e.vx == me.id && e.a >= 1) { // One of my shots landed.
                        hitMarkT = .16f;
                        Ship hit = e.a >= 2 && e.b >= 0 && e.b < world.ships.size() ? world.ships.get(e.b) : null;
                        if (time - hitSoundAt > .07f) { synth.play(hit != null && hit.shield > 0 ? Synth.S_TICK : Synth.S_TICK_HULL, .55f); hitSoundAt = time; }
                    }
                    else if (d < 300) synth.play(Synth.S_TICK_HULL, g * .35f, pan, .8f);
                    break;
                case World.EV_LAUNCH: {
                    boolean mine = e.a == me.id;
                    if (mine) myLaunchAt = time;
                    synth.play(e.b == Data.SEC_TORPEDO ? Synth.S_TORP : Synth.S_LAUNCH, mine ? .9f : g * .5f, mine ? 0 : pan, e.b == Data.SEC_ANTIMATTER ? .8f : 1);
                    break;
                }
                case World.EV_FLARE: synth.play(Synth.S_ROLL, e.a == me.id ? .9f : g * .4f, e.a == me.id ? (e.b == 1 ? .5f : -.5f) : pan); break;
                case World.EV_LIGHTNING: synth.play(Synth.S_THUNDER, .8f); break;
                case World.EV_KILL: {
                    String killer = e.a >= 0 && e.a < world.ships.size() ? world.ships.get(e.a).name : "CRASH";
                    boolean body = e.b >= World.BODY_ID && e.b - World.BODY_ID < world.bodies.size();
                    String victim = body ? world.bodies.get(e.b - World.BODY_ID).name : e.b >= 0 && e.b < world.ships.size() ? world.ships.get(e.b).label() : "?";
                    boolean foe = body ? world.bodies.get(e.b - World.BODY_ID).team != me.team : e.b >= 0 && e.b < world.ships.size() && world.ships.get(e.b).team != me.team;
                    if (e.a == me.id && foe) {
                        streak = time - killAt < 10 ? streak + 1 : 1;
                        killAt = time; killT = 2.4f; killText = victim + " DESTROYED"; hitMarkT = .35f;
                        synth.play(Synth.S_KILL, .7f, 0, Math.min(1.34f, 1 + (streak - 1) * .06f)); scene.addShake(.25f); // Each kill in a row rings a little higher.
                    }
                    if (world.mission == null || e.a == me.id) { feed.add(new String[]{killer, victim}); feedT.add(4f); if (feed.size() > 3) { feed.remove(0); feedT.remove(0); } }
                    if (e.b == me.id) plat.vibrate(220);
                    if (e.a == me.id && e.b >= 0 && e.b < world.ships.size() && world.ships.get(e.b).team != me.team) {
                        totalKills++;
                        for (int k = 0; k < AWARD_KILLS.length; k++) if (totalKills == AWARD_KILLS[k]) unlock(k, AWARD_KILLS[k] + " ENEMIES DESTROYED");
                    }
                    break;
                }
                case World.EV_FLAG:
                    String who = e.a >= 0 && e.a < world.ships.size() ? world.ships.get(e.a).name : "";
                    status(e.b == 0 ? who + " HAS THE FLAG" : e.b == 1 ? who + " RETURNED A FLAG" : who + " SCORED");
                    synth.play(e.b == 2 ? Synth.S_AWARD : Synth.S_LOCKED, .8f);
                    break;
                default:
            }
        }
        while (lastComm < world.commSeq) {
            int back = world.commSeq - lastComm;
            if (back <= world.comm.size()) commQueue.add(world.comm.get(world.comm.size() - back));
            lastComm++;
        }
    }

    private void status(String s) { statusLine = s; statusT = 3; }

    // ---- HUD -------------------------------------------------------------------------------
    private void hud(float dt) {
        float W = ui.w, H = ui.h;
        if (!me.alive) { deadOverlay(); }
        hurtFlash = Math.max(0, hurtFlash - dt * 2.5f);
        if (hurtFlash > 0) {
            ui.gradH(0, 0, 70, H, Ui.RED, hurtFlash * .45f, 0); ui.gradH(W - 70, 0, 70, H, Ui.RED, 0, hurtFlash * .45f);
            ui.gradV(0, 0, W, 50, Ui.RED, hurtFlash * .35f, 0); ui.gradV(0, H - 50, W, 50, Ui.RED, 0, hurtFlash * .35f);
        }
        ui.outline = world.env.ground ? .75f : 0; // Titan's sky is bright orange.
        targets();
        arrows();
        if (me.alive) crosshair(dt);
        radar();
        objectiveBar();
        topInfo(dt);
        zoneWarning();
        float edge = ui.outline;
        ui.outline = 0; // These have plates of their own.
        killBanner(dt);
        gaugeAndButtons();
        comms(dt);
        awardPopup(dt);
        ui.outline = edge;
        if (missileWarn > 0 && ((int) (time * 6)) % 2 == 0) { ui.text("MISSILE", W / 2, H * .68f, 15, Ui.RED, 1, 1); }
        ui.outline = 0;
    }

    private boolean wasNearEdge, edgeTaught;

    /**
     * Says the edge of the combat zone is coming before the ship reaches it, with the distance, and points an
     * arrow back toward the middle. Past the edge the ship is being pulled back in: say that instead. In free
     * flight and the tutorials, Varga explains it the first time.
     */
    private void zoneWarning() {
        if (!me.alive) { wasNearEdge = false; return; }
        float W = ui.w, H = ui.h;
        boolean returning = me.boundaryT > 0;
        float[] lim = world.zone(), p = {me.pos.x, me.pos.y, me.pos.z}, v = {me.vel.x, me.vel.y, me.vel.z};
        float soonest = 99, dist = 0;
        for (int axis = 0; axis < 3; axis++) for (int sign = -1; sign <= 1; sign += 2) {
            if (axis == 1 && sign < 0 && world.env.ground) continue;
            float d = lim[axis] - sign * p[axis], closing = sign * v[axis];
            if (d > 0 && closing > 8 && d / closing < soonest) { soonest = d / closing; dist = d; }
        }
        boolean near = !returning && soonest < 3.2f;
        if (near && !wasNearEdge) synth.play(Synth.S_EDGE, .7f);
        wasNearEdge = near;
        if (!near && !returning) return;
        if (!edgeTaught && world.mission != null && missionIdx < Data.FIRST_MISSION && host == null && client == null) {
            edgeTaught = true;
            commQueue.add(0, "VARGA: That grid is the edge of the combat zone. Turn the way the arrow points.");
        }
        String msg = returning ? "OUTSIDE THE COMBAT ZONE" : "ZONE EDGE " + (int) (dist / 10) * 10 + "M   TURN BACK";
        if (returning || soonest > 1.2f || ((int) (time * 7)) % 2 == 0) ui.text(msg, W / 2, H * .2f, 10, returning ? Ui.RED : Ui.AMBER, 1, 1);
        // The arrow beside the message points at the middle of the zone. Up here it never covers the ship.
        V3 to = new V3(-me.pos.x, (world.env.ground ? world.height(0, 0) + 200 : 0) - me.pos.y, -me.pos.z);
        float x = to.dot(scene.camRight), y = to.dot(scene.camUp), l = (float) Math.sqrt(x * x + y * y);
        if (l < 1 || to.dot(scene.camFwd) > .96f * to.len()) return; // Already pointing at it.
        x /= l; y /= l;
        float cx = W / 2 - Ui.textW(msg, 10) / 2 - 22, cy = H * .2f + 5, s = 8;
        if (ui.outline > 0) ui.disc(cx, cy, 14, 0x040A14, .5f);
        ui.quad(cx + x * s * 1.5f, cy - y * s * 1.5f, cx - x * s + y * s, cy + y * s + x * s, cx - x * s * .3f, cy + y * s * .3f, cx - x * s - y * s, cy + y * s - x * s, returning ? Ui.RED : Ui.AMBER, 1);
    }

    private static final float ARC = .82f; // Half the sweep of the status arcs, in radians.

    /** The reticle. The ring is the missile lock zone; the arcs around it are the ship's vital signs. */
    private void crosshair(float dt) {
        // The nose point sits a little above center in chase view.
        float[] p = scene.project(me.pos.plus(me.rot.forward().times(400)));
        float x = p[0] * ui.w, y = p[1] * ui.h, pi = (float) Math.PI;
        // The ring is drawn at the real lock angle, so it stays honest at any field of view.
        float ring = (float) (ui.h / 2 * Math.tan(Math.toRadians(World.LOCK_CONE_DEG)) / Math.tan(Math.toRadians(fov) / 2));
        ui.circle(x, y, ring, 1, Ui.COBALT, .55f);

        // Left: shield outside, hull inside. Right: boost outside, barrel rolls inside. All fill from the bottom.
        float sh = me.st.shield > 0 ? V3.clamp(me.shield / me.st.shield, 0, 1) : 0, hl = V3.clamp(me.hull / me.st.hull, 0, 1);
        float r1 = ring + 8, r2 = ring + 14;
        ui.arc(x, y, r2, pi - ARC, pi + ARC, 2.6f, 0x24344C, .7f);
        if (sh > .01f) ui.arc(x, y, r2, pi - ARC, pi - ARC + 2 * ARC * sh, 2.6f, Ui.COBALT, 1);
        ui.arc(x, y, r1, pi - ARC, pi + ARC, 1.8f, 0x24344C, .7f);
        boolean low = hl < .3f;
        if (hl > .01f && !(low && ((int) (time * 5)) % 2 == 0)) ui.arc(x, y, r1, pi - ARC, pi - ARC + 2 * ARC * hl, 1.8f, low ? Ui.RED : Ui.INK, 1);
        ui.arc(x, y, r2, -ARC, ARC, 2.6f, 0x24344C, .7f);
        if (me.fuel > .01f) ui.arc(x, y, r2, ARC - 2 * ARC * me.fuel, ARC, 2.6f, Ui.AMBER, me.boosting || me.fuel > .15f ? 1 : .5f);
        int rolls = Math.max(1, me.st.evades);
        float gap = .07f, seg = (2 * ARC - gap * (rolls - 1)) / rolls;
        for (int i = 0; i < rolls; i++) {
            float a1 = ARC - i * (seg + gap);
            ui.arc(x, y, r1, a1 - seg, a1, 1.8f, i < me.evades ? Ui.INK : 0x24344C, i < me.evades ? 1 : .7f);
            if (i == me.evades) ui.arc(x, y, r1, a1 - seg * Math.min(1, me.evadeRegen / me.st.evadeRegen), a1, 1.8f, Ui.DIM, 1); // Recharging
        }
        float lx = (float) Math.cos(ARC) * (r2 + 4), ly = (float) Math.sin(ARC) * (r2 + 4) + 3;
            ui.text("SHIELD", x - lx, y + ly, 5, Ui.COBALT, .8f, 2); ui.text("HULL " + (int) Math.ceil(me.hull), x - lx, y + ly + 8, 5, low ? Ui.RED : Ui.DIM, .9f, 2);
            ui.text("BOOST", x + lx, y + ly, 5, Ui.AMBER, .8f, 0); ui.text("ROLL " + me.evades, x + lx, y + ly + 8, 5, Ui.DIM, .9f, 0);

        // Horizon bars either side: they tilt as you bank and slide as you climb or dive.
        float hx = scene.camUp.y, hy = scene.camRight.y, hl2 = (float) Math.sqrt(hx * hx + hy * hy);
        if (hl2 > .2f) {
            hx /= hl2; hy /= hl2;
            float off = V3.clamp(scene.camFwd.y * 150, -ring * .7f, ring * .7f), ox = x - hy * off, oy = y + hx * off;
            for (int side = -1; side <= 1; side += 2) {
                for (int d = 0; d < 3; d++) {
                    float a0 = (ring + 26 + d * 20) * side, a1 = (ring + 40 + d * 20) * side;
                    ui.line(ox + hx * a0, oy + hy * a0, ox + hx * a1, oy + hy * a1, 1.1f, Ui.COBALT, .7f);
                }
                float e = (ring + 82) * side;
                ui.line(ox + hx * e + hy * 5, oy + hy * e - hx * 5, ox + hx * e - hy * 5, oy + hy * e + hx * 5, 1.1f, Ui.COBALT, .7f);
            }
        }
        ui.line(x - 9, y, x - 3, y, 1.1f, Ui.INK, .9f); ui.line(x + 3, y, x + 9, y, 1.1f, Ui.INK, .9f);
        ui.line(x, y - 9, x, y - 3, 1.1f, Ui.INK, .9f); ui.line(x, y + 3, x, y + 9, 1.1f, Ui.INK, .9f);
        // Hit marker: four ticks snap in around the crosshair when a shot lands, red on a kill.
        if (hitMarkT > 0) {
            hitMarkT -= dt;
            boolean kill = killT > 2.05f;
            float a = Math.min(1, hitMarkT * 9), in = kill ? 7 : 5, out = kill ? 15 : 11;
            for (int i = 0; i < 4; i++) {
                float sx = (i & 1) == 0 ? 1 : -1, sy = (i & 2) == 0 ? 1 : -1;
                ui.line(x + sx * in, y + sy * in, x + sx * out, y + sy * out, kill ? 2 : 1.5f, kill ? Ui.RED : 0xFFFFFF, a);
            }
        }
    }

    /** At the left edge, clear of the ship and the reticle: what you just destroyed, and what it paid. */
    private void killBanner(float dt) {
        if (killT <= 0) return;
        killT -= dt;
        float x = 10, y = 126, a = Math.min(1, killT * 2.5f);
        String run = streak == 2 ? "DOUBLE KILL" : streak == 3 ? "TRIPLE KILL" : streak > 3 ? streak + " IN A ROW" : "", pay = "SHIELD AND MISSILES RESTORED";
        float bw = Math.max(Ui.textW(killText, 9), Ui.textW(pay, 5.5f)) + 24, bh = run.isEmpty() ? 34 : 46;
        ui.plate(x, y - 7, bw, bh, 7, 0x071226, .78f * a); ui.rect(x, y - 7, 2, bh - 7, Ui.AMBER, a);
        ui.text(killText, x + 11, y, 9, Ui.AMBER, a, 0);
        if (!run.isEmpty()) ui.text(run, x + 11, y + 14, 7, Ui.INK, a, 0);
        ui.text(pay, x + 11, y + (run.isEmpty() ? 14 : 27), 5.5f, Ui.INK, a * .9f, 0);
    }

    private void targets() {
        float W = ui.w, H = ui.h;
        for (Ship s : world.ships) {
            if (!s.alive || !s.active || s == me || s.cloaked()) continue;
            float[] p = scene.project(s.pos);
            if (p[2] < 1 || p[0] < -.1f || p[0] > 1.1f || p[1] < -.1f || p[1] > 1.1f) continue;
            float x = p[0] * W, y = p[1] * H, d = s.pos.dist(me.pos);
            boolean foe = s.team != me.team;
            if (s.id != me.target) {
                float r = Math.max(5, 420 / Math.max(50, d) * 5);
                bracket(x, y, r, !foe ? Ui.COBALT : s.ace ? Ui.AMBER : Ui.RED, .75f);
                if (!foe) ui.text(s.name, x, y + r + 3, 6.5f, Ui.COBALT, .9f, 1);
                else if (s.ace) ui.text(s.label(), x, y + r + 3, 6.5f, Ui.AMBER, .9f, 1);
            }
        }
        for (Body b : world.bodies) {
            if (!b.alive || !b.destructible()) continue;
            if (BODY_TARGET(b) == me.target) continue;
            float[] p = scene.project(b.pos);
            if (p[2] < 1 || p[0] < 0 || p[0] > 1 || p[1] < 0 || p[1] > 1) continue;
            float d = b.pos.dist(me.pos);
            float r = Math.max(6, b.radius * 340f / Math.max(60, d));
            bracket(p[0] * W, p[1] * H, r, b.team == me.team ? Ui.COBALT : Ui.AMBER, .8f);
            if (d < 900 || b.kind == World.B_GENERATOR) ui.text(b.name, p[0] * W, p[1] * H + r + 3, 6.5f, b.team == me.team ? Ui.COBALT : Ui.AMBER, .9f, 1);
            if (b.maxHp > 1) { ui.rect(p[0] * W - r, p[1] * H - r - 4, r * 2, 2, 0x24344C, 1); ui.rect(p[0] * W - r, p[1] * H - r - 4, r * 2 * b.hp / b.maxHp, 2, Ui.GREEN, 1); }
        }
        if (!world.targetAlive(me.target) || !me.alive) return;
        V3 tp = world.targetPos(me.target), tv = world.targetVel(me.target);
        float[] p = scene.project(tp);
        if (p[2] < 1) return;
        float x = p[0] * W, y = p[1] * H, d = tp.dist(me.pos);
        boolean locked = me.lockT >= 1;
        int c = Ui.RED;
        float r = 13;
        ui.circle(x, y, r, 1.2f, c, 1);
        if (me.lockT > 0) {
            // White brackets flash about four times a second while they close in, then hold steady on a full lock.
            boolean on = locked || ((int) (time * 7.5f)) % 2 == 0;
            float lr = 11 + (1 - me.lockT) * 30;
            if (on) { bracket(x, y, lr, 0xFFFFFF, 1); bracket(x, y, lr + .8f, 0xFFFFFF, 1); }
        }
        Ship ts = me.target >= World.BODY_ID ? null : world.ships.get(me.target);
        String name = ts == null ? world.bodies.get(me.target - World.BODY_ID).name : ts.label();
        ui.text(name, x + r + 5, y - r, 6.5f, ts != null && ts.ace ? Ui.AMBER : c, 1, 0);
        ui.text((int) d + "M", x + r + 5, y - r + 9, 6, c, 1, 0);
        if (ts != null) { // How much the target has left: shield over hull.
            float bx = x + r + 5, by = y - r + 19;
            ui.rect(bx, by, 30, 1.6f, 0x24344C, .9f); ui.rect(bx, by, 30 * V3.clamp(ts.shield / Math.max(1, ts.st.shield), 0, 1), 1.6f, Ui.COBALT, 1);
            ui.rect(bx, by + 3, 30, 1.6f, 0x24344C, .9f); ui.rect(bx, by + 3, 30 * V3.clamp(ts.hull / ts.st.hull, 0, 1), 1.6f, Ui.INK, 1);
        }
        // Lead marker: where to point so a bolt fired now meets the target.
        float sp = Data.GUN_SPEED[me.loadout.gun];
        float tti = d / sp;
        V3 lead = tp.plus(tv.minus(me.vel).times(tti * (me.loadout.has(Data.MOD_COMPUTER) ? 1.02f : 1)));
        float[] q = scene.project(lead);
        if (q[2] > 1) { float lx = q[0] * W, ly = q[1] * H; ui.box(lx - 6, ly - 6, 12, 12, 1.2f, Ui.AMBER, 1); }
    }
    private static int BODY_TARGET(Body b) { return World.BODY_ID + b.id; }

    private void bracket(float x, float y, float r, int c, float a) {
        float l = Math.max(3, r * .45f);
        ui.line(x - r, y - r, x - r + l, y - r, 1.1f, c, a); ui.line(x - r, y - r, x - r, y - r + l, 1.1f, c, a);
        ui.line(x + r, y - r, x + r - l, y - r, 1.1f, c, a); ui.line(x + r, y - r, x + r, y - r + l, 1.1f, c, a);
        ui.line(x - r, y + r, x - r + l, y + r, 1.1f, c, a); ui.line(x - r, y + r, x - r, y + r - l, 1.1f, c, a);
        ui.line(x + r, y + r, x + r - l, y + r, 1.1f, c, a); ui.line(x + r, y + r, x + r, y + r - l, 1.1f, c, a);
    }

    /** Red arrows at the edge of a ring point toward enemies that are off screen. */
    private void arrows() {
        float W = ui.w, H = ui.h, cx = W / 2, cy = H / 2, ringR = H * .36f;
        for (Ship s : world.ships) {
            if (!s.alive || !s.active || s.team == me.team || s.cloaked() || world.env.radarJam) continue;
            V3 rel = s.pos.minus(scene.camPos);
            float z = rel.dot(scene.camFwd), x = rel.dot(scene.camRight), y = rel.dot(scene.camUp);
            float[] p = scene.project(s.pos);
            if (p[2] > 1 && p[0] > .02f && p[0] < .98f && p[1] > .02f && p[1] < .98f) continue;
            float a = (float) Math.atan2(-y, x);
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
            float ax = cx + ca * ringR * W / H * .75f, ay = cy + sa * ringR;
            float nx = -sa, ny = ca;
            ui.quad(ax + ca * 9, ay + sa * 9, ax + nx * 5, ay + ny * 5, ax - nx * 5, ay - ny * 5, ax - nx * 5, ay - ny * 5, Ui.RED, .9f);
        }
    }

    private void awardPopup(float dt) {
        float W = ui.w;
        if (awardT > 0) {
            awardT -= dt;
            float a = Math.min(1, awardT * 2), bw = Math.max(170, Ui.textW(awardText, 9) + 30);
            ui.plate(W / 2 - bw / 2, 96, bw, 36, 8, 0x071226, .92f * a); ui.plateLine(W / 2 - bw / 2, 96, bw, 36, 8, 1, Ui.AMBER, a);
            ui.text("AWARD UNLOCKED", W / 2, 102, 7, Ui.AMBER, a, 1); ui.text(awardText, W / 2, 115, 9, Ui.INK, a, 1);
        }
    }

    /** Bottom center: the thing this mission is about, and how much of it is left. */
    private void objectiveBar() {
        if (world.mission == null) return;
        int obj = world.mission.objective;
        float hp = 0, max = 0; String label = null; int color = Ui.COBALT;
        for (Body b : world.bodies) {
            boolean counts = false;
            if (obj == Data.OBJ_DEFEND && b.kind == World.B_TRANSPORT) { counts = true; label = "CONVOY"; }
            else if (obj == Data.OBJ_DESTROY && (b.kind == World.B_GENERATOR || b.kind == World.B_FRIGATE)) { counts = true; label = "TARGETS"; color = Ui.AMBER; }
            else if (obj == Data.OBJ_CORE_RUN && b.kind == World.B_CORE) { counts = true; label = "CITADEL CORE"; color = Ui.AMBER; }
            if (counts) { max += b.maxHp; if (b.alive) hp += b.hp; }
        }
        if (max <= 0 || label == null) return;
        float W = ui.w, H = ui.h, bw = 132;
        if (view == 1) ui.plate(W / 2 - bw / 2 - 10, H - 42, bw + 20, 26, 6, 0x071226, .75f); // Over the dash, it needs a backing.
        ui.text(label, W / 2, H - 37, 8, color, 1, 1);
        ui.rect(W / 2 - bw / 2, H - 23, bw, 3, 0x24344C, .85f);
        ui.rect(W / 2 - bw / 2, H - 23, bw * hp / max, 3, color, 1);
    }

    /** Top-right square scope, seen from above with your nose pointing up. */
    private void radar() {
        float r = 33, cx = ui.w - 12 - r, cy = 10 + r;
        ui.rect(cx - r, cy - r, r * 2, r * 2, 0x061226, .55f);
        ui.box(cx - r, cy - r, r * 2, r * 2, 1, Ui.COBALT, .4f);
        for (int i = 0; i < 4; i++) { // Bright corners on a faint frame.
            float sx = (i & 1) == 0 ? -1 : 1, sy = (i & 2) == 0 ? -1 : 1;
            ui.line(cx + sx * r, cy + sy * r, cx + sx * (r - 7), cy + sy * r, 1.4f, Ui.COBALT, 1); ui.line(cx + sx * r, cy + sy * r, cx + sx * r, cy + sy * (r - 7), 1.4f, Ui.COBALT, 1);
        }
        ui.circle(cx, cy, r * .5f, .8f, Ui.COBALT, .22f);
        if (world.env.radarJam) {
            java.util.Random n = new java.util.Random((long) (time * 8));
            for (int i = 0; i < 24; i++) ui.rect(cx + (n.nextFloat() * 2 - 1) * (r - 3), cy + (n.nextFloat() * 2 - 1) * (r - 3), 1.6f, 1.6f, Ui.DIM, .7f);
            ui.text("JAMMED", cx, cy - 3, 6, Ui.AMBER, 1, 1);
            return;
        }
        float scale = r / 1400f;
        V3 f = me.rot.forward();
        float fl = (float) Math.sqrt(f.x * f.x + f.z * f.z);
        float fx = fl > .01f ? f.x / fl : 0, fz = fl > .01f ? f.z / fl : -1;
        float rx = -fz, rz = fx;
        ui.quad(cx, cy - 4, cx + 3, cy + 3, cx, cy + 1.5f, cx - 3, cy + 3, 0xFFFFFF, 1);
        for (Ship s : world.ships) {
            if (!s.alive || !s.active || s == me || (s.cloaked() && s.team != me.team)) continue;
            blip(cx, cy, r, scale, s.pos, fx, fz, rx, rz, s.team == me.team ? 0x9FC4FF : Ui.RED, 2.2f);
        }
        for (Body b : world.bodies) if (b.alive && b.destructible()) blip(cx, cy, r, scale, b.pos, fx, fz, rx, rz, b.team == me.team ? Ui.GREEN : Ui.AMBER, 2.8f);
        if (world.cfg.mode == World.MODE_CTF) for (int i = 0; i < 2; i++) blip(cx, cy, r, scale, world.flagPos[i], fx, fz, rx, rz, i == me.team ? 0xA0C8FF : 0xFFFFFF, 3f);
    }
    private void blip(float cx, float cy, float r, float scale, V3 p, float fx, float fz, float rx, float rz, int c, float size) {
        float dx = p.x - me.pos.x, dz = p.z - me.pos.z;
        float along = dx * fx + dz * fz, side = dx * rx + dz * rz;
        float x = side * scale, y = -along * scale, d = (float) Math.sqrt(x * x + y * y);
        x = V3.clamp(x, -(r - 3), r - 3); y = V3.clamp(y, -(r - 3), r - 3);
        ui.rect(cx + x - size / 2, cy + y - size / 2, size, size, c, 1);
    }

    private void gaugeAndButtons() {
        float W = ui.w, H = ui.h;
        // Throttle: a ladder of thin segments. The top one is boost.
        float gx = W - 44, gy = GAUGE_Y, gw = 26, gh = GAUGE_H;
        int steps = 11;
        float ph = gh / steps;
        for (int k = 0; k < steps; k++) {
            float py = gy + gh - (k + 1) * ph;
            boolean top = k == steps - 1, lit = top ? me.boosting : (k + .5f) / (steps - 1) <= me.throttle + .02f;
            ui.rect(gx + 6, py + 2.5f, gw - 12, ph - 5, top ? Ui.AMBER : lit ? Ui.COBALT : 0x2C3F5C, lit ? .95f : top ? .35f : .6f);
        }
        float ty = gy + gh - (gh - ph) * throttleSet;
        ui.quad(gx - 5, ty - 4, gx + 2, ty, gx - 5, ty + 4, gx - 5, ty + 4, Ui.INK, 1);
        ui.text("" + (int) me.speed, gx + gw / 2, gy + gh + 4, 7, Ui.INK, .9f, 1);
        boolean tiltMode = control == CTRL_TILT && plat.tilt() != null;
        roundButton(W - 74, H - 70, 50, "GUN", Ui.GREEN, (me.in.buttons & World.BTN_FIRE) != 0, null, -1);
        boolean canFire = me.loadout.secondary == Data.SEC_TORPEDO ? me.ammo > 0 : me.lockT >= 1 && me.ammo > 0;
        // The missile button lights up white while a lock is held, like the original.
        roundButton(tiltMode ? 62 : W - 170, tiltMode ? H - 62 : H - 48, tiltMode ? 46 : 35, me.loadout.secondary == Data.SEC_TORPEDO ? "TORP" : "MSL", canFire ? 0xFFFFFF : Ui.DIM, canFire || (me.in.buttons & World.BTN_MISSILE) != 0, "" + me.ammo, -1);
        // The rings on ROLL and BOOST show how far they have recharged.
        boolean canRoll = me.evades > 0 && me.evadeCd <= 0;
        roundButton(W - 158, H - 134, 30, "ROLL", canRoll ? Ui.INK : Ui.DIM, (me.in.buttons & World.BTN_EVADE) != 0, "" + me.evades, me.evades >= me.st.evades ? 1 : me.evadeRegen / me.st.evadeRegen);
        roundButton(W - 98, H - 150, 28, "BOOST", me.boosting || me.fuel > .15f ? Ui.AMBER : Ui.DIM, me.boosting, null, me.fuel);
        if (me.st.cloak) roundButton(W - 228, H - 104, 25, "CLOAK", me.cloakCd <= 0 ? Ui.COBALT : Ui.DIM, me.cloaked(), null, -1);
        if (me.st.batteries > 0) roundButton(W - 228, H - 158, 25, "CELL", Ui.COBALT, false, "" + me.batteries, -1);
        if (hudButton("II", W - 112, 10, 24, 24)) screen = Screen.PAUSE;
        if (hudButton(VIEW_SHORT[view], 8, 10, 54, 22)) { view = (view + 1) % 3; save(); }
        if (tiltMode) {
            if (hudButton("CENTER", 66, 10, 54, 22)) plat.recenterTilt();
        } else {
            // The stick: a ring the size of its travel, and a knob under the thumb.
            float R = stickTravel(), bx = stickId >= 0 ? stickCX : R + 36, by = stickId >= 0 ? stickCY : H - R - 36;
            float dx = stickId >= 0 ? V3.clamp(stickX - stickCX, -R, R) : 0, dy = stickId >= 0 ? V3.clamp(stickY - stickCY, -R, R) : 0;
            ui.circle(bx, by, R, 1, Ui.INK, stickId >= 0 ? .45f : .22f);
            ui.line(bx - 5, by, bx + 5, by, 1, Ui.INK, .25f); ui.line(bx, by - 5, bx, by + 5, 1, Ui.INK, .25f);
            ui.disc(bx + dx, by + dy, 15, Ui.INK, stickId >= 0 ? .28f : .12f); ui.circle(bx + dx, by + dy, 15, 1.1f, Ui.INK, stickId >= 0 ? .9f : .35f);
        }
    }
    private boolean hudButton(String label, float x, float y, float w, float h) {
        ui.rect(x, y, w, h, 0x0A1830, .55f); ui.rect(x, y + h - 1, w, 1, Ui.COBALT, .85f);
        ui.text(label, x + w / 2, y + h / 2 - 3.2f, 6.5f, Ui.INK, 1, 1);
        return tappedIn(x, y, w, h);
    }
    /**
     * Round flight button: a thin ring that fills when pressed. charge from 0 to 1 draws a recharge arc inside
     * it; below zero draws none. The laser and missile buttons carry icons, like the original.
     */
    private void roundButton(float x, float y, float r, String label, int c, boolean pressed, String sub, float charge) {
        boolean lit = pressed && c == 0xFFFFFF; // The missile button with a lock held: bright, but still a ring.
        ui.disc(x, y, r, pressed ? c : 0x040C1C, pressed ? (lit ? .2f : .32f) : .28f);
        ui.circle(x, y, r, lit ? 2.6f : 1.1f, c, lit ? 1 : .85f);
        if (lit) ui.circle(x, y, r + 4 + 3 * (float) Math.sin(time * 9), 1, c, .45f);
        if (charge >= 0) ui.arc(x, y, r - 3.5f, -1.5708f, -1.5708f + 6.2832f * V3.clamp(charge, 0, 1), 2, c, .9f);
        int ink = lit ? 0xFFFFFF : Ui.INK;
        if (label.equals("GUN")) {
            for (int i = 0; i < 8; i++) {
                float a = i * .7854f + .3927f, l0 = r * .16f, l1 = r * (i % 2 == 0 ? .5f : .34f);
                ui.line(x + (float) Math.cos(a) * l0, y + (float) Math.sin(a) * l0, x + (float) Math.cos(a) * l1, y + (float) Math.sin(a) * l1, 1.2f, ink, .95f);
            }
            ui.disc(x, y, r * .09f, ink, 1);
            return;
        }
        if (label.equals("MSL") || label.equals("TORP")) {
            // A rocket pointing up and to the right, with the count beside it.
            float d = .7071f, L = r * .95f, wd = r * (label.equals("TORP") ? .2f : .14f), cx = x + r * .12f, cy = y - r * .12f;
            float tx = cx - d * L * .5f, ty = cy + d * L * .5f, nx = cx + d * L * .22f, ny = cy - d * L * .22f;
            ui.quad(tx - d * wd, ty - d * wd, nx - d * wd, ny - d * wd, nx + d * wd, ny + d * wd, tx + d * wd, ty + d * wd, ink, .95f);
            ui.quad(nx - d * wd, ny - d * wd, cx + d * L * .5f, cy - d * L * .5f, cx + d * L * .5f, cy - d * L * .5f, nx + d * wd, ny + d * wd, ink, .95f);
            ui.quad(tx - d * wd, ty - d * wd, tx - d * wd * 3 + d * wd, ty - d * wd * 3 - d * wd, tx + d * L * .22f - d * wd, ty - d * L * .22f - d * wd, tx - d * wd, ty - d * wd, ink, .95f);
            ui.quad(tx + d * wd, ty + d * wd, tx + d * wd * 3 + d * wd, ty + d * wd * 3 - d * wd, tx + d * L * .22f + d * wd, ty - d * L * .22f + d * wd, tx + d * wd, ty + d * wd, ink, .95f);
            float size = r > 40 ? 11 : 8;
            if (sub != null) ui.text(sub, x - r * .4f, y + r * .3f, size, c == Ui.DIM ? Ui.DIM : ink, 1, 1);
            return;
        }
        float size = r > 40 ? 11 : r > 30 ? 8 : 6;
        ui.text(label, x, sub != null ? y - size * 1.2f : y - size / 2, size, ink, .95f, 1);
        if (sub != null) ui.text(sub, x, y + size * .25f, size, c == Ui.DIM ? Ui.DIM : ink, 1, 1);
    }

    private float commDur;

    /** Radio strip across the top: the commander's portrait and her words typed out, as in the original. */
    private void comms(float dt) {
        commT -= dt;
        if (commT <= 0 && !commQueue.isEmpty()) { commNow = commQueue.remove(0); commDur = 3.5f + commNow.length() * .05f; commT = commDur; synth.play(Synth.S_RADIO, .5f); }
        if (commT <= 0 || commNow.isEmpty()) return;
        float x = 126, y = 8, w = ui.w - x - 122, h = 42, a = Math.min(1, commT * 2);
        ui.rect(x, y, w, h, 0x061226, .72f * a); ui.rect(x, y + h - 1, w, 1, Ui.COBALT, .8f * a);
        // Portrait: a pilot in a helmet, drawn from a few shapes.
        float px = x + 3, py = y + 3, ps = h - 6, mx = px + ps / 2;
        ui.rect(px, py, ps, ps, 0x10305E, a); ui.box(px, py, ps, ps, 1, Ui.COBALT, a);
        ui.quad(mx - 13, py + ps, mx - 8, py + ps - 10, mx + 8, py + ps - 10, mx + 13, py + ps, 0x2A4F8A, a);
        ui.disc(mx, py + 15, 8.5f, 0xE8C9A8, a);
        ui.arc(mx, py + 14, 10, 3.3f, 6.12f, 4, Ui.INK, a);
        ui.rect(mx - 6, py + 13, 12, 2.2f, 0x10305E, a);
        ui.line(mx + 6, py + 19, mx + 2, py + 22, 1, Ui.INK, a); // Headset mic
        String who = "CMDR VARGA", body = commNow;
        int colon = commNow.indexOf(": ");
        if (colon > 0 && colon < 14) { who = commNow.substring(0, colon); body = commNow.substring(colon + 2); if (who.equals("VARGA")) who = "CMDR VARGA"; }
        int shown = Math.min(body.length(), (int) ((commDur - commT) * 45));
        ui.text(who, x + ps + 10, y + 4, 6, Ui.AMBER, a, 0);
        ui.wrapped(body.substring(0, shown), x + ps + 10, y + 14, w - ps - 34, 7, Ui.INK, a);
        if (!commQueue.isEmpty() && ((int) (time * 3)) % 2 == 0) ui.text(">>>", x + w - 6, y + h - 11, 7, Ui.INK, a, 2);
    }

    private void topInfo(float dt) {
        float W = ui.w;
        World w = world;
        String line;
        if (w.cfg.mode == World.MODE_TDM) line = "BLUE " + w.score[0] + "   RED " + w.score[1] + "   " + clock(w.timeLeft);
        else if (w.cfg.mode == World.MODE_CTF) line = "BLUE " + w.score[0] + "/3   RED " + w.score[1] + "/3   " + clock(w.timeLeft);
        else if (w.cfg.mode == World.MODE_SURVIVAL) line = "WAVE " + w.wave + "   KILLS " + w.score[0];
        else {
            line = w.objectiveText.toUpperCase(java.util.Locale.ROOT);
            if (w.escapeT >= 0) line = "ESCAPE " + (int) Math.ceil(w.escapeT) + "S   " + (int) Math.max(0, 1000 - me.pos.len()) + "M";
        }
        ui.text(line, W / 2, 56, 6.5f, w.escapeT >= 0 ? Ui.RED : Ui.INK, .9f, 1);
        if (statusT > 0) { statusT -= dt; ui.text(statusLine, W / 2, 70, 9, Ui.AMBER, Math.min(1, statusT), 1); }
        for (int i = feed.size() - 1; i >= 0; i--) { feedT.set(i, feedT.get(i) - dt); if (feedT.get(i) <= 0) { feed.remove(i); feedT.remove(i); } }
        for (int i = 0; i < feed.size(); i++) {
            String[] f = feed.get(i);
            ui.text(f[0] + " > " + f[1], 10, 44 + i * 10, 6.5f, f[0].equals(me.name) ? Ui.GREEN : Ui.DIM, 1, 0);
        }
    }
    private static String clock(float t) { int s = Math.max(0, (int) t); return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60; }

    private void deadOverlay() {
        float W = ui.w, H = ui.h;
        ui.rect(0, 0, W, H, 0x180000, .35f);
        ui.text("SHIP DESTROYED", W / 2, H * .38f, 16, Ui.RED, 1, 1);
        if (me.lives != 0 && me.respawnT > 0) ui.text("BACK IN " + (int) Math.ceil(me.respawnT), W / 2, H * .38f + 26, 10, Ui.INK, 1, 1);
    }

    private void pauseMenu() {
        float W = ui.w, H = ui.h;
        ui.rect(0, 0, W, H, 0x020814, .72f);
        ui.text("PAUSED", W / 2, 50, 20, Ui.INK, 1, 1);
        if (host != null || client != null) ui.text("THE MATCH KEEPS RUNNING", W / 2, 76, 7, Ui.AMBER, 1, 1);
        float bw = 210, x = W / 2 - bw / 2, y = 96;
        if (button("RESUME", x, y, bw, 44, Ui.AMBER, true)) screen = Screen.PLAY; y += 50;
        fov = slider("FOV", Math.round(fov) + " DEG", fov, FOV_MIN, FOV_MAX, x, ui.h - 62, bw, 44);
        String c = control == CTRL_TILT && plat.tilt() != null ? "SWITCH TO TOUCH STICK" : "SWITCH TO GYRO TILT";
        if (plat.tilt() != null && button(c, x, y, bw, 38, Ui.COBALT, false)) { control = 1 - control; plat.recenterTilt(); save(); } y += 44;
        float half = 230;
        invertRow(true, W / 2 - half - 4, y, half, 34); invertRow(false, W / 2 + 4, y, half, 34); y += 42;
        if (button("QUIT MATCH", x, y, bw, 38, Ui.RED, false)) { endToMenu(""); }
    }

    private void endToMenu(String msg) {
        synth.engineLevel = 0; synth.intensity = 0;
        boolean net = host != null || client != null;
        closeNet();
        if (net) plat.p2pStop();
        world = null; me = null; joinError = msg;
        screen = net ? Screen.LOCAL : Screen.TITLE;
        scene.loadEnv(titleEnv, null);
    }

    // ---- End of match ----------------------------------------------------------------------
    private float resultT; private String newPaint = "";
    private void endMatch() {
        screen = Screen.RESULT; resultT = 0; newPaint = "";
        save(); // Keeps the kill count.
        synth.engineLevel = 0;
        boolean teamWon = (world.state == World.TEAM0_WON) == (me.team == 0);
        resultWon = teamWon;
        if (world.cfg.mode == World.MODE_SURVIVAL) resultWon = false;
        if (world.mission != null && resultWon) {
            int m = 1;
            if (me.deaths == 0) m = 2;
            if (me.deaths == 0 && me.hull > me.st.hull * .5f && difficulty > 0) m = 3;
            resultMedal = m;
            int before = Data.medalPoints(medals);
            medals[missionIdx] = Math.max(medals[missionIdx], m);
            int after = Data.medalPoints(medals);
            for (Data.PaintJob p : Data.PAINTS) if (p.points > before && p.points <= after) newPaint = p.name;
            if (missionIdx >= Data.FIRST_MISSION) unlock(6, "FIRST MISSION COMPLETE");
            boolean all = true;
            for (int i = Data.FIRST_MISSION; i < medals.length; i++) if (medals[i] == 0) all = false;
            if (all) unlock(7, "CAMPAIGN COMPLETE");
            save();
        } else resultMedal = 0;
    }

    private void frameResult(float dt) {
        resultT += dt;
        if (host != null) host.update(dt);
        if (client != null) {
            client.update(dt, idleInput);
            if (client.hostLeft) { endToMenu("The host left the game."); return; }
            if (client.world == null) { world = null; me = null; screen = Screen.LOBBY; return; }
            if (client.world != world) { beginMatch(client.world, client.world.ships.get(client.myShip)); return; }
        }
        scene.stepParticles(dt);
        // Keep the battle moving behind the score sheet.
        if (client == null) { acc += dt; int n = 0; while (acc >= World.DT && n++ < 6) { rememberShips(); world.step(); acc -= World.DT; } if (n > 6) acc = 0; }
        scene.consumeEvents(world, me.id);
        blendIn(client == null);
        V3 orbit = me.pos.plus(new V3((float) Math.sin(time * .25f) * 70, 26, (float) Math.cos(time * .25f) * 70));
        scene.lookAt(orbit, me.pos);
        scene.drawBackdrop(world.env);
        scene.drawWorld(world);
        scene.drawEffects(world, null);
        blendOut();
        ui.begin();
        float W = ui.w, H = ui.h;
        ui.rect(0, 0, W, H, 0x020814, Math.min(.55f, resultT));
        boolean survival = world.cfg.mode == World.MODE_SURVIVAL;
        String head = survival ? "WAVE " + world.wave : resultWon ? (world.mission != null ? "MISSION COMPLETE" : "VICTORY") : (world.mission != null ? "MISSION FAILED" : "DEFEAT");
        ui.text(head, W / 2, 30, 24, resultWon || survival ? Ui.GREEN : Ui.RED, 1, 1);
        awardPopup(dt);
        float y = 72;
        if (resultMedal > 0) {
            String[] names = {"", "BRONZE", "SILVER", "GOLD"};
            ui.disc(W / 2 - 54, y + 7, 7, medalColor(resultMedal), 1);
            ui.text(names[resultMedal] + " MEDAL", W / 2 + 8, y + 2, 10, medalColor(resultMedal), 1, 1);
            y += 24;
            if (!newPaint.isEmpty()) { ui.text("NEW PAINT: " + newPaint + ". FIT IT IN THE HANGAR.", W / 2, y - 2, 7, Ui.AMBER, 1, 1); y += 16; }
        }
        ArrayList<Ship> list = new ArrayList<>();
        for (Ship s : world.ships) if (s.active && !s.name.startsWith("HOLLOW")) list.add(s);
        java.util.Collections.sort(list, new java.util.Comparator<Ship>() {
            @Override public int compare(Ship a, Ship b) { return b.kills - a.kills; }
        });
        float tx = W / 2 - 130;
        ui.text("PILOT", tx, y, 7, Ui.DIM, 1, 0); ui.text("KILLS", tx + 170, y, 7, Ui.DIM, 1, 0); ui.text("LOST", tx + 225, y, 7, Ui.DIM, 1, 0);
        y += 13;
        int shown = 0;
        for (Ship s : list) {
            if (y > H - 70 || shown++ > 9) break;
            int c = s == me ? Ui.AMBER : s.team == 0 ? 0xA0C8FF : 0xFF9A90;
            ui.text(s.name, tx, y, 8, c, 1, 0);
            ui.text("" + s.kills, tx + 170, y, 8, c, 1, 0);
            ui.text("" + s.deaths, tx + 225, y, 8, c, 1, 0);
            y += 13;
        }
        float by = H - 56, bw = 170;
        if (world.mission != null) {
            if (button(resultWon && missionIdx + 1 < Data.MISSIONS.length ? "NEXT MISSION" : "RETRY", W / 2 + 6, by, bw, 42, Ui.AMBER, true)) {
                if (resultWon && missionIdx + 1 < Data.MISSIONS.length) missionIdx++;
                screen = Screen.BRIEFING; scene.loadEnv(titleEnv, null); world = null; me = null;
                ui.end(); return;
            }
            if (button("MENU", W / 2 - bw - 6, by, bw, 42, Ui.COBALT, false)) { screen = Screen.CAMPAIGN; scene.loadEnv(titleEnv, null); world = null; me = null; ui.end(); return; }
        } else if (host != null) {
            if (button("BACK TO LOBBY", W / 2 - bw / 2, by, bw, 42, Ui.AMBER, true)) { host.backToLobby(); world = null; me = null; screen = Screen.LOBBY; scene.loadEnv(titleEnv, null); ui.end(); return; }
        } else if (client != null) {
            ui.text("WAITING FOR THE HOST", W / 2, by + 14, 9, Ui.AMBER, 1, 1);
        } else if (button("CONTINUE", W / 2 - bw / 2, by, bw, 42, Ui.AMBER, true)) { screen = Screen.SKIRMISH; scene.loadEnv(titleEnv, null); world = null; me = null; ui.end(); return; }
        ui.end();
    }

    /** Called when the app goes to the background. */
    public void onPause() { save(); synth.engineLevel = 0; if (screen == Screen.PLAY && host == null && client == null) screen = Screen.PAUSE; }

    // ---- Test hooks ------------------------------------------------------------------------
    public World debugWorld() { return world; }
    public Ship debugMe() { return me; }
    public String debugScreen() { return screen.name(); }
    public void debugMission(int m) { missionIdx = m; screen = Screen.BRIEFING; }
    public void debugSkipIntro() { introT = 0; }
    public int debugShape = -1, debugTeam = 0;
    public float[] debugDrawn;
    public boolean debugNoHud;
    public void debugKill() { killT = 2.4f; killText = "ACE BANE DESTROYED"; streak = 2; hitMarkT = .35f; }
    public float debugThrottle = -1; // 0 to 1 holds the throttle there; 2 also boosts.
    public void debugSettings() { screen = Screen.SETTINGS; }
    public void debugMedals(int m) { java.util.Arrays.fill(medals, m); medals[0] = 0; }
    public void debugPaint(int p) { for (Loadout l : hangar) l.paint = p; }
    public void debugHangar(float t) { screen = Screen.HANGAR; time = t; }
    public void debugAward() { awards = 0; unlock(0, "5 ENEMIES DESTROYED"); }
    public void debugShip(int ship) { currentShip = ship; }
    public void debugView(boolean inside, float degrees) { view = inside ? 1 : 2; fov = degrees; }
}
