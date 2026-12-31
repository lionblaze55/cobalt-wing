package io.github.lionblaze55.cobaltwing.net;

import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.core.Config;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.Slot;
import io.github.lionblaze55.cobaltwing.core.World;
import java.nio.ByteBuffer;
import java.util.ArrayList;

/** What the host tells its guests about the match being set up. */
public final class Lobby {
    public int mode = World.MODE_TDM, env = Env.ORBIT, bots, phase, matchNo, scoreLimit = 15;
    public long seed = 1;
    public final ArrayList<String> names = new ArrayList<>();

    /** Who flies where. In the lobby it shows the seats as they are now. */
    public ArrayList<Slot> roster = new ArrayList<>();

    /** read has to take these in the same order. */
    void write(ByteBuffer b) {
        b.put((byte) mode)
                .put((byte) env)
                .put((byte) bots)
                .put((byte) phase)
                .put((byte) matchNo)
                .put((byte) scoreLimit)
                .putLong(seed);
        b.put((byte) names.size());
        for (String n : names) {
            Protocol.putString(b, n);
        }
        b.put((byte) roster.size());
        for (Slot s : roster) {
            Protocol.putString(b, s.name);
            b.put((byte) s.team);
            b.put((byte) (s.bot ? 1 | s.skill + 1 << 1 : 0));
            Protocol.putString(b, s.loadout.encode());
        }
    }

    /** The other end of write. */
    void read(ByteBuffer b) {
        mode = b.get();
        env = b.get();
        bots = b.get();
        phase = b.get();
        matchNo = b.get() & 255;
        scoreLimit = b.get();
        seed = b.getLong();
        names.clear();
        int people = b.get();
        for (int i = 0; i < people; i++) {
            names.add(Protocol.getString(b));
        }
        roster.clear();
        int seats = b.get();
        for (int i = 0; i < seats; i++) {
            String name = Protocol.getString(b);
            int team = b.get(), kind = b.get();
            Slot s = new Slot(name, team, Loadout.decode(Protocol.getString(b)), kind != 0);
            if (s.bot) {
                s.skill = Math.min(2, (kind >> 1) - 1);
            }
            roster.add(s);
        }
    }

    /** A guest's copy of the match. */
    World world() {
        Config c = new Config();
        c.mode = mode;
        c.env = env;
        c.seed = seed;
        c.scoreLimit = scoreLimit;
        c.roster = roster;
        return new World(c, false);
    }
}
