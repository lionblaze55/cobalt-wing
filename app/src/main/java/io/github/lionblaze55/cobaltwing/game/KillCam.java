package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Daily;
import io.github.lionblaze55.cobaltwing.core.Event;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.game.Touches.Touch;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** Cameras that leave the ship: the mission opening, the look at a wreck and the replay of your last moments. */
final class KillCam extends Part {
    private static final float INTRO = 5.5f; // Seconds
    float introT;
    float camT, camLen = 1, finishT = -1, lastKillAt = -99, endHull;
    int endDeaths;
    boolean camBig;
    final V3 camAt = new V3();
    String camText = "";
    static final int REPLAY_BEFORE = 165, REPLAY_AFTER = 18;
    final Replay replay = new Replay();
    float replayT = -1;
    int diedAt = -1, killerId = -1;
    String killedBy = "";
    boolean wasRammed;

    KillCam(App a) {
        super(a);
    }

    @Override
    void begin() {
        camT = 0;
        finishT = -1;
        lastKillAt = -99;
        camText = "";
        replay.clear();
        replayT = -1;
        diedAt = -1;
        introT = world.mission != null && !shared() ? INTRO : 0;
    }

    // ---- A frame outside the cockpit ----

    /** Draws the kill or the replay of your last moments in place of the flight. False when there is neither. */
    boolean film(float dt) {
        boolean kill = camT > 0 || finishT > 0;
        if (!kill && !replaying(dt)) {
            return false;
        }
        if (kill) {
            killCamera();
        } else {
            app.smoother.blendOut();
            replay.begin(world, diedAt - REPLAY_BEFORE + (int) (replayT * 60));
            replayCamera();
        }
        scene.drawBackdrop(world.env);
        scene.drawWorld(world);
        scene.drawEffects(world, null);
        ui.begin();
        float W = ui.w, H = ui.h;
        ui.rect(0, 0, W, 34, 0x000000, 1);
        ui.rect(0, H - 34, W, 34, 0x000000, 1);
        if (kill) {
            ui.text(camText, W / 2, H - 23, 10, Ui.AMBER, 1, 1);
            app.smoother.blendOut();
        } else {
            replay.end(world);
            String how = killedBy.isEmpty() ? "CRASHED" : (wasRammed ? "RAMMED BY " : "SHOT DOWN BY ") + killedBy;
            ui.text("REPLAY", 16, 13, 9, Ui.AMBER, .6f + .4f * (float) Math.sin(app.time * 5), 0);
            ui.text(how, W / 2, H - 23, 10, Ui.INK, 1, 1);
            ui.text("TAP TO SKIP", W - 16, 14, 6.5f, Ui.DIM, 1, 2);
            if (me.respawnT > 0) {
                ui.text("BACK IN " + (int) Math.ceil(me.respawnT), 16, H - 21, 7, Ui.DIM, 1, 0);
            }
        }
        ui.end();
        return true;
    }

    /** Whether the world runs in slow motion for a look at something. */
    boolean slow() {
        return camT > 0 || finishT >= 0;
    }

    // ---- The flight around the ship at the start ----

    /** Mission opening: the camera sweeps around your ship while the title shows. The battle waits. */
    void introFrame(float dt) {
        introT -= dt;
        for (Touch t : touches) {
            if (t.fresh) {
                t.taken = true;
                introT = 0;
            }
        }
        float k = 1 - Math.max(0, introT) / INTRO, a = 2.7f - k * 2.4f, dist = 44 - k * 12;
        V3 cam = me.pos.plus(me.rot.rot((float) Math.sin(a) * dist, 7 + k * 3, (float) Math.cos(a) * dist));
        scene.camera.lookAt(cam, me.pos.plus(me.rot.forward().times(6)));
        Env e = world.env;
        scene.drawBackdrop(e);
        scene.drawWorld(world);
        scene.drawEffects(world, null);
        ui.begin();
        float W = ui.w, H = ui.h, fade = Math.min(1, Math.min(k * 6, introT * 2.5f));
        ui.rect(0, 0, W, 30, 0x000000, 1);
        ui.rect(0, H - 30, W, 30, 0x000000, 1);
        ui.text(
                app.menus.inDaily
                        ? "DAILY PATROL  /  " + Daily.TWIST_NAMES[world.cfg.twist]
                        : MissionMap.missionLabel(app.missionIdx),
                W / 2,
                H * .62f,
                9,
                Ui.AMBER,
                fade,
                1);
        ui.text(world.mission.name, W / 2, H * .62f + 16, 20, Ui.INK, fade, 1);
        ui.text("COBALT SQUADRON", 16, H - 62, 8, Ui.COBALT, fade, 0);
        ui.text(e.name, 16, H - 49, 7, Ui.DIM, fade, 0);
        ui.text("TAP TO SKIP", W - 16, H - 20, 6.5f, Ui.DIM, 1, 2);
        ui.end();
        if (introT <= 0) {
            scene.camera.snap(me);
            plat.recenterTilt();
        }
    }

    // ---- A kill ----

    /** Notes where something died, in case it deserves the camera. */
    void filmKill(Event e, String text, boolean ace, boolean capital) {
        // Already filming: stay on that wreck.
        if ((finishT > 0 || camT > 0 && world.state == World.RUNNING) && !capital) {
            return;
        }
        // Nor does anyone caught in a dreadnought's blast take the camera from it.
        if (camBig && !capital && app.time - lastKillAt < 4) {
            return;
        }
        camText = text;
        lastKillAt = app.time;
        camAt.set(e.x, e.y, e.z);
        camBig = capital;
        if (prefs.killCam
                && app.net.host == null
                && app.net.client == null
                && (ace || capital)
                && world.state == World.RUNNING) {
            camT = camLen = capital ? 2.6f : 1.25f;
        }
    }

    /** A slow swing around the wreck, with the player's ship somewhere behind it. */
    void killCamera() {
        V3 at = camAt, from = me.pos.minus(at);
        float d = camBig ? 900 : 84;
        double a = Math.atan2(from.x, from.z) + 2.6 + app.time * .25;
        if (camBig && world.dreadnought.hull() != null) {
            // Broadside, on the player's side of it, to see it come apart.
            V3 side = world.dreadnought.hull().rot.right();
            a = Math.atan2(side.x, side.z) + (side.dot(from) < 0 ? Math.PI : 0) + .35 * Math.sin(app.time * .5);
        }
        V3 p = at.plus(new V3((float) Math.sin(a) * d, d * .32f, (float) Math.cos(a) * d));
        Body cap = world.dreadnought.hull();
        // Not from inside a hull
        if (!camBig && cap != null && cap.alive) {
            for (int i = 0; i < 12 && world.collisions.hullTouch(cap, p, 8) != null; i++) {
                p.y += 35;
            }
        }
        if (world.env.ground) {
            p.y = Math.max(p.y, world.height(p.x, p.z) + 14);
        }
        scene.camera.lookAt(p, at);
    }

    // ---- How you got shot down ----

    /** Shows your last three seconds, from behind whoever got you, while you wait to fly again. */
    boolean replaying(float dt) {
        if (me.alive || diedAt < 0 || !prefs.killCam) {
            replayT = -1;
            if (me.alive) {
                diedAt = -1;
            }
            return false;
        }
        // Watch the explosion first.
        if (replay.count < diedAt + 45) {
            return false;
        }
        if (replayT < 0) {
            replayT = 0;
        } else {
            replayT += dt;
        }
        for (Touch t : touches) {
            if (t.fresh) {
                diedAt = -1;
            }
        }
        if (diedAt < 0
                || replayT * 60 >= REPLAY_BEFORE + REPLAY_AFTER
                || !replay.has(diedAt - REPLAY_BEFORE + (int) (replayT * 60))) {
            diedAt = -1;
            return false;
        }
        return true;
    }

    /** Behind whoever shot you down, looking past them at you. */
    void replayCamera() {
        Ship k = killerId >= 0 && killerId < world.ships.size() && killerId != me.id ? world.ships.get(killerId) : null;
        V3 at = me.pos, p;
        if (k != null && k.alive && k.pos.dist(at) > 12) {
            V3 to = at.minus(k.pos).norm(), side = to.cross(new V3(0, 1, 0)).norm();
            p = k.pos.minus(to.times(24)).plus(new V3(0, 6, 0)).plus(side.times(5));
        } else {
            p = at.minus(me.rot.forward().times(34))
                    .plus(new V3(0, 13, 0))
                    .plus(me.rot.right().times(12));
        }
        if (world.env.ground) {
            p.y = Math.max(p.y, world.height(p.x, p.z) + 8);
        }
        scene.camera.lookAt(p, at);
    }

    // ---- The end of the match ----

    /** Once the match is decided: a look at the last blow, and then the score sheet. */
    void watchForTheEnd(float dt) {
        if (world.state == World.RUNNING) {
            // A late word from the last match is not the end of this one.
            finishT = -1;
            return;
        }
        if (finishT < 0) {
            float since = app.time - lastKillAt;
            finishT = !prefs.killCam ? 0 : camBig && since < .5f ? 3.2f : 1.5f;
            camT = 0;
            endDeaths = me.deaths;
            endHull = me.hull;
            app.end.endTime = world.tick / 60f;
            if (since > .5f) {
                camAt.set(me.pos);
                camBig = false;
                camText = "";
            }
        }
        finishT -= dt;
        if (finishT <= 0) {
            app.end.endMatch();
        }
    }

    /** The time left for a look at a wreck. A tap ends it. */
    void countDown(float dt) {
        if (camT <= 0) {
            return;
        }
        camT -= dt;
        for (Touch t : touches) {
            if (t.fresh && camT < camLen - .35f) {
                camT = 0;
            }
        }
        if (camT <= 0) {
            scene.camera.snap(me);
        }
    }
}
