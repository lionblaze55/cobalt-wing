package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Data;
import io.github.lionblaze55.cobaltwing.core.Synth;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.core.World.Event;
import io.github.lionblaze55.cobaltwing.core.World.Ship;

/** Plays the sounds and picks the music for what is happening. */
final class Sounds extends Part {
    Sounds(App a) { super(a); }

    @Override void begin() {
        hurtFlash = 0; heardAlive = me.alive; heardShield = me.shield; heardSpeed = 0; heardCloak = heardLowHull = false; heardButtons = heardNear = 0;
    }

    /** Which battle piece plays in each arena, in the order of Data.ENVS. */
    private static final int[] BATTLE_MUSIC = {Synth.M_INTERCEPT, Synth.M_SLINGSHOT, Synth.M_INTERCEPT, Synth.M_DRIFT, Synth.M_SLINGSHOT, Synth.M_DRIFT, Synth.M_SIEGE, Synth.M_SIEGE};

    /** Picks the piece of music for where the player is. How hot a battle piece plays is set in updateAudio. */
    void updateMusic() {
        int piece = Synth.M_HANGAR;
        float tension = 0;
        if (app.screen == App.Screen.PAUSE && app.settings.pauseSettings && app.settings.musicTest >= 0) piece = app.settings.musicTest;
        else switch (app.screen) {
            case TITLE: case HOWTO: piece = Synth.M_TITLE; break;
            case SETTINGS: piece = app.settings.musicTest >= 0 ? app.settings.musicTest : Synth.M_TITLE; break;
            case CAMPAIGN: case BRIEFING: case DAILY: piece = Synth.M_BRIEF; break;
            case PLAY: case PAUSE:
                if (world == null || me == null) break;
                for (int i = 0; i < Data.ENVS.length; i++) if (Data.ENVS[i] == world.env) piece = BATTLE_MUSIC[i];
                // An enemy ace, or a ship that is close to breaking up, puts an edge on the music.
                for (Ship s : world.ships) if (s.alive && s.active && s.ace && s.team != me.team) tension = 1;
                if (world.capital() != null && world.capital().alive) tension = 1;
                if (me.alive && me.hull < me.st.hull * .3f) tension = Math.max(tension, .6f);
                break;
            case RESULT:
                if (world == null) break;
                piece = app.end.resultWon || world.cfg.mode == World.MODE_SURVIVAL && world.wave >= 4 ? Synth.M_VICTORY : Synth.M_DEFEAT;
                break;
            default:
        }
        boolean testing = app.screen == App.Screen.SETTINGS || app.screen == App.Screen.PAUSE && app.settings.pauseSettings;
        if (!testing) app.settings.musicTest = -1;
        // While testing, a battle piece builds up from quiet to full, as it would in a fight.
        else if (app.settings.musicTest >= 0) synth.intensity = V3.clamp((app.time - app.settings.musicTestAt - 4) / 16, 0, 1);
        synth.track = piece; synth.tension = tension; synth.muffle = app.screen == App.Screen.PAUSE && app.settings.musicTest < 0 ? 1 : 0;
    }
    /** Who is closing a lock on you, how far along they are, and how long they have held it. */
    Ship locker; float lockerT, lockerHeld, lockerSoundT;
    float missileWarn, lockSoundT, hurtFlash; private float lastHull, lastShield; private boolean wasLocked;

    private boolean wasBoosting;
    // What the ship was doing last frame, so a change can be given its sound.
    float heardShield, heardSpeed, lastGunAt = -9, lastOtherShotAt = -9, lastWhizAt = -9, myLaunchAt = -9;
    boolean heardAlive = true, heardCloak, heardLowHull;
    int heardButtons, heardNear;

    /**
     * The sounds that follow from what the ship is doing, rather than from an event: the engine, boost, the
     * shield going down and coming back, cloak, bumps, buttons that can't do anything, near misses and locks.
     */
    void updateAudio(float dt) {
        synth.engineLevel = me.alive ? .55f + me.throttle * .45f : 0;
        synth.engineBoost = me.alive && me.boosting ? 1 : 0;
        boolean boosting = synth.engineBoost > 0;
        if (boosting && !wasBoosting) synth.play(Synth.S_BOOST, .55f);
        if (!boosting && wasBoosting && me.alive) synth.play(Synth.S_BOOST_END, .4f);
        wasBoosting = boosting;
        synth.enginePitch = me.alive ? me.speed / (220 * Data.PACE) : 0;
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
            if (me.ventT > 0 && !app.controls.heardVent) { synth.play(Synth.S_COOKOFF, .75f); buzz(45); }
            if (me.ventT <= 0 && app.controls.heardVent && app.controls.resetTry != 1 && app.controls.resetFlash <= 0) synth.play(Synth.S_VENTED, .6f);
            app.controls.heardVent = me.ventT > 0;
            boolean low = me.hull < me.st.hull * .3f;
            if (low && !heardLowHull) synth.play(Synth.S_ALARM, .7f);
            heardLowHull = low;
            if (me.cloaked() != heardCloak) synth.play(Synth.S_CLOAK, .6f, 0, me.cloaked() ? 1 : 1.35f);
            // Losing a third of your speed in an instant only happens by flying into something.
            if (heardSpeed > 30 && me.speed < heardSpeed * .72f) { synth.play(Synth.S_BUMP, .95f); buzz(40); scene.addShake(.3f); }
            // A press that could do nothing gets a flat knock, so it doesn't feel ignored.
            int pressed = me.in.buttons & ~heardButtons;
            if ((pressed & World.BTN_EVADE) != 0 && me.rollT < World.ROLL_TIME - .2f) synth.play(Synth.S_DENY, .6f);
            if ((pressed & World.BTN_MISSILE) != 0 && app.time - myLaunchAt > .3f && me.missileCd <= 0) synth.play(Synth.S_DENY, .6f);
            // Enemy shots passing close by.
            int near = 0; float side = 0;
            for (World.Bolt b : world.bolts) if (b.team != me.team && b.pos.dist2(me.pos) < 18 * 18) { near++; side = b.pos.minus(me.pos).dot(scene.camRight); }
            if (near > heardNear && app.time - lastWhizAt > .11f) { synth.play(Synth.S_WHIZ, .5f, V3.clamp(side / 10, -1, 1)); lastWhizAt = app.time; }
            heardNear = near;
        } else { heardLowHull = false; heardNear = 0; app.controls.heardVent = false; }
        heardAlive = me.alive; heardShield = me.shield; heardSpeed = me.speed; heardCloak = me.cloaked(); heardButtons = me.in.buttons;

        lockSoundT -= dt;
        if (me.alive && me.lockT > 0 && me.lockT < 1 && lockSoundT <= 0) { lockSoundT = .32f - me.lockT * .22f; synth.play(Synth.S_LOCK, .5f, 0, 1 + me.lockT * .25f); } // The pips climb as it closes.
        boolean locked = me.alive && me.lockT >= 1;
        if (locked && !wasLocked) synth.play(Synth.S_LOCKED, .7f);
        wasLocked = locked;
        missileWarn = 0;
        for (World.Missile m : world.missiles) if (m.target == me.id && me.alive) missileWarn = 1;
        if (missileWarn > 0 && ((int) (app.time * 6)) != ((int) ((app.time - dt) * 6)) && ((int) (app.time * 6)) % 2 == 0) synth.play(Synth.S_WARN, .6f);
        // Before that: someone closing a lock on you. Blips that speed up, then a double one while they hold it. It
        // goes quiet the moment you slip out of their sights, and gives way to the alarm once a missile is in the air.
        locker = me.alive ? world.lockingOn(me) : null; lockerT = locker == null ? 0 : locker.lockT;
        lockerHeld = lockerT >= 1 ? lockerHeld + dt : 0; lockerSoundT -= dt;
        if (locker != null && missileWarn <= 0 && lockerSoundT <= 0) {
            if (lockerT < 1) { synth.play(Synth.S_PAINT, .55f, 0, 1 + lockerT * .15f); lockerSoundT = .3f - lockerT * .16f; }
            else { synth.play(Synth.S_PAINTED, lockerHeld < 2.5f ? .6f : .35f); lockerSoundT = lockerHeld < 2.5f ? .55f : 1.1f; } // A long hold has made its point.
        }
    }

    /** The sounds of things that happen in the world, placed left or right and quieter with distance. */
    void reactToEvents() {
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
                        if (app.time - lastGunAt < .045f) break;
                        lastGunAt = app.time;
                        synth.play(kind == Data.GUN_BEAM ? Synth.S_BEAM : kind == Data.GUN_SCATTER ? Synth.S_SCATTER : Synth.S_PULSE, kind == Data.GUN_PULSE ? .6f : .72f, 0, 1 + .22f * Math.max(0, me.heat - .4f)); // They strain as they heat up.
                    } else if (d < 500 && app.time - lastOtherShotAt > .03f) {
                        lastOtherShotAt = app.time;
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
                        synth.play(me.shield > 0 && e.a < 4 ? Synth.S_SHIELD_HIT : Synth.S_HIT, e.a >= 3 ? 1 : .85f, pan * .6f, e.a == 5 ? .65f : e.a >= 3 ? .8f : 1);
                        buzz(e.a == 5 ? 140 : e.a == 4 ? 90 : e.a == 3 ? 60 : 25); hurtFlash = 1;
                    } else if (e.a == 5) { synth.play(Synth.S_HIT, g * .6f, pan, .7f); // Two others ram each other.
                    } else if ((int) e.vx == me.id && e.a >= 1) { // One of my shots landed.
                        app.hud.hitMarkT = .16f;
                        Ship hit = e.a >= 2 && e.b >= 0 && e.b < world.ships.size() ? world.ships.get(e.b) : null;
                        if (app.time - app.hud.hitSoundAt > .07f) { synth.play(hit != null && hit.shield > 0 ? Synth.S_TICK : Synth.S_TICK_HULL, .55f); app.hud.hitSoundAt = app.time; }
                    }
                    else if (d < 300) synth.play(Synth.S_TICK_HULL, g * .35f, pan, .8f);
                    break;
                case World.EV_LAUNCH: {
                    boolean mine = e.a == me.id;
                    if (mine) myLaunchAt = app.time;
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
                        app.hud.streak = app.time - app.hud.killAt < 10 ? app.hud.streak + 1 : 1;
                        app.hud.killAt = app.time; app.hud.killT = 2.4f; app.hud.killText = victim + (e.vx == 1 ? " RAMMED" : " DESTROYED"); app.hud.hitMarkT = .35f;
                        synth.play(Synth.S_KILL, .7f, 0, Math.min(1.34f, 1 + (app.hud.streak - 1) * .06f)); scene.addShake(.25f); // Each kill in a row rings a little higher.
                    }
                    if (world.mission == null || e.a == me.id) { app.hud.feed.add(new String[]{killer, victim}); app.hud.feedT.add(4f); if (app.hud.feed.size() > 3) { app.hud.feed.remove(0); app.hud.feedT.remove(0); } }
                    if (e.b == me.id) {
                        buzz(220);
                        app.cams.diedAt = app.cams.replay.count; app.cams.replayT = -1; app.cams.killerId = e.a; app.cams.wasRammed = e.vx == 1; app.cams.killedBy = e.a >= 0 && e.a < world.ships.size() && e.a != me.id ? world.ships.get(e.a).label() : "";
                    }
                    { boolean cap = body && world.bodies.get(e.b - World.BODY_ID).kind == World.B_CAPITAL;
                      app.cams.filmKill(e, e.b == me.id ? "SHIP DESTROYED" : victim + " DESTROYED", e.a == me.id && !body && e.b >= 0 && e.b < world.ships.size() && world.ships.get(e.b).ace, cap); }
                    if (e.a == me.id && e.b >= 0 && e.b < world.ships.size() && world.ships.get(e.b).team != me.team) {
                        prefs.totalKills++;
                        for (int k = 0; k < Hud.AWARD_KILLS.length; k++) if (prefs.totalKills == Hud.AWARD_KILLS[k]) app.hud.unlock(k, Hud.AWARD_KILLS[k] + " ENEMIES DESTROYED");
                    }
                    break;
                }
                case World.EV_ORDER:
                    if (by != null && by.team == me.team) { app.hud.status(e.b == World.ORD_FREE ? "WING: FREE TO HUNT" : "WING: " + World.ORDER_NAMES[e.b & 3]); synth.play(Synth.S_RADIO, .5f); }
                    break;
                case World.EV_HILL: app.hud.status("THE HILL HAS MOVED"); synth.play(Synth.S_EDGE, .7f); break;
                case World.EV_ROUND:
                    app.hud.status(e.a == 2 ? "FIGHT" : e.a == 3 ? "ROUND DRAWN" : e.a == me.team ? "YOU TAKE THE ROUND" : "ROUND LOST");
                    synth.play(e.a == 2 ? Synth.S_LOCKED : e.a == me.team ? Synth.S_AWARD : Synth.S_EDGE, .8f);
                    if (e.a == 2) scene.snapCamera(me);
                    break;
                case World.EV_FLAG:
                    String who = e.a >= 0 && e.a < world.ships.size() ? world.ships.get(e.a).name : "";
                    app.hud.status(e.b == 0 ? who + " HAS THE FLAG" : e.b == 1 ? who + " RETURNED A FLAG" : who + " SCORED");
                    synth.play(e.b == 2 ? Synth.S_AWARD : Synth.S_LOCKED, .8f);
                    break;
                default:
            }
        }
        while (app.hud.lastComm < world.commSeq) {
            int back = world.commSeq - app.hud.lastComm;
            if (back <= world.comm.size()) app.hud.commQueue.add(world.comm.get(world.comm.size() - back));
            app.hud.lastComm++;
        }
    }
}
