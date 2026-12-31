package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Mission;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.render.Ui;
import io.github.lionblaze55.cobaltwing.sound.Sound;

/** Turn back: the warning near the edge of the combat zone. */
final class ZoneWarning extends Part {
    boolean near, taught;

    ZoneWarning(App a) {
        super(a);
    }

    @Override
    void begin() {
        taught = false;
    }

    /**
     * Says the edge of the combat zone is coming before the ship reaches it, with the distance, and points an
     * arrow back toward the middle. The edge is solid, so it turns red for a moment after a crash into it. In free
     * flight and the tutorials, Varga explains it the first time.
     */
    void draw() {
        if (!me.alive) {
            near = false;
            return;
        }
        float W = ui.w, H = ui.h;
        boolean hit = me.boundaryT > 0;
        float[] lim = world.collisions.zone(), p = {me.pos.x, me.pos.y, me.pos.z}, v = {me.vel.x, me.vel.y, me.vel.z};
        float soonest = 99, dist = 0;
        for (int axis = 0; axis < 3; axis++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                if (axis == 1 && sign < 0 && world.env.ground) {
                    continue;
                }
                float d = lim[axis] - sign * p[axis], closing = sign * v[axis];
                if (d > 0 && closing > 8 && d / closing < soonest) {
                    soonest = d / closing;
                    dist = d;
                }
            }
        }
        boolean soon = soonest < 3.2f;
        if (soon && !near) {
            synth.play(Sound.EDGE, .7f);
        }
        near = soon;
        if (!near && !hit) {
            return;
        }
        if (!taught
                && world.mission != null
                && !app.menus.inDaily
                && app.missionIdx < Mission.FIRST
                && app.net.host == null
                && app.net.client == null) {
            taught = true;
            app.hud.comms.queue.add(
                    0,
                    "VARGA: That grid is the edge of the combat zone, and it is solid. Turn the way the arrow points.");
        }
        String msg = hit ? "HIT THE ZONE EDGE" : "ZONE EDGE " + (int) (dist / 10) * 10 + "M   TURN BACK";
        float ny = app.hud.noticeY;
        app.hud.notice(
                msg, 10, hit ? Ui.RED : Ui.AMBER, hit || soonest > 1.2f || ((int) (app.time * 7)) % 2 == 0 ? 1 : 0);
        // The arrow beside the message points at the middle of the zone. Up here it never covers the ship.
        V3 to = new V3(-me.pos.x, (world.env.ground ? world.height(0, 0) + 200 : 0) - me.pos.y, -me.pos.z);
        float x = to.dot(scene.camera.right), y = to.dot(scene.camera.up), l = (float) Math.sqrt(x * x + y * y);
        // Already pointing at it.
        if (l < 1 || to.dot(scene.camera.forward) > .96f * to.len()) {
            return;
        }
        x /= l;
        y /= l;
        float cx = W / 2 - Ui.textW(msg, 10) / 2 - 22, cy = ny + 5, s = 8;
        if (ui.outline > 0) {
            ui.disc(cx, cy, 14, 0x040A14, .5f);
        }
        ui.quad(
                cx + x * s * 1.5f,
                cy - y * s * 1.5f,
                cx - x * s + y * s,
                cy + y * s + x * s,
                cx - x * s * .3f,
                cy + y * s * .3f,
                cx - x * s - y * s,
                cy + y * s - x * s,
                hit ? Ui.RED : Ui.AMBER,
                1);
    }
}
