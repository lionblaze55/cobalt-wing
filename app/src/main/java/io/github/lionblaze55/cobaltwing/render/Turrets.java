package io.github.lionblaze55.cobaltwing.render;

import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;

/** Turns the guns of stations and dreadnoughts toward the closest ship they could shoot at. */
final class Turrets {
    private final Scene scene;
    Gfx.Mesh mesh;
    private final float[] yaw = new float[64];

    Turrets(Scene scene) {
        this.scene = scene;
    }

    /** The hull's guns follow the closest ship they could shoot at. */
    Quat onHull(World w, Body b, int slot) {
        Body h = w.bodies.get(b.parent);
        boolean under = b.local.y < -20;
        Quat base = under ? h.rot.mul(Quat.axis(0, 0, 1, (float) Math.PI)) : h.rot;
        return base.mul(Quat.axis(0, 1, 0, aim(w, b, slot)));
    }

    /** Turns a turret toward the closest ship it could shoot at. Returns how far around it stands now. */
    float aim(World w, Body b, int slot) {
        Body h = b.parent >= 0 ? w.bodies.get(b.parent) : null;
        boolean under = h != null && b.local.y < -20;
        Ship best = null;
        float bd = 900 * 900;
        for (int i = 0; i < w.ships.size(); i++) {
            Ship s = w.ships.get(i);
            if (!s.alive || !s.active || s.team == b.team || s.cloaked()) {
                continue;
            }
            float d = s.pos.dist2(b.pos);
            if (d < bd) {
                bd = d;
                best = s;
            }
        }
        float want = 0;
        if (best != null && (h == null || h.alive && h.dyingT < 0)) {
            V3 q = best.pos.minus(b.pos);
            if (h != null) {
                q = h.rot.conj().rot(q);
            }
            want = (float) Math.atan2(under ? q.x : -q.x, -q.z);
        }
        slot &= 63;
        float turn = want - yaw[slot];
        turn -= (float) (Math.round(turn / (2 * Math.PI)) * 2 * Math.PI);
        yaw[slot] += turn * Math.min(1, scene.frameDt * 3);
        return yaw[slot];
    }
}
