package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Bolt;
import io.github.lionblaze55.cobaltwing.core.Event;
import io.github.lionblaze55.cobaltwing.core.Flight;
import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.Missile;
import io.github.lionblaze55.cobaltwing.core.Orders;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.sound.Sound;
import io.github.lionblaze55.cobaltwing.sound.Synth;

/** Plays the sounds and picks the music for what is happening. */
final class Sounds extends Part {
    /** Which battle piece plays in each arena, in the order of Env.ALL. */
    private static final int[] BATTLE_MUSIC = {
        Synth.M_INTERCEPT,
        Synth.M_SLINGSHOT,
        Synth.M_INTERCEPT,
        Synth.M_DRIFT,
        Synth.M_SLINGSHOT,
        Synth.M_DRIFT,
        Synth.M_SIEGE,
        Synth.M_SIEGE
    };

    /** Who is closing a lock on you, how far along they are, and how long they have held it. */
    Ship locker;

    float lockerT, lockerHeld;
    /** Seconds until the next blip of their lock, and of your own. */
    float lockerSoundT, lockSoundT;
    /** 1 while a missile is coming, and how red the edges of the screen are after a hit. The HUD shows both. */
    float missileWarn, hurtFlash;

    private boolean wasLocked, wasBoosting;
    // What the ship was doing last frame, so a change can be given its sound.
    float heardShield, heardSpeed, lastGunAt = -9, lastOtherShotAt = -9, lastWhizAt = -9, myLaunchAt = -9;
    boolean heardAlive = true, heardCloak, heardLowHull, heardVent;
    int heardButtons, heardNear;

    /** When the railgun's coils tick on the way to a full charge, closer and closer together. */
    private static final float[] COILS = {0, .24f, .43f, .58f, .7f, .79f, .86f, .92f};

    private float heardCharge;
    /** When you were last warned of a railgun pointing at you. */
    private float lastAimedAt = -9;

    /** In the order of Gun.ALL. */
    private static final Sound[] GUNS = {Sound.PULSE, Sound.BEAM, Sound.SCATTER, Sound.LANCE};

    Sounds(App a) {
        super(a);
    }

    @Override
    void begin() {
        hurtFlash = 0;
        heardAlive = me.alive;
        heardShield = me.shield;
        heardSpeed = 0;
        heardCloak = heardLowHull = false;
        heardButtons = heardNear = 0;
    }

    // ---- Music ----

    /** Picks the piece of music for where the player is. How hot a battle piece plays is set in updateAudio. */
    void updateMusic() {
        int piece = Synth.M_HANGAR;
        float tension = 0;
        if (app.screen == App.Screen.PAUSE && app.settings.pauseSettings && app.settings.musicTest >= 0) {
            piece = app.settings.musicTest;
        } else {
            switch (app.screen) {
                case TITLE, HOWTO -> piece = Synth.M_TITLE;
                case SETTINGS -> piece = app.settings.musicTest >= 0 ? app.settings.musicTest : Synth.M_TITLE;
                case CAMPAIGN, BRIEFING, DAILY -> piece = Synth.M_BRIEF;
                case PLAY, PAUSE -> {
                    if (world == null || me == null) {
                        break;
                    }
                    for (int i = 0; i < Env.ALL.length; i++) {
                        if (Env.ALL[i] == world.env) {
                            piece = BATTLE_MUSIC[i];
                        }
                    }
                    // An enemy ace, or a ship that is close to breaking up, puts an edge on the music.
                    for (Ship s : world.ships) {
                        if (s.alive && s.active && s.ace && s.team != me.team) {
                            tension = 1;
                        }
                    }
                    if (world.dreadnought.hull() != null && world.dreadnought.hull().alive) {
                        tension = 1;
                    }
                    if (me.alive && me.hull < me.st.hull * .3f) {
                        tension = Math.max(tension, .6f);
                    }
                }
                case RESULT -> {
                    if (world == null) {
                        break;
                    }
                    piece = app.end.resultWon || world.cfg.mode == World.MODE_SURVIVAL && world.wave >= 4
                            ? Synth.M_VICTORY
                            : Synth.M_DEFEAT;
                }
                default -> {}
            }
        }
        boolean testing =
                app.screen == App.Screen.SETTINGS || app.screen == App.Screen.PAUSE && app.settings.pauseSettings;
        if (!testing) {
            app.settings.musicTest = -1;
            // While testing, a battle piece builds up from quiet to full, as it would in a fight.
        } else if (app.settings.musicTest >= 0) {
            synth.intensity = V3.clamp((app.time - app.settings.musicTestAt - 4) / 16, 0, 1);
        }
        synth.track = piece;
        synth.tension = tension;
        synth.muffle = app.screen == App.Screen.PAUSE && app.settings.musicTest < 0 ? 1 : 0;
    }

    // ---- Your own ship ----

    /**
     * The sounds that follow from what the ship is doing, rather than from an event: the engine, boost, the
     * shield going down and coming back, cloak, bumps, buttons that can't do anything, near misses and locks.
     */
    void updateAudio(float dt) {
        engine();
        heatUp(dt);
        if (me.alive != heardAlive) {
            synth.play(me.alive ? Sound.SPAWN : Sound.DEATH, me.alive ? .7f : .9f);
        }
        if (me.alive && heardAlive) {
            shieldAndHull();
            deniedPress();
            nearMisses();
        } else {
            heardLowHull = false;
            heardNear = 0;
            heardVent = false;
        }
        heardAlive = me.alive;
        heardShield = me.shield;
        heardSpeed = me.speed;
        heardCloak = me.cloaked();
        heardButtons = me.in.buttons;
        railCharge();
        ownLock(dt);
        missileAlarm(dt);
        enemyLock(dt);
    }

    /** How loud and how high the engine sounds, from throttle, speed and boost. */
    private void engine() {
        synth.engineLevel = me.alive ? .55f + me.throttle * .45f : 0;
        synth.engineBoost = me.alive && me.boosting ? 1 : 0;
        boolean boosting = synth.engineBoost > 0;
        if (boosting && !wasBoosting) {
            synth.play(Sound.BOOST, .55f);
        }
        if (!boosting && wasBoosting && me.alive) {
            synth.play(Sound.BOOST_END, .4f);
        }
        wasBoosting = boosting;
        synth.enginePitch = me.alive ? me.speed / (220 * Flight.PACE) : 0;
    }

    /** The more danger, the more there is going on in the music. */
    private void heatUp(float dt) {
        float danger = 0;
        for (Ship s : world.ships) {
            if (s.alive && s.team != me.team && s.pos.dist(me.pos) < 600) {
                danger += .3f;
            }
        }
        for (Missile m : world.missiles) {
            if (m.target == me.id && me.alive) {
                danger += .4f;
            }
        }
        synth.intensity += (Math.min(1, danger) - synth.intensity) * Math.min(1, dt * .8f);
    }

    /** The shield breaking and coming back, the guns cooking off, the alarm when the hull is low, and bumps. */
    private void shieldAndHull() {
        if (heardShield > 0 && me.shield <= 0) {
            synth.play(Sound.SHIELD_DOWN, .8f);
        } else if (me.shield - heardShield > me.st.shield * .3f) {
            // Only a cell fills it that fast.
            synth.play(Sound.CELL, .7f);
        } else if (heardShield <= 0 && me.shield > 0) {
            synth.play(Sound.SHIELD_UP, .5f);
        }
        if (me.ventT > 0 && !heardVent) {
            synth.play(Sound.COOKOFF, .75f);
            buzz(45);
        }
        if (me.ventT <= 0 && heardVent && app.controls.resetTry != 1 && app.controls.resetFlash <= 0) {
            synth.play(Sound.VENTED, .6f);
        }
        heardVent = me.ventT > 0;
        boolean low = me.hull < me.st.hull * .3f;
        if (low && !heardLowHull) {
            synth.play(Sound.ALARM, .7f);
        }
        heardLowHull = low;
        if (me.cloaked() != heardCloak) {
            synth.play(Sound.CLOAK, .6f, 0, me.cloaked() ? 1 : 1.35f);
        }
        // Losing a third of your speed in an instant only happens by flying into something.
        if (heardSpeed > 30 && me.speed < heardSpeed * .72f) {
            synth.play(Sound.BUMP, .95f);
            buzz(40);
            scene.camera.addShake(.3f);
        }
    }

    /** A press that could do nothing gets a flat knock, so it doesn't feel ignored. */
    private void deniedPress() {
        int pressed = me.in.buttons & ~heardButtons;
        if ((pressed & Input.ROLL) != 0 && me.rollT < World.ROLL_TIME - .2f) {
            synth.play(Sound.DENY, .6f);
        }
        boolean rail = me.loadout.secondary == Secondary.RAIL;
        if ((pressed & Input.MISSILE) != 0
                && (!rail || me.ammo == 0)
                && app.time - myLaunchAt > .3f
                && me.missileCd <= 0) {
            synth.play(Sound.DENY, .6f);
        }
    }

    /** Your own lock: pips that climb as it closes, and a chime once it holds. */
    private void ownLock(float dt) {
        lockSoundT -= dt;
        if (me.alive && me.lockT > 0 && me.lockT < 1 && lockSoundT <= 0) {
            lockSoundT = .32f - me.lockT * .22f;
            synth.play(Sound.LOCK, .5f, 0, 1 + me.lockT * .25f);
        }
        boolean locked = me.alive && me.lockT >= 1;
        if (locked && !wasLocked) {
            synth.play(Sound.LOCKED, .7f);
        }
        wasLocked = locked;
    }

    /** Your own railgun charging, and the hum of someone else's that is pointed at you. */
    private void railCharge() {
        for (int i = 0; i < COILS.length; i++) {
            if (me.charge > COILS[i] * Secondary.CHARGE && heardCharge <= COILS[i] * Secondary.CHARGE) {
                synth.play(Sound.COIL, .4f + .03f * i, 0, .8f + .1f * i);
            }
        }
        if (me.charge >= Secondary.CHARGE && heardCharge < Secondary.CHARGE) {
            synth.play(Sound.CHARGED, .6f);
            buzz(20);
        }
        heardCharge = me.charge;
        for (Ship s : world.ships) {
            if (s.team != me.team && s.alive && me.alive && s.charge > .1f && app.time - lastAimedAt > .3f) {
                V3 to = me.pos.minus(s.pos);
                float d = to.len();
                if (to.dot(s.rot.forward()) > d * .97f) {
                    lastAimedAt = app.time;
                    synth.play(Sound.COIL, .5f, V3.clamp(-to.dot(scene.camera.right) / d, -1, 1), .7f + .5f * s.charge);
                }
            }
        }
    }

    // ---- What comes at you ----

    /** Enemy shots passing close by. */
    private void nearMisses() {
        int near = 0;
        float side = 0;
        for (Bolt b : world.bolts) {
            if (b.team != me.team && b.pos.dist2(me.pos) < 18 * 18) {
                near++;
                side = b.pos.minus(me.pos).dot(scene.camera.right);
            }
        }
        if (near > heardNear && app.time - lastWhizAt > .11f) {
            synth.play(Sound.WHIZ, .5f, V3.clamp(side / 10, -1, 1));
            lastWhizAt = app.time;
        }
        heardNear = near;
    }

    /** The harsh alarm while a missile is on its way to you. */
    private void missileAlarm(float dt) {
        missileWarn = 0;
        for (Missile m : world.missiles) {
            if (m.target == me.id && me.alive) {
                missileWarn = 1;
            }
        }
        int beat = (int) (app.time * 6);
        if (missileWarn > 0 && beat != (int) ((app.time - dt) * 6) && beat % 2 == 0) {
            synth.play(Sound.WARN, .6f);
        }
    }

    /**
     * Before that: someone closing a lock on you. Blips that speed up, then a double one while they hold it. It goes
     * quiet the moment you slip out of their sights, and gives way to the alarm once a missile is in the air.
     */
    private void enemyLock(float dt) {
        locker = me.alive ? world.targeting.lockingOn(me) : null;
        lockerT = locker == null ? 0 : locker.lockT;
        lockerHeld = lockerT >= 1 ? lockerHeld + dt : 0;
        lockerSoundT -= dt;
        if (locker == null || missileWarn > 0 || lockerSoundT > 0) {
            return;
        }
        if (lockerT < 1) {
            synth.play(Sound.PAINT, .55f, 0, 1 + lockerT * .15f);
            lockerSoundT = .3f - lockerT * .16f;
        } else {
            // A long hold has made its point.
            synth.play(Sound.PAINTED, lockerHeld < 2.5f ? .6f : .35f);
            lockerSoundT = lockerHeld < 2.5f ? .55f : 1.1f;
        }
    }

    // ---- What happens in the world ----

    /** The sounds of things that happen in the world, placed left or right and quieter with distance. */
    void reactToEvents() {
        for (Event e : scene.freshEvents) {
            float d = me.pos.dist(new V3(e.x, e.y, e.z));
            float g = Math.max(.05f, 1 - d / 900f);
            float pan = d < 1 ? 0 : new V3(e.x, e.y, e.z).minus(me.pos).dot(scene.camera.right) / d;
            Ship by = ship(e.a);
            switch (e.type) {
                case Event.SHOT -> gunshot(e, by, d, g, pan);
                case Event.BOOM ->
                    synth.play(
                            e.b < 30 ? Sound.POP : e.b > 90 ? Sound.BIG_BOOM : Sound.BOOM,
                            e.a == me.id ? 1 : Math.max(.2f, g),
                            pan);
                case Event.HIT -> hit(e, d, g, pan);
                case Event.LAUNCH -> launch(e, g, pan);
                case Event.RAIL -> rail(e, g, pan);
                case Event.FLARE ->
                    synth.play(Sound.ROLL, e.a == me.id ? .9f : g * .4f, e.a == me.id ? (e.b == 1 ? .5f : -.5f) : pan);
                case Event.LIGHTNING -> synth.play(Sound.THUNDER, .8f);
                case Event.KILL -> kill(e, by);
                case Event.ORDER -> {
                    if (by != null && by.team == me.team) {
                        app.hud.status(e.b == Orders.FREE ? "WING: FREE TO HUNT" : "WING: " + Orders.NAMES[e.b & 3]);
                        synth.play(Sound.RADIO, .5f);
                    }
                }
                case Event.HILL -> {
                    app.hud.status("THE HILL HAS MOVED");
                    synth.play(Sound.EDGE, .7f);
                }
                case Event.ROUND -> round(e);
                case Event.FLAG -> {
                    String who = by != null ? by.name : "";
                    app.hud.status(
                            e.b == 0 ? who + " HAS THE FLAG" : e.b == 1 ? who + " RETURNED A FLAG" : who + " SCORED");
                    synth.play(e.b == 2 ? Sound.AWARD : Sound.LOCKED, .8f);
                }
                default -> {}
            }
        }
        app.hud.comms.listen();
    }

    private Ship ship(int id) {
        return id >= 0 && id < world.ships.size() ? world.ships.get(id) : null;
    }

    /** Somebody fired. d is how far away, g how loud that makes it, and pan which side it comes from. */
    private void gunshot(Event e, Ship by, float d, float g, float pan) {
        int kind = e.b & 15, team = (e.b >> 4) & 15;
        if (e.a == me.id) {
            // A ship with four guns fires them together: that is one sound, not four on top of each other.
            if (app.time - lastGunAt < .045f) {
                return;
            }
            lastGunAt = app.time;
            if (kind == Gun.LANCE) {
                scene.camera.addShake(.22f);
                buzz(20);
            }
            // They strain as they heat up.
            synth.play(
                    GUNS[kind],
                    kind == Gun.PULSE ? .6f : kind == Gun.LANCE ? .9f : .72f,
                    0,
                    1 + .22f * Math.max(0, me.heat - .4f));
        } else if (d < 500 && app.time - lastOtherShotAt > .03f) {
            lastOtherShotAt = app.time;
            if (team == me.team) {
                synth.play(GUNS[kind], g * .28f, pan);
            } else {
                synth.play(Sound.ENEMY, g * .34f, pan, enemyPitch(by));
            }
        }
    }

    /** Bigger enemies fire deeper: drones yap, hunters and aces bark, turrets thud. by is null for a turret. */
    private static float enemyPitch(Ship by) {
        if (by == null) {
            return .7f;
        }
        float pitch = switch (by.loadout.ship) {
            case ShipClass.DRONE -> 1.25f;
            case ShipClass.HUNTER -> .82f;
            default -> 1;
        };
        return by.ace ? pitch * .85f : pitch;
    }

    /** Something hit something. The kinds are in Event. */
    private void hit(Event e, float d, float g, float pan) {
        if (e.a >= Event.HIT_SHIP && e.b == me.id) {
            // Something hit me: the shield takes it with a buzz, the hull with a crunch.
            synth.play(
                    me.shield > 0 && e.a < Event.HIT_CRASH ? Sound.SHIELD_HIT : Sound.HIT,
                    e.a >= Event.HIT_MISSILE ? 1 : .85f,
                    pan * .6f,
                    e.a == Event.HIT_RAM ? .65f : e.a >= Event.HIT_MISSILE ? .8f : 1);
            buzz(e.a == Event.HIT_RAM ? 140 : e.a == Event.HIT_CRASH ? 90 : e.a == Event.HIT_MISSILE ? 60 : 25);
            hurtFlash = 1;
        } else if (e.a == Event.HIT_RAM) {
            // Two others ram each other.
            synth.play(Sound.HIT, g * .6f, pan, .7f);
        } else if ((int) e.vx == me.id && e.a >= Event.HIT_BODY) { // One of my shots landed.
            app.hud.crosshair.hitMark = .16f;
            Ship hit = e.a >= Event.HIT_SHIP ? ship(e.b) : null;
            if (app.time - app.hud.crosshair.hitSoundAt > .07f) {
                synth.play(hit != null && hit.shield > 0 ? Sound.TICK : Sound.TICK_HULL, .55f);
                app.hud.crosshair.hitSoundAt = app.time;
            }
        } else if (d < 300) {
            synth.play(Sound.TICK_HULL, g * .35f, pan, .8f);
        }
    }

    /** The crack of a railgun. */
    private void rail(Event e, float g, float pan) {
        boolean mine = e.a == me.id;
        if (mine) {
            scene.camera.addShake(e.b == 1 ? .9f : .6f);
            buzz(e.b == 1 ? 90 : 55);
            if (e.b == 1) {
                app.hud.status("PERFECT SHOT", 1.2f);
            }
        }
        synth.play(Sound.RAIL, mine ? 1 : g * .7f, mine ? 0 : pan, e.b == 1 ? .88f : 1);
    }

    /** A missile or torpedo leaving its pylon. */
    private void launch(Event e, float g, float pan) {
        boolean mine = e.a == me.id;
        if (mine) {
            myLaunchAt = app.time;
        }
        synth.play(
                e.b == Secondary.TORPEDO ? Sound.TORP : Sound.LAUNCH,
                mine ? .9f : g * .5f,
                mine ? 0 : pan,
                e.b == Secondary.ANTIMATTER ? .8f : 1);
    }

    /** Something was shot down: a ship, or a body such as a turret or an engine. by is null for a crash. */
    private void kill(Event e, Ship by) {
        Ship ship = ship(e.b);
        Body body = e.b >= World.BODY_ID && e.b - World.BODY_ID < world.bodies.size()
                ? world.bodies.get(e.b - World.BODY_ID)
                : null;
        String victim = body != null ? body.name : ship != null ? ship.label() : "?";
        boolean mine = e.a == me.id, self = e.b == me.id;
        if (mine && (body != null ? body.team != me.team : ship != null && ship.team != me.team)) {
            app.hud.killBanner.add(victim + (e.vx == 1 ? " RAMMED" : " DESTROYED"));
            // Each kill in a row rings a little higher.
            synth.play(Sound.KILL, .7f, 0, Math.min(1.34f, 1 + (app.hud.killBanner.streak - 1) * .06f));
            scene.camera.addShake(.25f);
        }
        if (world.mission == null || mine) {
            app.hud.addToFeed(by != null ? by.name : "CRASH", victim);
        }
        if (self) {
            buzz(220);
            app.cams.diedAt = app.cams.replay.count;
            app.cams.replayT = -1;
            app.cams.killerId = e.a;
            app.cams.wasRammed = e.vx == 1;
            app.cams.killedBy = by != null && by != me ? by.label() : "";
        }
        app.cams.filmKill(
                e,
                self ? "SHIP DESTROYED" : victim + " DESTROYED",
                mine && ship != null && ship.ace,
                body != null && body.kind == Body.CAPITAL);
        if (mine && ship != null && ship.team != me.team) {
            app.hud.awards.countKill();
        }
    }

    /** A duel's round starts or ends. */
    private void round(Event e) {
        if (e.a == Event.ROUND_START) {
            app.hud.status("FIGHT");
        } else if (e.a == Event.ROUND_DRAWN) {
            app.hud.status("ROUND DRAWN");
        } else {
            app.hud.status(e.a == me.team ? "YOU TAKE THE ROUND" : "ROUND LOST");
        }
        synth.play(e.a == Event.ROUND_START ? Sound.LOCKED : e.a == me.team ? Sound.AWARD : Sound.EDGE, .8f);
        if (e.a == Event.ROUND_START) {
            scene.camera.snap(me);
        }
    }
}
