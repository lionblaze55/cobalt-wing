package io.github.lionblaze55.cobaltwing.game;

import static android.opengl.GLES30.glViewport;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.core.Config;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.Slot;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.game.Touches.Touch;
import io.github.lionblaze55.cobaltwing.render.Camera;
import io.github.lionblaze55.cobaltwing.render.Scene;
import io.github.lionblaze55.cobaltwing.render.Ui;
import java.util.ArrayList;
import java.util.Random;

/** The game: which screen is up, the frame loop, and starting and ending matches. Runs entirely on the GL thread. */
public final class App extends Part {
    /** Everything below that is a Part puts itself in here. */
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
    final Coach coach = new Coach(this);
    final Power power = new Power(this);

    /** For the tests and the screenshots. The game itself never sets anything here. */
    public final Debug debug = new Debug(this);

    private volatile boolean backPressed;
    /** The screen that is up. Set this to go to another. */
    Screen screen = Screen.TITLE;

    private int pxW = 1, pxH = 1;
    /** Seconds since the game opened, and time that has passed but isn't a whole step of the match yet. */
    float time, acc;
    /** The mission picked on the map, a place in Mission.ALL. */
    int missionIdx;

    private boolean wasFlying;
    private Screen touchScreen = Screen.TITLE;

    public App(Platform p) {
        super(p);
        prefs.read(plat.loadSave());
        settings.applyAudio();
        plat.setMaxRefresh(prefs.maxRefresh);
    }

    // ---- From Android ----

    /** Android made a new surface to draw on: at the start, and at times when the game comes back. */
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

    public void touchEvent(int kind, int id, float px, float py) {
        fingers.touchEvent(kind, id, px, py);
    }

    public void back() {
        backPressed = true;
    }

    /** True when the back button should leave the game. */
    public boolean atTitle() {
        return screen == Screen.TITLE && !settings.updatePopupOpen();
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

    /** Lets go of the network when Android closes the game, so the next start can open the same port. */
    public void shutdown() {
        net.closeNet();
    }

    // ---- A frame ----

    /** Called for every frame. dt is the time since the last one, in seconds. */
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
        power.update();
    }

    /** A frame of any screen but the match itself. */
    private void frameMenu(float dt, boolean back) {
        if (screen == Screen.HANGAR) {
            net.tendLobby(dt); // The lobby stays connected while a player is fitting a ship.
            if (screen == Screen.PLAY) {
                return;
            }
        }
        menus.menuBackdrop(dt);
        showShip();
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
        ArrayList<Touch> held = popup ? holdTouches() : null; // The screen behind the popup gets no input.
        back &= !popup;
        drawScreen(dt, back);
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

    /** Every screen but the match and what follows it. */
    private void drawScreen(float dt, boolean back) {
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
    }

    /** Your ship, turning slowly in the hangar and standing on the title screen. */
    private void showShip() {
        Quat spin = Quat.axis(0, 1, 0, time * .35f)
                .mul(Quat.axis(1, 0, 0, -.12f))
                .mul(Quat.axis(0, 0, 1, (float) Math.sin(time * .5f) * .2f));
        menus.previewRot.set(spin);
        // In the hangar, shift the model to the left panel by moving the camera.
        if (screen == Screen.HANGAR) {
            scene.camera.lookAt(new V3(8.8f, 6.2f, 23), new V3(8.8f, -1.9f, 0));
            scene.drawShipPreview(
                    debug.shape >= 0 ? debug.shape : ShipClass.ALL[prefs.currentShip].shape,
                    debug.team,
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
    }

    /** Takes the fingers off the screen, so what is drawn next gets no input. The caller puts them back. */
    private ArrayList<Touch> holdTouches() {
        ArrayList<Touch> held = new ArrayList<>(touches);
        touches.clear();
        return held;
    }

    // ---- A frame of a match ----

    private void frameGame(float dt, boolean back) {
        // The settings screen handles going back itself.
        if (back && !(screen == Screen.PAUSE && settings.pauseSettings)) {
            if (screen == Screen.PAUSE) {
                resume();
            } else {
                pause();
            }
        }
        boolean paused = screen == Screen.PAUSE;
        if (!paused) {
            settings.pauseSettings = false;
            if (cams.introT > 0) {
                cams.introFrame(dt);
                return;
            }
        }
        // Nobody can stop the clock of a shared match. When it does stop, nothing moves, so nothing should be heard
        // moving, and no message should run out unread.
        boolean still = paused && !shared();
        if (!still && !advance(dt, paused)) {
            return;
        }
        scene.consumeEvents(world, me.id);
        sounds.reactToEvents();
        if (still) {
            synth.engineLevel = 0;
            synth.engineBoost = 0;
        } else {
            sounds.updateAudio(dt);
        }
        if (!still || world.state == World.RUNNING) {
            cams.watchForTheEnd(dt);
        }
        if (!paused) {
            cams.countDown(dt);
        }
        smoother.blendIn(world, still ? 0 : 1 - V3.clamp(acc / World.DT, 0, 1));
        if (debug.drawn != null && world.ships.size() > 1) {
            V3 q = world.ships.get(1).pos;
            debug.drawn[0] = q.x;
            debug.drawn[1] = q.y;
            debug.drawn[2] = q.z;
        }
        if (paused || !cams.film(dt)) {
            drawFlight(dt, back, still);
            smoother.blendOut();
        }
    }

    /** Moves the match along by whole steps. False if this frame is over: another match or a menu has taken its place. */
    private boolean advance(float dt, boolean paused) {
        if (paused) {
            me.in.pitch = 0;
            me.in.roll = 0;
            me.in.buttons = 0;
        } else {
            controls.readControls(dt);
        }
        if (!net.tendMatch(dt, me.in)) {
            return false;
        }
        // The kill cam slows a solo game down. Networked games keep their pace.
        float sim = dt * (!shared() && cams.slow() ? .3f : coach.pace());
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
        return true;
    }

    /** The world from the ship, the flight display, and the pause menu over it. */
    private void drawFlight(float dt, boolean back, boolean still) {
        // After a kill, pull back outside to watch the respawn.
        boolean inside = prefs.view < 2 && me.alive;
        scene.camera.chase(me, dt, inside);
        scene.drawBackdrop(world.env);
        scene.drawWorld(world);
        scene.drawEffects(world, me);
        scene.drawLensFlare(world.env);
        if (inside && prefs.view == 1) {
            scene.drawCockpit(me, world.env);
        }
        ui.begin();
        // A tap on the menu must not reach the flight buttons behind it.
        ArrayList<Touch> held = screen == Screen.PAUSE ? holdTouches() : new ArrayList<>();
        if (!debug.noHud && !(still && settings.pauseSettings)) {
            hud.draw(still ? 0 : dt);
        }
        touches.addAll(held);
        if (screen == Screen.PAUSE && settings.pauseSettings) {
            // Only an update you asked about may interrupt.
            boolean popup = settings.askedByHand && settings.updatePopupOpen();
            held = popup ? holdTouches() : new ArrayList<>();
            ui.rect(0, 0, ui.w, ui.h, Ui.SHADE, .94f);
            settings.settings(back && !popup);
            touches.addAll(held);
            if (popup) {
                settings.updatePopup(back);
            }
        } else if (screen == Screen.PAUSE) {
            pauseMenu();
        }
        ui.end();
    }

    // ---- Starting and ending matches ----

    /** Straight into a mission, from outside the campaign map. */
    void fly(int m) {
        missionIdx = m;
        startMission(m);
    }

    /** Starts a mission of the campaign with the ship as it is fitted. */
    void startMission(int m) {
        Config c = new Config();
        c.mode = World.MODE_CAMPAIGN;
        c.mission = m;
        c.difficulty = prefs.difficulty;
        c.seed = 1000 + m;
        Loadout l = Loadout.decode(prefs.hangar[prefs.currentShip].encode());
        if (Mission.ALL[m].lessons != null) {
            l.gun = Gun.PULSE; // The lessons are about these.
            l.secondary = Secondary.MISSILE;
        }
        c.roster.add(new Slot(prefs.callsign, 0, l, false));
        World w = new World(c, true);
        Ship p = w.ships.get(0);
        p.lives = w.school != null || w.mission.objective == Mission.FREE ? -1 : 3 - prefs.difficulty;
        beginMatch(w, p);
    }

    void startSkirmish() {
        World w = new World(setupScreen.botBattle().config(dice().nextInt(0x10000)), true);
        beginMatch(w, w.ships.get(0));
    }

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

    /** Starts flying in a match that was just built. m is the player's ship. */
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

    /** The match everything else looks at, or nulls when there is none. */
    void match(World w, Ship m) {
        world = w;
        me = m;
        for (Part p : parts) {
            p.world = w;
            p.me = m;
        }
    }

    /** Leaves a match before its end, back to the screen it came from. msg shows on the multiplayer screen. */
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

    Random dice() {
        return debug.seed >= 0 ? new Random(debug.seed) : new Random();
    }

    // ---- Pausing ----

    void pause() {
        screen = Screen.PAUSE;
        // Reaching for the pause button is not firing.
        me.charge = 0;
    }

    /** Back from the pause menu. */
    private void resume() {
        screen = Screen.PLAY;
        settings.pauseSettings = false;
        plat.recenterTilt();
        controls.boostLatch = false;
    }

    /** Resume, restart, settings, exit. */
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

    /** Every screen there is. A new one also needs a line in frameMenu. */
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
}
