package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Bolt;
import io.github.lionblaze55.cobaltwing.core.Missile;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.World;
import java.util.ArrayList;

/**
 * Remembers the last few seconds of a match, step by step, so your last moments can be shown again. A frame is
 * drawn by putting the old positions into the live world, drawing it, and putting the present back.
 */
final class Replay {
    private static final int FRAMES = 420, MAX_BOLTS = 100, MAX_MISSILES = 12, SHIP = 10, SHOT = 8;
    private final Frame[] ring = new Frame[FRAMES];
    private final Frame live = new Frame();
    private final ArrayList<Bolt> heldBolts = new ArrayList<>(), pool = new ArrayList<>();
    private final ArrayList<Missile> heldMissiles = new ArrayList<>();
    /** How many steps have been recorded in this match. */
    int count;

    private static final class Frame {
        float[] ships = new float[0], bolts = new float[MAX_BOLTS * SHOT], missiles = new float[MAX_MISSILES * SHOT];
        int nShips, nBolts, nMissiles;
    }

    void clear() {
        count = 0;
    }

    void record(World w) {
        int i = count++ % FRAMES;
        if (ring[i] == null) {
            ring[i] = new Frame();
        }
        take(w, ring[i]);
    }

    boolean has(int step) {
        return step >= 0 && step < count && step > count - FRAMES;
    }

    /** Copies where everything is into a frame. */
    private static void take(World w, Frame f) {
        f.nShips = w.ships.size();
        if (f.ships.length < f.nShips * SHIP) {
            f.ships = new float[f.nShips * SHIP];
        }
        for (int i = 0, k = 0; i < f.nShips; i++) {
            Ship s = w.ships.get(i);
            f.ships[k++] = s.pos.x;
            f.ships[k++] = s.pos.y;
            f.ships[k++] = s.pos.z;
            f.ships[k++] = s.rot.x;
            f.ships[k++] = s.rot.y;
            f.ships[k++] = s.rot.z;
            f.ships[k++] = s.rot.w;
            f.ships[k++] = (s.alive ? 1 : 0) + (s.boosting ? 2 : 0) + (s.active ? 4 : 0);
            f.ships[k++] = s.hitFlash;
            f.ships[k++] = s.throttle;
        }
        f.nBolts = Math.min(MAX_BOLTS, w.bolts.size());
        for (int i = 0, k = 0; i < f.nBolts; i++) {
            Bolt b = w.bolts.get(w.bolts.size() - 1 - i);
            f.bolts[k++] = b.pos.x;
            f.bolts[k++] = b.pos.y;
            f.bolts[k++] = b.pos.z;
            f.bolts[k++] = b.vel.x;
            f.bolts[k++] = b.vel.y;
            f.bolts[k++] = b.vel.z;
            f.bolts[k++] = b.team;
            f.bolts[k++] = b.kind;
        }
        f.nMissiles = Math.min(MAX_MISSILES, w.missiles.size());
        for (int i = 0, k = 0; i < f.nMissiles; i++) {
            Missile m = w.missiles.get(i);
            f.missiles[k++] = m.pos.x;
            f.missiles[k++] = m.pos.y;
            f.missiles[k++] = m.pos.z;
            f.missiles[k++] = m.vel.x;
            f.missiles[k++] = m.vel.y;
            f.missiles[k++] = m.vel.z;
            f.missiles[k++] = m.team;
            f.missiles[k++] = m.kind;
        }
    }

    /** Puts the ships back to where they were in a frame. */
    private static void putShips(World w, Frame f) {
        for (int i = 0, k = 0; i < f.nShips && i < w.ships.size(); i++) {
            Ship s = w.ships.get(i);
            s.pos.set(f.ships[k], f.ships[k + 1], f.ships[k + 2]);
            s.rot.x = f.ships[k + 3];
            s.rot.y = f.ships[k + 4];
            s.rot.z = f.ships[k + 5];
            s.rot.w = f.ships[k + 6];
            int bits = (int) f.ships[k + 7];
            s.alive = (bits & 1) != 0;
            s.boosting = (bits & 2) != 0;
            s.active = (bits & 4) != 0;
            s.hitFlash = f.ships[k + 8];
            s.throttle = f.ships[k + 9];
            k += SHIP;
        }
    }

    /** Puts a remembered step into the world. Call end() after drawing. */
    void begin(World w, int step) {
        take(w, live);
        heldBolts.clear();
        heldBolts.addAll(w.bolts);
        heldMissiles.clear();
        heldMissiles.addAll(w.missiles);
        Frame f = ring[step % FRAMES];
        putShips(w, f);
        w.bolts.clear();
        w.missiles.clear();
        while (pool.size() < f.nBolts) {
            pool.add(new Bolt());
        }
        for (int i = 0, k = 0; i < f.nBolts; i++, k += SHOT) {
            Bolt b = pool.get(i);
            b.pos.set(f.bolts[k], f.bolts[k + 1], f.bolts[k + 2]);
            b.vel.set(f.bolts[k + 3], f.bolts[k + 4], f.bolts[k + 5]);
            b.team = (int) f.bolts[k + 6];
            b.kind = (int) f.bolts[k + 7];
            w.bolts.add(b);
        }
        for (int i = 0, k = 0; i < f.nMissiles; i++, k += SHOT) {
            Missile m = new Missile();
            m.pos.set(f.missiles[k], f.missiles[k + 1], f.missiles[k + 2]);
            m.vel.set(f.missiles[k + 3], f.missiles[k + 4], f.missiles[k + 5]);
            m.team = (int) f.missiles[k + 6];
            m.kind = (int) f.missiles[k + 7];
            m.target = -1;
            w.missiles.add(m);
        }
    }

    void end(World w) {
        putShips(w, live);
        w.bolts.clear();
        w.bolts.addAll(heldBolts);
        w.missiles.clear();
        w.missiles.addAll(heldMissiles);
    }
}
