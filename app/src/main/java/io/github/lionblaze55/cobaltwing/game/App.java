package io.github.lionblaze55.cobaltwing.game;

import static android.opengl.GLES30.glViewport;

import io.github.lionblaze55.cobaltwing.core.Config;
import io.github.lionblaze55.cobaltwing.core.Env;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.MatchSetup;
import io.github.lionblaze55.cobaltwing.core.Mission;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.Secondary;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.ShipClass;
import io.github.lionblaze55.cobaltwing.core.Slot;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.game.Touches.Touch;
import io.github.lionblaze55.cobaltwing.net.Client;
import io.github.lionblaze55.cobaltwing.net.Discovery;
import io.github.lionblaze55.cobaltwing.net.Host;
import io.github.lionblaze55.cobaltwing.render.Camera;
import io.github.lionblaze55.cobaltwing.render.Scene;
import io.github.lionblaze55.cobaltwing.render.Ui;
import java.io.IOException;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;

/** The game: which screen is up, the frame loop, and starting and ending matches. Runs entirely on the GL thread. */
public final class App extends Part {
    final ArrayList<Part> parts = new ArrayList<>();
    final Touches fingers = new Touches(touches);
    final Smoother smoother = new Smoother();
    final Menus menus = new Menus(this);
    final MissionMap map = new MissionMap(this);
    final Hangar hangarScreen = new Hangar(this);
    final Settings settings = new Settings(this);
    final Question question = new Question(this);
    final Loadouts loadouts = new Loadouts(this);
    final Picker picker = new Picker(this);
    final SetupScreen setupScreen = new SetupScreen(this);
    final Multiplayer net = new Multiplayer(this);
    final Controls controls = new Controls(this);
    final Sounds sounds = new Sounds(this);
    final Hud hud = new Hud(this);
    final KillCam cams = new KillCam(this);
    final EndScreen end = new EndScreen(this);

    /** The match everything else looks at, or nulls when there is none. */
    void match(World w, Ship m) {
        world = w;
        me = m;
        for (Part p : parts) {
            p.world = w;
            p.me = m;
        }
    }

    public void touchEvent(int kind, int id, float px, float py) {
        fingers.touchEvent(kind, id, px, py);
    }

    private volatile boolean backPressed;

    public void back() {
        backPressed = true;
    }

    /** True when the back button should leave the game. */
    public boolean atTitle() {
        return screen == Screen.TITLE && !settings.updatePopupOpen();
    }

    enum Screen {
        TITLE,
        CAMPAIGN,
        BRIEFING,
        HANGAR,
        SETTINGS,
        HOWTO,
        DAILY,
        SKIRMISH,
        LOCAL,
        JOIN,
        LOBBY,
        PLAY,
        PAUSE,
        RESULT
    }

    Screen screen = Screen.TITLE;
    private int pxW = 1, pxH = 1;
    float time, acc;
    int missionIdx;

    public App(Platform p) {
        super(p);
        prefs.read(plat.loadSave());
        settings.applyAudio();
        plat.setMaxRefresh(prefs.maxRefresh);
    }

    public void surfaceCreated() {
        ui = new Ui();
        scene = new Scene();
        for (Part p : parts) {
            p.ui = ui;
            p.scene = scene;
        }
        // A new GL context means every mesh is gone; rebuild the current arena if a match is on.
        if (world != null) {
            scene.loadEnv(world.mission != null ? world.mission.env : world.cfg.env, world);
        } else {
            scene.loadEnv(menus.titleEnv, null);
        }
    }

    public void surfaceChanged(int w, int h) {
        pxW = w;
        pxH = h;
        ui.size(w, h);
        scene.camera.setProjection(w, h);
        glViewport(0, 0, w, h);
    }

    public void frame(float dt) {
        dt = Math.min(dt, .1f);
        time += dt;
        fingers.pump(ui.w / Math.max(1, pxW), ui.h / Math.max(1, pxH));
        // A finger that was already down when this screen opened belongs to the last one: letting go of it here is not
        // a tap.
        if (screen != touchScreen) {
            touchScreen = screen;
            question.open = false;
            for (Touch t : touches) {
                if (!t.fresh) {
                    t.taken = true;
                }
            }
        }
        boolean back = backPressed;
        backPressed = false;
        // Menus keep a fixed framing, so the FOV only changes the view in flight.
        scene.camera.setFov(screen == Screen.PLAY || screen == Screen.PAUSE ? prefs.fov : Camera.DEFAULT_FOV);
        switch (screen) {
            case PLAY, PAUSE -> frameGame(dt, back);
            case RESULT -> end.frameResult(dt, back);
            default -> frameMenu(dt, back);
        }
        sounds.updateMusic();
        boolean fly = screen == Screen.PLAY;
        if (fly != wasFlying) {
            wasFlying = fly;
            plat.flying(fly);
        }
    }

    private boolean wasFlying;
    private Screen touchScreen = Screen.TITLE;

    private void frameMenu(float dt, boolean back) {
        if (screen == Screen.HANGAR) {
            net.tendLobby(dt); // The lobby stays connected while a player is fitting a ship.
            if (screen == Screen.PLAY) {
                return;
            }
        }
        menus.menuBackdrop(dt);
        Quat spin = Quat.axis(0, 1, 0, time * .35f)
                .mul(Quat.axis(1, 0, 0, -.12f))
                .mul(Quat.axis(0, 0, 1, (float) Math.sin(time * .5f) * .2f));
        menus.previewRot.set(spin);
        // In the hangar, shift the model to the left panel by moving the camera.
        if (screen == Screen.HANGAR) {
            V3 target = new V3(8.8f, -1.9f, 0);
            scene.camera.lookAt(new V3(8.8f, 6.2f, 23), target);
            scene.drawShipPreview(
                    debugShape >= 0 ? debugShape : ShipClass.ALL[prefs.currentShip].shape,
                    debugTeam,
                    hangarScreen.paint,
                    menus.previewRot);
        } else if (screen == Screen.TITLE) {
            scene.camera.lookAt(new V3(-6.2f, 7.5f, 24), new V3(-3.6f, 1.9f, 0));
            scene.drawShipPreview(
                    ShipClass.ALL[prefs.currentShip].shape,
                    0,
                    prefs.hangar[prefs.currentShip].paint,
                    Quat.axis(0, 1, 0, .9f).mul(Quat.axis(0, 0, 1, (float) Math.sin(time * .6f) * .18f - .25f)));
        }
        ui.begin();
        // The planet behind the menus is bright. Dim it under anything that has to be read.
        if (screen == Screen.HANGAR) {
            ui.gradH(ui.w * .42f, 0, ui.w * .58f, ui.h, Ui.SHADE, 0, .8f);
        } else if (screen != Screen.TITLE && screen != Screen.CAMPAIGN) {
            ui.rect(0, 0, ui.w, ui.h, Ui.SHADE, .55f);
        }
        if (screen == Screen.TITLE) {
            settings.askName();
            settings.autoCheck();
        }
        boolean asking = question.open,
                popup = asking || (screen == Screen.TITLE || screen == Screen.SETTINGS) && settings.popupOpen(),
                popupBack = popup && back;
        ArrayList<Touch> held = new ArrayList<>();
        // The screen behind the popup gets no input.
        if (popup) {
            held.addAll(touches);
            touches.clear();
            back = false;
        }
        switch (screen) {
            case TITLE -> menus.title();
            case CAMPAIGN -> map.campaign(back);
            case BRIEFING -> menus.briefing(back);
            case HANGAR -> hangarScreen.hangar(back);
            case SETTINGS -> settings.settings(back);
            case HOWTO -> menus.howTo(back);
            case SKIRMISH -> setupScreen.botBattle(back);
            case DAILY -> menus.daily(back);
            case LOCAL -> net.local(back);
            case JOIN -> net.join(dt, back);
            case LOBBY -> net.lobby(dt, back);
            default -> {}
        }
        if (popup) {
            touches.addAll(held);
            if (asking) {
                question.draw(popupBack);
            } else {
                settings.popup(popupBack);
            }
        }
        ui.end();
    }

    public long debugDay = -1, debugSeed = -1; // Today, and the dice of a Bot Battle, unless they are below 0.

    /** Starts the same solo game over. */
    private void restart() {
        if (menus.inDaily) {
            menus.startDaily();
        } else if (world.mission != null) {
            startMission(missionIdx);
        } else {
            startSkirmish();
        }
    }

    void startMission(int m) {
        Config c = new Config();
        c.mode = World.MODE_CAMPAIGN;
        c.mission = m;
        c.difficulty = prefs.difficulty;
        c.seed = 1000 + m;
        Loadout l = Loadout.decode(prefs.hangar[prefs.currentShip].encode());
        if (m == Mission.DOGFIGHTING && Secondary.ALL[l.secondary].lock == 0) {
            l.secondary = Secondary.MISSILE; // This one teaches how to lock on.
        }
        c.roster.add(new Slot(prefs.callsign, 0, l, false));
        World w = new World(c, true);
        Ship p = w.ships.get(0);
        p.lives = w.mission.objective == Mission.FREE ? -1 : prefs.difficulty == 0 ? 3 : prefs.difficulty == 1 ? 2 : 1;
        beginMatch(w, p);
    }

    void startSkirmish() {
        World w = new World(
                setupScreen.botBattle().config(debugSeed >= 0 ? debugSeed : System.nanoTime() & 0xffff), true);
        beginMatch(w, w.ships.get(0));
    }

    void beginMatch(World w, Ship m) {
        match(w, m);
        acc = 0;
        screen = Screen.PLAY;
        menus.inDaily = false;
        settings.pauseSettings = false;
        for (Part p : parts) {
            p.begin();
        }
        m.in.pick = 0;
        m.in.pickWave = 0;
        scene.loadEnv(w.mission != null ? w.mission.env : w.cfg.env, w);
        scene.camera.snap(m);
        plat.recenterTilt();
    }

    void pause() {
        screen = Screen.PAUSE;
        // Reaching for the pause button is not firing.
        me.charge = 0;
    }

    private void frameGame(float dt, boolean back) {
        boolean paused = screen == Screen.PAUSE;
        if (!paused) {
            settings.pauseSettings = false;
        }
        // The settings screen handles going back itself.
        boolean inSettings = paused && settings.pauseSettings;
        if (back && !inSettings) {
            if (paused) {
                resume();
            } else {
                pause();
            }
            paused = screen == Screen.PAUSE;
        }
        if (cams.introT > 0 && !paused) {
            cams.introFrame(dt);
            return;
        }
        boolean networked = shared();
        if (!paused || networked) {
            if (!paused) {
                controls.readControls(dt);
            } else {
                me.in.pitch = 0;
                me.in.roll = 0;
                me.in.buttons = 0;
            }
            if (!net.tendMatch(dt, me.in)) {
                return;
            }
            // The kill cam slows a solo game down. Networked games keep their pace.
            float sim = dt * (networked || paused ? 1 : cams.camT > 0 || cams.finishT >= 0 ? .3f : 1);
            acc += sim;
            int steps = 0;
            while (acc >= World.DT && steps < 6) {
                smoother.rememberShips(world);
                if (net.client != null) {
                    net.client.smooth(World.DT);
                }
                world.step();
                cams.replay.record(world);
                acc -= World.DT;
                steps++;
            }
            if (steps == 6) {
                acc = 0;
            }
            scene.particles.step(sim);
            scene.particles.emitTrails(world, sim);
        }
        scene.consumeEvents(world, me.id);
        sounds.reactToEvents();
        // Nothing moves, so nothing should be heard moving, and no message should run out unread.
        boolean still = paused && !networked;
        if (still) {
            synth.engineLevel = 0;
            synth.engineBoost = 0;
        } else {
            sounds.updateAudio(dt);
        }
        if (world.state != World.RUNNING && (screen == Screen.PLAY || networked)) {
            if (cams.finishT < 0) { // The last blow is worth a look before the score sheet.
                boolean big = cams.camBig && time - cams.lastKillAt < .5f;
                cams.finishT = !prefs.killCam ? 0 : big ? 3.2f : 1.5f;
                cams.camT = 0;
                cams.endDeaths = me.deaths;
                cams.endHull = me.hull;
                end.endTime = world.tick / 60f;
                if (time - cams.lastKillAt > .5f) {
                    cams.camAt.set(me.pos);
                    cams.camBig = false;
                    cams.camText = "";
                }
            }
            cams.finishT -= dt;
            if (cams.finishT <= 0) {
                end.endMatch();
            }
        } else if (world.state == World.RUNNING) {
            // A late word from the last match is not the end of this one.
            cams.finishT = -1;
        }
        if (cams.camT > 0 && !paused) {
            cams.camT -= dt;
            for (Touch t : touches) {
                if (t.fresh && cams.camT < cams.camLen - .35f) {
                    cams.camT = 0;
                }
            }
            if (cams.camT <= 0) {
                scene.camera.snap(me);
            }
        }

        smoother.blendIn(world, !paused || networked ? 1 - V3.clamp(acc / World.DT, 0, 1) : 0);
        if (debugDrawn != null && world.ships.size() > 1) {
            V3 q = world.ships.get(1).pos;
            debugDrawn[0] = q.x;
            debugDrawn[1] = q.y;
            debugDrawn[2] = q.z;
        }
        boolean filming = !paused && (cams.camT > 0 || cams.finishT > 0),
                rerun = !filming && !paused && cams.replaying(dt);
        if (filming || rerun) {
            int step = rerun ? cams.diedAt - KillCam.REPLAY_BEFORE + (int) (cams.replayT * 60) : 0;
            if (rerun) {
                smoother.blendOut();
                cams.replay.begin(world, step);
                cams.replayCamera();
            } else {
                cams.killCamera();
            }
            scene.drawBackdrop(world.env);
            scene.drawWorld(world);
            scene.drawEffects(world, null);
            if (rerun) {
                cams.replay.end(world);
            }
            ui.begin();
            float W = ui.w, H = ui.h;
            ui.rect(0, 0, W, 34, 0x000000, 1);
            ui.rect(0, H - 34, W, 34, 0x000000, 1);
            if (rerun) {
                ui.text("REPLAY", 16, 13, 9, Ui.AMBER, .6f + .4f * (float) Math.sin(time * 5), 0);
                ui.text(
                        cams.killedBy.isEmpty()
                                ? "CRASHED"
                                : (cams.wasRammed ? "RAMMED BY " : "SHOT DOWN BY ") + cams.killedBy,
                        W / 2,
                        H - 23,
                        10,
                        Ui.INK,
                        1,
                        1);
                ui.text("TAP TO SKIP", W - 16, 14, 6.5f, Ui.DIM, 1, 2);
                if (me.respawnT > 0) {
                    ui.text("BACK IN " + (int) Math.ceil(me.respawnT), 16, H - 21, 7, Ui.DIM, 1, 0);
                }
            } else {
                ui.text(cams.camText, W / 2, H - 23, 10, Ui.AMBER, 1, 1);
            }
            ui.end();
            if (!rerun) {
                smoother.blendOut();
            }
            return;
        }
        // After a kill, pull back outside to watch the respawn.
        boolean inside = prefs.view < 2 && me.alive;
        scene.camera.chase(me, dt, inside);
        Env e = world.env;
        scene.drawBackdrop(e);
        scene.drawWorld(world);
        scene.drawEffects(world, me);
        scene.drawLensFlare(e);
        if (inside && prefs.view == 1) {
            scene.drawCockpit(me, e);
        }
        ui.begin();
        ArrayList<Touch> held = new ArrayList<>();
        // A tap on the menu must not reach the flight buttons behind it.
        if (paused) {
            held.addAll(touches);
            touches.clear();
        }
        if (!debugNoHud && !(still && settings.pauseSettings)) {
            hud.draw(still ? 0 : dt);
        }
        if (paused) {
            touches.addAll(held);
        }
        if (screen == Screen.PAUSE && settings.pauseSettings) {
            // Only an update you asked about may interrupt.
            boolean popup = settings.askedByHand && settings.updatePopupOpen();
            if (popup) {
                touches.clear();
            }
            ui.rect(0, 0, ui.w, ui.h, Ui.SHADE, .94f);
            settings.settings(back && !popup);
            if (popup) {
                touches.addAll(held);
                settings.updatePopup(back);
            }
        } else if (screen == Screen.PAUSE) {
            pauseMenu();
        }
        ui.end();
        smoother.blendOut();
    }

    private void resume() {
        screen = Screen.PLAY;
        settings.pauseSettings = false;
        plat.recenterTilt();
        controls.boostLatch = false;
    }

    private void pauseMenu() {
        float W = ui.w, H = ui.h;
        ui.rect(0, 0, W, H, Ui.SHADE, .88f);
        boolean shared = shared(); // One player can't restart a shared match.
        float bw = 250,
                bh = 48,
                gap = 9,
                x = W / 2 - bw / 2,
                y = Math.max(94, (H + 60 - (shared ? 3 : 4) * (bh + gap)) / 2);
        ui.text("PAUSED", W / 2, y - 46, 20, Ui.INK, 1, 1);
        if (shared) {
            ui.text("THE MATCH KEEPS RUNNING", W / 2, y - 18, 7, Ui.AMBER, 1, 1);
        }
        if (button("RESUME", x, y, bw, bh, Ui.AMBER, true)) {
            resume();
            return;
        }
        y += bh + gap;
        if (!shared) {
            if (button("RESTART", x, y, bw, bh, Ui.COBALT, false)) {
                end.recordWave();
                restart();
                return;
            }
            y += bh + gap;
        }
        if (button("SETTINGS", x, y, bw, bh, Ui.COBALT, false)) {
            settings.pauseSettings = true;
            settings.askedByHand = false;
            return;
        }
        y += bh + gap;
        if (button("EXIT", x, y, bw, bh, Ui.RED, false)) {
            endToMenu("");
        }
    }

    void endToMenu(String msg) {
        end.recordWave();
        save();
        // Back to where the match was picked.
        Screen from = menus.inDaily
                ? Screen.DAILY
                : world != null && world.mission != null ? Screen.CAMPAIGN : Screen.SKIRMISH;
        synth.engineLevel = 0;
        synth.intensity = 0;
        boolean shared = shared();
        net.closeNet();
        if (shared) {
            plat.p2pStop();
        }
        net.joinError = msg;
        leaveMatch(shared ? Screen.LOCAL : from);
    }

    void leaveMatch(Screen to) {
        match(null, null);
        screen = to;
        scene.loadEnv(menus.titleEnv, null);
    }

    /** Lets go of the network when Android closes the game, so the next start can open the same port. */
    public void shutdown() {
        net.closeNet();
    }

    /** Called when the app goes to the background. */
    public void onPause() {
        save();
        synth.engineLevel = 0;
        if (screen == Screen.PLAY && !shared()) {
            pause();
        }
        touchEvent(3, 0, 0, 0);
    }

    public World debugWorld() {
        return world;
    }

    public Ship debugMe() {
        return me;
    }

    public String debugScreen() {
        return screen.name();
    }

    public void debugMission(int m) {
        missionIdx = m;
        screen = Screen.BRIEFING;
    }

    public void debugSkipIntro() {
        cams.introT = 0;
    }

    public int debugShape = -1, debugTeam = 0;
    public float[] debugDrawn;
    public boolean debugNoHud;

    public void debugKill() {
        hud.killBanner.show("ACE BANE DESTROYED");
        hud.killBanner.streak = 2;
    }

    public float debugThrottle = -1; // 0 to 1 holds the throttle there; 2 also boosts.

    public void debugDaily(long day) {
        debugDay = day;
        screen = Screen.DAILY;
    }

    public void debugSkirmish(int mode, int env, int bots) {
        net.closeNet();
        MatchSetup s = setupScreen.botBattle();
        s.mode = mode;
        s.env = env;
        s.setBots(bots);
        startSkirmish();
    }

    /** Opens any screen by name, for the screenshots. */
    public void debugOpen(String name) {
        net.closeNet();
        screen = Screen.valueOf(name);
        map.mapPlaced = false;
        if (screen == Screen.LOBBY && net.host == null) {
            try {
                net.host = new Host(prefs.callsign, prefs.hangar[prefs.currentShip], 0);
            } catch (IOException e) {
                screen = Screen.LOCAL;
            }
        }
        if (screen == Screen.JOIN && net.discovery == null) {
            try {
                net.discovery = new Discovery();
            } catch (IOException e) {
                screen = Screen.LOCAL;
            }
        }
        if (screen == Screen.LOCAL) {
            net.joinError =
                    "No answer from that phone. Its game may have started already, be full, or be a different version.";
        }
    }

    public Host debugHost() {
        return net.host;
    }

    public Client debugClient() {
        return net.client;
    }

    public void debugJoin(InetAddress a, int port) throws IOException {
        net.closeNet();
        net.client = new Client(a, port, prefs.callsign, prefs.hangar[prefs.currentShip]);
        screen = Screen.LOBBY;
    }

    public boolean debugInSettings() {
        return screen == Screen.PAUSE && settings.pauseSettings;
    }

    public void debugSettings() {
        screen = Screen.SETTINGS;
    }

    /** True if no mission on the map reaches up under the title bar or down past the bottom line. */
    public boolean debugMapClear() {
        for (int i = 0; i < Mission.ALL.length; i++) {
            if (MissionMap.nodeY(i) - 13 - 12 < 50 || MissionMap.nodeY(i) + 13 > ui.h - 22) {
                return false;
            }
        }
        return true;
    }

    public void debugProgress(int done) {
        for (int i = 0; i < prefs.medals.length; i++) {
            prefs.medals[i] = i < done ? 2 : 0;
        }
        map.mapPlaced = false;
    }

    public void debugMedals(int m) {
        Arrays.fill(prefs.medals, m);
        prefs.medals[0] = 0;
    }

    public void debugPaint(int p) {
        for (Loadout l : prefs.hangar) {
            l.paint = p;
        }
    }

    public void debugHangar(float t) {
        screen = Screen.HANGAR;
        time = t;
    }

    public void debugAward() {
        prefs.awards = 0;
        hud.awards.unlock(0, "5 ENEMIES DESTROYED");
    }

    public void debugShip(int ship) {
        prefs.currentShip = ship;
    }
}
