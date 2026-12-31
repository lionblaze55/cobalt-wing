package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;

/**
 * Smooth drawing. The simulation runs at a fixed 60 steps per second. On a faster screen each frame is drawn part way
 * between the last two steps: positions are moved back for drawing, then put back before the next step.
 */
final class Smoother {
    // The simulation runs at a fixed 60 steps per second. On a faster screen each frame is drawn part way between
    // the last two steps: positions are moved back for drawing, then put back before the next step.
    private float[] prevShip = new float[0], held = new float[0];
    private int prevCount, heldShips, heldBolts, heldMissiles, heldBodies;
    private World prevWorld, heldWorld;
    private final Quat blendQ = new Quat();

    /** Call before every step. */
    void rememberShips(World world) {
        int n = world.ships.size();
        if (prevShip.length < n * 7) {
            prevShip = new float[n * 7];
        }
        for (int i = 0; i < n; i++) {
            Ship s = world.ships.get(i);
            int k = i * 7;
            prevShip[k] = s.pos.x;
            prevShip[k + 1] = s.pos.y;
            prevShip[k + 2] = s.pos.z;
            prevShip[k + 3] = s.rot.x;
            prevShip[k + 4] = s.rot.y;
            prevShip[k + 5] = s.rot.z;
            prevShip[k + 6] = s.rot.w;
        }
        prevWorld = world;
        prevCount = n;
    }

    /** Moves everything back for drawing. back is how much of a step to go back, 0 to 1. */
    void blendIn(World w, float back) {
        heldWorld = w;
        heldShips = w.ships.size();
        heldBolts = w.bolts.size();
        heldMissiles = w.missiles.size();
        heldBodies = w.bodies.size();
        int need = heldShips * 7 + (heldBolts + heldMissiles + heldBodies) * 3;
        if (held.length < need) {
            held = new float[need + 256];
        }
        int k = 0;
        for (int i = 0; i < heldShips; i++) {
            Ship s = w.ships.get(i);
            held[k++] = s.pos.x;
            held[k++] = s.pos.y;
            held[k++] = s.pos.z;
            held[k++] = s.rot.x;
            held[k++] = s.rot.y;
            held[k++] = s.rot.z;
            held[k++] = s.rot.w;
            if (prevWorld != w || i >= prevCount || !s.alive) {
                continue;
            }
            int p = i * 7;
            float dx = prevShip[p] - s.pos.x, dy = prevShip[p + 1] - s.pos.y, dz = prevShip[p + 2] - s.pos.z;
            // A respawn or a network correction: no blending across a jump.
            if (dx * dx + dy * dy + dz * dz > 30 * 30) {
                continue;
            }
            s.pos.x += dx * back;
            s.pos.y += dy * back;
            s.pos.z += dz * back;
            blendQ.x = prevShip[p + 3];
            blendQ.y = prevShip[p + 4];
            blendQ.z = prevShip[p + 5];
            blendQ.w = prevShip[p + 6];
            s.rot.nlerp(blendQ, back);
        }
        float t = -World.DT * back;
        for (int i = 0; i < heldBolts; i++) {
            V3 p = w.bolts.get(i).pos;
            held[k++] = p.x;
            held[k++] = p.y;
            held[k++] = p.z;
            p.addScaled(w.bolts.get(i).vel, t);
        }
        for (int i = 0; i < heldMissiles; i++) {
            V3 p = w.missiles.get(i).pos;
            held[k++] = p.x;
            held[k++] = p.y;
            held[k++] = p.z;
            p.addScaled(w.missiles.get(i).vel, t);
        }
        for (int i = 0; i < heldBodies; i++) {
            Body b = w.bodies.get(i);
            held[k++] = b.pos.x;
            held[k++] = b.pos.y;
            held[k++] = b.pos.z;
            if (b.alive) {
                b.pos.addScaled(b.vel, t);
            }
        }
    }

    /** Puts everything back to where blendIn found it. */
    void blendOut() {
        World w = heldWorld;
        heldWorld = null;
        if (w == null) {
            return;
        }
        int k = 0;
        for (int i = 0; i < heldShips; i++) {
            Ship s = w.ships.get(i);
            s.pos.x = held[k++];
            s.pos.y = held[k++];
            s.pos.z = held[k++];
            s.rot.x = held[k++];
            s.rot.y = held[k++];
            s.rot.z = held[k++];
            s.rot.w = held[k++];
        }
        for (int i = 0; i < heldBolts; i++) {
            V3 p = w.bolts.get(i).pos;
            p.x = held[k++];
            p.y = held[k++];
            p.z = held[k++];
        }
        for (int i = 0; i < heldMissiles; i++) {
            V3 p = w.missiles.get(i).pos;
            p.x = held[k++];
            p.y = held[k++];
            p.z = held[k++];
        }
        for (int i = 0; i < heldBodies; i++) {
            V3 p = w.bodies.get(i).pos;
            p.x = held[k++];
            p.y = held[k++];
            p.z = held[k++];
        }
    }
}
