package io.github.lionblaze55.cobaltwing.render;

import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.World;

/** Barrel rolls as they are drawn. The simulation only slides the ship sideways; an event starts the spin here. */
final class Rolls {
    private final float[] left = new float[64], side = new float[64];

    void start(int id, int dir) {
        if (id >= 0 && id < left.length) {
            left[id] = World.ROLL_TIME;
            side[id] = dir;
        }
    }

    void step(float dt) {
        for (int i = 0; i < left.length; i++) {
            if (left[i] > 0) {
                left[i] -= dt;
            }
        }
    }

    /** How far through its roll a ship is, from 0 to 1, or -1 when it is not rolling. */
    float phase(int id) {
        return id >= 0 && id < left.length && left[id] > 0 ? 1 - left[id] / World.ROLL_TIME : -1;
    }

    float dir(int id) {
        return side[id];
    }

    /** A ship's attitude as drawn: its real one, plus one full turn about the nose during a barrel roll. */
    Quat attitude(Ship s) {
        float p = phase(s.id);
        if (p < 0) {
            return s.rot;
        }
        float ease = p * p * (3 - 2 * p);
        return s.rot.mul(Quat.axis(0, 0, 1, -side[s.id] * 6.2832f * ease));
    }
}
