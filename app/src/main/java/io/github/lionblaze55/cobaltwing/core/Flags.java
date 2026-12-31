package io.github.lionblaze55.cobaltwing.core;

/** Capture the flag. */
public final class Flags {
    private final World world;
    public final int[] carrier = {-1, -1};
    public final V3[] pos = {new V3(), new V3()}, base = {new V3(), new V3()};

    Flags(World world) {
        this.world = world;
    }

    /** Takes, returns or captures a flag, if the ship is close enough to one. */
    void ship(Ship s) {
        int enemyFlag = 1 - s.team, own = s.team;
        if (carrier[enemyFlag] < 0 && s.pos.dist(pos[enemyFlag]) < 28) {
            carrier[enemyFlag] = s.id;
            s.cloakT = 0;
            world.emit(Event.FLAG, s.id, 0, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
        }
        if (carrier[own] < 0 && s.pos.dist(pos[own]) < 28 && pos[own].dist(base[own]) > 1) {
            pos[own].set(base[own]);
            world.emit(Event.FLAG, s.id, 1, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
        }
        if (carrier[enemyFlag] == s.id && s.pos.dist(base[own]) < 34 && pos[own].dist(base[own]) < 1) {
            carrier[enemyFlag] = -1;
            pos[enemyFlag].set(base[enemyFlag]);
            world.score[s.team]++;
            s.goals++;
            world.emit(Event.FLAG, s.id, 2, s.pos.x, s.pos.y, s.pos.z, 0, 0, 0);
        }
    }

    void step() {
        for (int f = 0; f < 2; f++) {
            if (carrier[f] >= 0) {
                pos[f].set(world.ships.get(carrier[f]).pos);
            }
        }
    }

    void drop(Ship s) {
        for (int f = 0; f < 2; f++) {
            if (carrier[f] == s.id) {
                carrier[f] = -1;
            }
        }
    }
}
