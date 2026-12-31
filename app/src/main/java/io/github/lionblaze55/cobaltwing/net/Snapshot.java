package io.github.lionblaze55.cobaltwing.net;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Dreadnought;
import io.github.lionblaze55.cobaltwing.core.Event;
import io.github.lionblaze55.cobaltwing.core.Flight;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.MatchSetup;
import io.github.lionblaze55.cobaltwing.core.Missile;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.Remark;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;

/**
 * The state of the match as it goes over the air, twenty times a second. Everything here comes in pairs: what one
 * method writes, the other reads in the same order.
 */
final class Snapshot {
    private int lastEvent;
    private final ArrayList<Event> pending = new ArrayList<>();

    /** The host's clock when the last one was sent. */
    int tick;

    // ---- The whole of it ----

    /** A new match counts its events from the start. */
    void reset() {
        lastEvent = 0;
        tick = 0;
    }

    /** Everything a guest has to know about the match right now. read takes it in the same order. */
    static void write(ByteBuffer b, World w) {
        b.putInt(w.tick)
                .put((byte) w.state)
                .putShort((short) w.score[0])
                .putShort((short) w.score[1])
                .putShort((short) w.wave);
        b.putFloat(w.timeLeft);
        b.put((byte) w.flags.carrier[0]).put((byte) w.flags.carrier[1]);
        for (int f = 0; f < 2; f++) {
            b.putFloat(w.flags.pos[f].x).putFloat(w.flags.pos[f].y).putFloat(w.flags.pos[f].z);
        }
        int nShips = 0;
        for (Ship s : w.ships) {
            if (s.active) {
                nShips++;
            }
        }
        b.put((byte) nShips);
        for (Ship s : w.ships) {
            if (s.active) {
                writeShip(b, s);
            }
        }
        writeMissiles(b, w);
        writeBodies(b, w);
        for (int t = 0; t < 2; t++) {
            b.put((byte) w.orders.given[t]).put((byte) w.orders.by[t]).putShort((short) w.orders.target[t]);
        }
        if (w.cfg.mode == World.MODE_SURVIVAL) {
            writeUpgrades(b, w);
        }
        writeEvents(b, w);
    }

    /** The other end of write. myShip is the one that is steered here. */
    void read(ByteBuffer b, World w, int myShip) {
        tick = b.getInt();
        w.state = b.get();
        w.score[0] = b.getShort();
        w.score[1] = b.getShort();
        w.wave = b.getShort();
        w.timeLeft = b.getFloat();
        w.flags.carrier[0] = b.get();
        w.flags.carrier[1] = b.get();
        for (int f = 0; f < 2; f++) {
            w.flags.pos[f].set(b.getFloat(), b.getFloat(), b.getFloat());
        }
        int n = b.get() & 255;
        for (int i = 0; i < n; i++) {
            readShip(b, w, myShip);
        }
        readMissiles(b, w);
        readBodies(b, w);
        for (int t = 0; t < 2; t++) {
            w.orders.given[t] = b.get();
            w.orders.by[t] = b.get();
            w.orders.target[t] = b.getShort();
        }
        if (w.cfg.mode == World.MODE_SURVIVAL) {
            readUpgrades(b, w);
        }
        readEvents(b, w);
    }

    // ---- Ships ----

    /** Numbers are squeezed: a turn into 16 bits, parts of 1 into hundredths. */
    private static void writeShip(ByteBuffer b, Ship s) {
        int flags = (s.alive ? 1 : 0) | (s.cloaked() ? 2 : 0) | (s.boosting ? 4 : 0) | (s.ace ? 8 : 0);
        b.put((byte) s.id).put((byte) flags).put((byte) s.loadout.ship);
        b.putFloat(s.pos.x).putFloat(s.pos.y).putFloat(s.pos.z);
        b.putShort((short) (s.rot.x * 32767))
                .putShort((short) (s.rot.y * 32767))
                .putShort((short) (s.rot.z * 32767))
                .putShort((short) (s.rot.w * 32767));
        b.putShort((short) s.vel.x).putShort((short) s.vel.y).putShort((short) s.vel.z);
        b.putShort((short) s.hull).putShort((short) s.shield);
        b.put((byte) s.ammo)
                .put((byte) s.evades)
                .put((byte) s.batteries)
                .put((byte) (s.fuel * 100))
                .put((byte) (s.reload * 5))
                .put((byte) (s.heat * 100))
                .put((byte) Math.ceil(s.ventT * 25));
        b.putShort((short) s.target).put((byte) (s.lockT * 100));
        b.putShort((short) s.kills).putShort((short) s.deaths).put((byte) (s.respawnT * 10));
        b.put((byte) Math.max(0, s.cloakCd)).put((byte) Math.min(100, s.charge * 50));
    }

    /** All of it is read first, so that a ship that isn't known here doesn't upset the rest. */
    private static void readShip(ByteBuffer b, World w, int myShip) {
        int id = b.get() & 255;
        Ship s = id < w.ships.size() ? w.ships.get(id) : null;
        int flags = b.get();
        int cls = b.get();
        float x = b.getFloat(), y = b.getFloat(), z = b.getFloat();
        Quat q = new Quat(b.getShort() / 32767f, b.getShort() / 32767f, b.getShort() / 32767f, b.getShort() / 32767f)
                .normalize();
        float vx = b.getShort(), vy = b.getShort(), vz = b.getShort();
        float hull = b.getShort(), shield = b.getShort();
        int ammo = b.get(), ev = b.get(), bat = b.get();
        float fuel = b.get() / 100f, reload = b.get() / 5f, heat = b.get() / 100f, vent = b.get() / 25f;
        int target = b.getShort();
        float lock = b.get() / 100f;
        int kills = b.getShort(), deaths = b.getShort();
        float respawn = (b.get() & 255) / 10f;
        float cloakCd = b.get(), charge = b.get() / 50f;
        if (s == null) {
            return;
        }
        if (s.loadout.ship != cls) {
            s.setLoadout(new Loadout(cls, Gun.PULSE, Secondary.MISSILE));
        }
        boolean wasAlive = s.alive;
        s.active = true;
        s.alive = (flags & 1) != 0;
        s.cloakT = (flags & 2) != 0 ? 1 : 0;
        s.boosting = (flags & 4) != 0;
        s.ace = (flags & 8) != 0;
        if (hull < s.hull || shield < s.shield - 1) {
            s.hitFlash = 1;
        }
        s.hull = hull;
        s.shield = shield;
        s.ammo = ammo;
        s.evades = ev;
        s.batteries = bat;
        s.fuel = fuel;
        s.reload = reload;
        s.heat = heat;
        // It runs smoothly here in between.
        if (vent == 0 || Math.abs(vent - s.ventT) > .15f) {
            s.ventT = vent;
        }
        s.target = target;
        s.lockT = lock;
        s.kills = kills;
        s.deaths = deaths;
        s.respawnT = respawn;
        s.cloakCd = cloakCd;
        if (id != myShip || !s.alive) {
            s.charge = charge;
        }
        s.netPos.set(x, y, z);
        s.netVel.set(vx, vy, vz);
        s.netRot.set(q);
        if (s.alive && !wasAlive) { // Just spawned: jump there instead of sliding across the map.
            s.pos.set(x, y, z);
            s.vel.set(vx, vy, vz);
            s.rot.set(q);
            syncFlightAngles(s, q);
        }
        if (id == myShip) {
            // Own ship is predicted locally. Pull it toward the host's answer, harder as the error grows.
            float err = s.pos.dist(s.netPos);
            if (err > 120) {
                s.pos.set(s.netPos);
                s.vel.set(s.netVel);
                s.rot.set(q);
                syncFlightAngles(s, q);
            } else {
                s.pos.lerpTo(s.netPos.plus(s.netVel.times(.03f)), Math.min(.5f, .08f + err * .004f));
            }
        }
    }

    /** Works out climb and heading again from how the ship is turned. */
    private static void syncFlightAngles(Ship s, Quat q) {
        Flight.level(s, q);
        s.bank = 0;
        // That much is only its bank.
        if (Math.abs(s.over) < 1.4f) {
            s.over = 0;
        }
    }

    // ---- Missiles and everything else that flies ----

    /** The first dozen will do. */
    private static void writeMissiles(ByteBuffer b, World w) {
        int nm = Math.min(w.missiles.size(), 12);
        b.put((byte) nm);
        for (int i = 0; i < nm; i++) {
            Missile m = w.missiles.get(i);
            b.putShort((short) m.id).put((byte) m.kind).put((byte) m.team).putShort((short) m.target);
            b.putFloat(m.pos.x).putFloat(m.pos.y).putFloat(m.pos.z);
            b.putShort((short) m.vel.x).putShort((short) m.vel.y).putShort((short) m.vel.z);
        }
    }

    /** Keeps the ones that were already flying, so that they move smoothly. */
    private static void readMissiles(ByteBuffer b, World w) {
        int nm = b.get() & 255;
        ArrayList<Missile> old = new ArrayList<>(w.missiles);
        w.missiles.clear();
        for (int i = 0; i < nm; i++) {
            int id = b.getShort() & 0xffff;
            int kind = b.get(), team = b.get(), target = b.getShort();
            V3 pos = new V3(b.getFloat(), b.getFloat(), b.getFloat());
            V3 vel = new V3(b.getShort(), b.getShort(), b.getShort());
            Missile m = null;
            for (Missile o : old) {
                if (o.id == id) {
                    m = o;
                    break;
                }
            }
            if (m == null) {
                m = new Missile();
                m.id = id;
                m.pos.set(pos);
            }
            m.kind = kind;
            m.team = team;
            m.target = target;
            m.netPos.set(pos);
            m.vel.set(vel);
            m.life = 5;
            w.missiles.add(m);
        }
    }

    /** Only what is left of them. All but the dreadnought are where they were put. */
    private static void writeBodies(ByteBuffer b, World w) {
        b.put((byte) w.bodies.size());
        for (Body o : w.bodies) {
            b.putShort((short) (o.alive ? Math.ceil(o.hp) : -1));
            if (o.kind == Body.CAPITAL) {
                b.putFloat(o.pos.x).putFloat(o.pos.y).putFloat(o.pos.z).putFloat(o.yaw);
            }
        }
    }

    /** Also says over the radio what happened to the dreadnought, since the host's radio isn't sent. */
    private static void readBodies(ByteBuffer b, World w) {
        int nb = b.get() & 255;
        for (int i = 0; i < nb && i < w.bodies.size(); i++) {
            int hp = b.getShort();
            Body o = w.bodies.get(i);
            if (o.kind == Body.CAPITAL && !o.alive && hp >= 0) {
                o.dyingT = -1;
                o.arriveT = Dreadnought.ARRIVE;
                w.comm("VARGA: Dreadnought! Take out its engines and the reactor shield drops. Then hit the"
                        + " reactor, at the end of the trench.");
            }
            if (o.kind == Body.REACTOR && o.alive && hp < 0 && o.parent >= 0 && w.bodies.get(o.parent).alive) {
                w.bodies.get(o.parent).dyingT = 6;
                w.comm("VARGA: Reactor breach! She's going up. Get clear!");
            }
            o.alive = hp >= 0;
            o.hp = Math.max(0, hp);
            if (o.kind == Body.CAPITAL) {
                V3 at = new V3(b.getFloat(), b.getFloat(), b.getFloat());
                o.yaw = b.getFloat();
                if (at.dist(o.pos) > 40) {
                    o.pos.set(at);
                } else {
                    o.pos.lerpTo(at, .2f);
                }
            }
        }
    }

    // ---- Survival upgrades ----

    /** Which upgrades each person has taken, three bits for each. */
    private static void writeUpgrades(ByteBuffer b, World w) {
        b.putFloat(w.waveDelay);
        for (Ship s : w.ships) {
            if (s.human) {
                b.put((byte) s.id).putInt(packPerks(s)).putShort((short) s.perkWave);
            }
        }
        b.put((byte) -1);
    }

    /** The other end of writeUpgrades. */
    private static void readUpgrades(ByteBuffer b, World w) {
        w.waveDelay = b.getFloat();
        for (int id = b.get(); id >= 0; id = b.get()) {
            int v = b.getInt(), pw = b.getShort();
            if (id >= w.ships.size()) {
                continue;
            }
            Ship s = w.ships.get(id);
            boolean changed = false;
            for (int k = 0; k < s.perks.length; k++) {
                int x = v >> (k * 3) & 7;
                if (s.perks[k] != x) {
                    s.perks[k] = x;
                    changed = true;
                }
            }
            s.perkWave = pw;
            if (changed) {
                s.refit();
            }
        }
    }

    /** Three bits for each upgrade. */
    private static int packPerks(Ship s) {
        int v = 0;
        for (int k = 0; k < s.perks.length; k++) {
            v |= (s.perks[k] & 7) << (k * 3);
        }
        return v;
    }

    // ---- Events ----

    /** The last few events. Each goes out in several snapshots, in case one is lost. */
    private static void writeEvents(ByteBuffer b, World w) {
        int nPos = b.position();
        b.put((byte) 0);
        int count = 0;
        for (int i = w.events.size() - 1; i >= 0 && count < 40 && b.position() < Protocol.MTU - 40; i--) {
            Event e = w.events.get(i);
            if (w.eventSeq - e.seq > 64) {
                break;
            }
            b.putInt(e.seq).put((byte) e.type).putShort((short) e.a).putShort((short) e.b);
            b.putFloat(e.x).putFloat(e.y).putFloat(e.z);
            b.putShort((short) e.vx).putShort((short) e.vy).putShort((short) e.vz);
            count++;
        }
        b.put(nPos, (byte) count);
    }

    /** Each event comes several times. Only new ones count. */
    private void readEvents(ByteBuffer b, World w) {
        int ne = b.get() & 255;
        pending.clear();
        for (int i = 0; i < ne; i++) {
            Event e = new Event();
            e.seq = b.getInt();
            e.type = b.get();
            e.a = b.getShort();
            e.b = b.getShort();
            e.x = b.getFloat();
            e.y = b.getFloat();
            e.z = b.getFloat();
            e.vx = b.getShort();
            e.vy = b.getShort();
            e.vz = b.getShort();
            if (e.seq > lastEvent) {
                pending.add(e);
            }
        }
        pending.sort(Comparator.comparingInt((Event e) -> e.seq));
        for (Event e : pending) {
            w.applyRemoteEvent(e);
            lastEvent = e.seq;
            w.eventSeq = e.seq;
        }
    }

    // ---- The table after the match ----

    /** What each pilot did in the match, for the table after it. */
    static void writeRecords(ByteBuffer b, World world) {
        int at = b.position(), n = 0;
        b.put((byte) 0);
        for (Ship s : world.ships) {
            if (s.active && s.id < MatchSetup.MAX_SHIPS) {
                n++;
                b.put((byte) s.id)
                        .putInt((int) s.dealt)
                        .putInt(s.shots)
                        .putInt(s.hits)
                        .put((byte) s.bestStreak)
                        .putShort((short) s.goals)
                        .put((byte) s.remark.ordinal())
                        .putShort((short) s.remarkN)
                        .put((byte) s.remarkWho);
            }
        }
        b.put(at, (byte) n);
    }

    /** The other end of writeRecords. */
    static void readRecords(ByteBuffer b, World world) {
        int pilots = b.get() & 255;
        for (int i = 0; i < pilots; i++) {
            int id = b.get() & 255,
                    dealt = b.getInt(),
                    shots = b.getInt(),
                    hits = b.getInt(),
                    best = b.get(),
                    goals = b.getShort(),
                    remark = b.get(),
                    n = b.getShort(),
                    who = b.get();
            if (id >= world.ships.size()) {
                continue;
            }
            Ship s = world.ships.get(id);
            s.dealt = dealt;
            s.shots = shots;
            s.hits = hits;
            s.bestStreak = best;
            s.goals = goals;
            Remark[] all = Remark.values();
            s.remark = remark >= 0 && remark < all.length ? all[remark] : Remark.NONE;
            s.remarkN = n;
            s.remarkWho = who;
        }
    }
}
