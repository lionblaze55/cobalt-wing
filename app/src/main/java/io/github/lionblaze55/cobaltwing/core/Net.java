package io.github.lionblaze55.cobaltwing.core;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;

import io.github.lionblaze55.cobaltwing.core.Data.Loadout;
import io.github.lionblaze55.cobaltwing.core.MatchSetup.Seat;
import io.github.lionblaze55.cobaltwing.core.World.Body;
import io.github.lionblaze55.cobaltwing.core.World.Event;
import io.github.lionblaze55.cobaltwing.core.World.Missile;
import io.github.lionblaze55.cobaltwing.core.World.Ship;
import io.github.lionblaze55.cobaltwing.core.World.Slot;

/**
 * Peer-to-peer multiplayer over UDP on a local link (Wi-Fi Direct, phone hotspot or shared Wi-Fi).
 * No server and no internet: the phone that hosts runs the simulation and the others connect to it.
 *
 * The host is authoritative. Clients send stick input at 30 Hz and get world snapshots at 20 Hz. A client
 * predicts its own ship and smooths everyone else. Events (shots, explosions) are repeated in several
 * snapshots and de-duplicated by sequence number, so a dropped packet costs nothing.
 */
public final class Net {
    private Net() {}

    public static final int GAME_PORT = 47011, BEACON_PORT = 47012, MAX_HUMANS = 8, MAX_SHIPS = MatchSetup.MAX_SHIPS;
    private static final short MAGIC = (short) 0xC0B1;
    private static final byte VERSION = 9;
    private static final byte T_HELLO = 1, T_LOBBY = 2, T_INPUT = 3, T_SNAP = 4, T_BEACON = 5, T_BYE = 6, T_RESULT = 7, T_VOTE = 8;
    private static final int MTU = 1300;
    private static final float TIMEOUT = 6f;

    /** Test hook: fraction of incoming packets to drop. */
    public static volatile float testDropRate = 0;

    private static final class Packet { final SocketAddress from; final ByteBuffer data; Packet(SocketAddress f, ByteBuffer d) { from = f; data = d; } }

    /** A UDP socket with a background reader. Packets are handled on the game thread. */
    private static final class Link {
        final DatagramSocket sock;
        final ConcurrentLinkedQueue<Packet> in = new ConcurrentLinkedQueue<>();
        final Random dropRng = new Random();
        volatile boolean open = true;
        Link(int port) throws IOException {
            sock = port > 0 ? new DatagramSocket(null) : new DatagramSocket();
            if (port > 0) { sock.setReuseAddress(true); sock.bind(new InetSocketAddress(port)); }
            sock.setBroadcast(true);
            Thread t = new Thread(new Runnable() { @Override public void run() { read(); } }, "cw-net");
            t.setDaemon(true);
            t.start();
        }
        private void read() {
            byte[] buf = new byte[2048];
            while (open) {
                try {
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    sock.receive(p);
                    if (testDropRate > 0 && dropRng.nextFloat() < testDropRate) continue;
                    if (in.size() > 512) in.poll();
                    in.add(new Packet(p.getSocketAddress(), ByteBuffer.wrap(Arrays.copyOf(p.getData(), p.getLength()))));
                } catch (IOException e) { if (!open) return; }
            }
        }
        void send(ByteBuffer b, SocketAddress to) {
            try { sock.send(new DatagramPacket(b.array(), b.position(), to)); } catch (IOException | RuntimeException e) { /* Link hiccup: UDP is best effort. */ }
        }
        void close() { open = false; sock.close(); }
    }

    private static ByteBuffer begin(byte type) {
        ByteBuffer b = ByteBuffer.allocate(MTU + 300);
        b.putShort(MAGIC); b.put(VERSION); b.put(type);
        return b;
    }
    private static byte header(ByteBuffer b) {
        if (b.remaining() < 4 || b.getShort() != MAGIC || b.get() != VERSION) return 0;
        return b.get();
    }
    private static void putStr(ByteBuffer b, String s) {
        byte[] d = s.getBytes(StandardCharsets.UTF_8);
        int n = Math.min(d.length, 60);
        b.put((byte) n); b.put(d, 0, n);
    }
    private static String getStr(ByteBuffer b) {
        int n = b.get() & 255; byte[] d = new byte[n]; b.get(d);
        return new String(d, StandardCharsets.UTF_8);
    }
    private static String cleanName(String s) {
        String t = s == null ? "" : s.replaceAll("[^A-Za-z0-9 _\\-]", "").trim().toUpperCase(java.util.Locale.ROOT);
        if (t.isEmpty()) t = "PILOT";
        return t.length() > 12 ? t.substring(0, 12) : t;
    }

    // ---- Lobby settings shared by both ends -----------------------------------------------
    public static final class Lobby {
        public int mode = World.MODE_TDM, env = Data.E_ORBIT, bots, phase, matchNo, scoreLimit = 15;
        public long seed = 1;
        public final ArrayList<String> names = new ArrayList<>();
        /** Who flies where. In the lobby it shows the seats as they are now. */
        public ArrayList<Slot> roster = new ArrayList<>();
    }

    private static void writeLobby(ByteBuffer b, Lobby l) {
        b.put((byte) l.mode).put((byte) l.env).put((byte) l.bots).put((byte) l.phase).put((byte) l.matchNo).put((byte) l.scoreLimit).putLong(l.seed);
        b.put((byte) l.names.size());
        for (String n : l.names) putStr(b, n);
        b.put((byte) l.roster.size());
        for (Slot s : l.roster) {
            putStr(b, s.name); b.put((byte) s.team); b.put((byte) (s.bot ? 1 | s.skill + 1 << 1 : 0)); putStr(b, s.loadout.encode());
        }
    }
    private static void readLobby(ByteBuffer b, Lobby l) {
        l.mode = b.get(); l.env = b.get(); l.bots = b.get(); l.phase = b.get(); l.matchNo = b.get() & 255; l.scoreLimit = b.get(); l.seed = b.getLong();
        l.names.clear();
        int n = b.get();
        for (int i = 0; i < n; i++) l.names.add(getStr(b));
        l.roster.clear();
        int r = b.get();
        for (int i = 0; i < r; i++) {
            String name = getStr(b); int team = b.get(), kind = b.get();
            Slot s = new Slot(name, team, Loadout.decode(getStr(b)), kind != 0); if (s.bot) s.skill = Math.min(2, (kind >> 1) - 1);
            l.roster.add(s);
        }
    }

    /** How many of this many people it takes for a rematch: more than half. */
    public static int votesNeeded(int people) { return people / 2 + 1; }

    /** A guest's copy of the match. */
    private static World buildWorld(Lobby l) {
        World.Config c = new World.Config();
        c.mode = l.mode; c.env = l.env; c.seed = l.seed; c.scoreLimit = l.scoreLimit; c.roster = l.roster;
        return new World(c, false);
    }

    // ---- Host -----------------------------------------------------------------------------
    public static final class Host {
        private static final class Peer {
            final SocketAddress addr; String name; Loadout loadout; float quiet; int ship = -1, lastSeq = -1, voteSeq = -1; boolean vote;
            Peer(SocketAddress a) { addr = a; }
        }
        private final Link link;
        private final Link beacon;
        private final Map<SocketAddress, Peer> peers = new HashMap<>();
        public final Lobby lobby = new Lobby();
        /** The match as the host has set it up. Only the host changes it, and only in the lobby. */
        public final MatchSetup setup;
        private final java.util.HashSet<SocketAddress> kicked = new java.util.HashSet<>();
        public final String hostName;
        public World world;
        private float lobbyT, beaconT, snapT, resultT;
        /** The rematch vote after a match: the host's own vote, and the seconds until it starts, or -1. */
        public boolean vote; public float rematchIn = -1;
        public static final float REMATCH_WAIT = 10, REMATCH_NOW = 1.5f;
        /** Extra beacon targets; tests use loopback. */
        public final List<SocketAddress> extraBeaconTargets = new ArrayList<>();

        public Host(String name, Loadout l, int port) throws IOException {
            hostName = cleanName(name); setup = new MatchSetup(hostName, l, 1, 3);
            link = new Link(port);
            beacon = new Link(0);
            lobby.seed = new Random().nextLong() & 0xffffff;
            rebuildNames();
        }

        /** Removes a bot, or a player, who is told so. They can join again if they want to. */
        public void kick(Seat s) {
            if (s == setup.own() || !setup.seats.remove(s) || s.addr == null) return;
            peers.remove(s.addr); kicked.add(s.addr); rebuildNames();
            for (int i = 0; i < 3; i++) sayKicked(s.addr);
        }
        private void sayKicked(SocketAddress a) { ByteBuffer b = begin(T_BYE); b.put((byte) 1); link.send(b, a); }
        private Seat seatOf(SocketAddress a) { for (Seat s : setup.seats) if (a.equals(s.addr) && !s.bot) return s; return null; }
        private int placeOf(SocketAddress a) { return setup.seats.indexOf(seatOf(a)); }
        public int humans() { return peers.size() + 1; }
        public int port() { return link.sock.getLocalPort(); }

        private void rebuildNames() {
            lobby.names.clear(); lobby.names.add(hostName);
            for (Peer p : peers.values()) if (p.name != null) lobby.names.add(p.name);
        }

        public void start() {
            vote = false; rematchIn = -1; for (Peer p : peers.values()) p.vote = false;
            lobby.matchNo = (lobby.matchNo + 1) & 255;
            lobby.seed = lobby.seed * 31 + lobby.matchNo;
            lobby.phase = 1;
            World.Config c = setup.config(lobby.seed);
            fillLobby();
            for (Peer p : peers.values()) p.ship = placeOf(p.addr);
            world = new World(c, true);
            sendLobby();
        }

        /** Which ships' pilots want a rematch, a bit for each. Only people vote. */
        public int votes() { int m = vote ? 1 : 0; for (Peer p : peers.values()) if (p.vote && p.ship >= 0) m |= 1 << p.ship; return m; }
        /** Starts over once more than half the people want to, after a wait for the rest, or right away if everyone does. */
        private void countVotes(float dt) {
            int yes = Integer.bitCount(votes()), all = humans();
            if (yes < votesNeeded(all)) { rematchIn = -1; return; }
            if (rematchIn < 0) rematchIn = REMATCH_WAIT;
            if (yes == all) rematchIn = Math.min(rematchIn, REMATCH_NOW);
            rematchIn -= dt;
            if (rematchIn <= 0) start();
        }
        /** The full table and the vote. Snapshots only carry what a pilot needs while flying. */
        private void sendResult() {
            ByteBuffer b = begin(T_RESULT);
            b.put((byte) lobby.matchNo).putShort((short) votes()).put((byte) humans()).put((byte) (rematchIn < 0 ? -1 : Math.ceil(rematchIn)));
            int at = b.position(), n = 0; b.put((byte) 0);
            for (Ship s : world.ships) if (s.active && s.id < MAX_SHIPS) {
                n++;
                b.put((byte) s.id).putInt((int) s.dealt).putInt(s.shots).putInt(s.hits).put((byte) s.bestStreak).putShort((short) s.goals);
            }
            b.put(at, (byte) n);
            for (Peer p : peers.values()) link.send(b, p.addr);
        }

        public void backToLobby() { vote = false; rematchIn = -1; for (Peer p : peers.values()) p.vote = false; lobby.phase = 0; world = null; for (Peer p : peers.values()) p.ship = -1; sendLobby(); }

        /** What the guests are told about the setup. During a match it stays as it was at the start. */
        private void fillLobby() { lobby.mode = setup.mode; lobby.env = setup.env; lobby.scoreLimit = MatchSetup.SCORE_LIMIT; lobby.roster = setup.slots(); lobby.bots = setup.seats.size() - humans(); }
        private void sendLobby() {
            if (lobby.phase == 0) fillLobby();
            ByteBuffer b = begin(T_LOBBY);
            writeLobby(b, lobby);
            for (Peer p : peers.values()) {
                int start = b.position();
                b.put((byte) (lobby.phase == 0 ? placeOf(p.addr) : p.ship)); // The recipient's own place goes last.
                link.send(b, p.addr);
                b.position(start);
            }
        }

        /** Call once per rendered frame. Advances network state; the caller steps the world. */
        public void update(float dt) {
            Packet p;
            while ((p = link.in.poll()) != null) {
                try { handle(p); } catch (RuntimeException e) { /* Malformed packet: ignore it. */ }
            }
            ArrayList<SocketAddress> gone = null;
            for (Peer q : peers.values()) {
                q.quiet += dt;
                if (q.quiet > TIMEOUT) { if (gone == null) gone = new ArrayList<>(); gone.add(q.addr); }
            }
            if (gone != null) for (SocketAddress a : gone) drop(a);
            lobbyT -= dt;
            if (lobbyT <= 0) { lobbyT = lobby.phase == 0 ? .25f : .75f; sendLobby(); }
            beaconT -= dt;
            if (beaconT <= 0 && lobby.phase == 0) { beaconT = 1; sendBeacon(); }
            if (world != null) {
                snapT -= dt;
                if (snapT <= 0) { snapT += .05f; if (snapT < 0) snapT = .05f; sendSnapshot(); }
                if (world.state != World.RUNNING) {
                    resultT -= dt; if (resultT <= 0) { resultT = .25f; sendResult(); }
                    countVotes(dt);
                }
            }
        }

        private void drop(SocketAddress a) {
            Peer q = peers.remove(a);
            if (q == null) return;
            if (world != null && q.ship >= 0) { Ship s = world.ships.get(q.ship); s.bot = true; s.human = false; s.name = s.name + " BOT"; }
            Seat s = seatOf(a);
            if (s != null) { if (world == null) setup.seats.remove(s); else { s.name = setup.botName(); s.bot = true; } } // A bot flies on in their place.
            rebuildNames();
        }

        private void handle(Packet p) {
            byte type = header(p.data);
            if (type == T_HELLO) {
                String name = cleanName(getStr(p.data));
                Loadout l = Loadout.decode(getStr(p.data));
                if (l.ship >= Data.PLAYABLE_SHIPS) l.ship = 1;
                if (kicked.contains(p.from)) { sayKicked(p.from); return; }
                Peer q = peers.get(p.from);
                if (q == null) {
                    if (lobby.phase != 0 || peers.size() + 1 >= MAX_HUMANS) return;
                    int team = setup.smaller();
                    if (setup.seats.size() >= MAX_SHIPS) for (int i = MAX_SHIPS - 1; i >= 0; i--) if (setup.seats.get(i).bot) { team = setup.seats.remove(i).team; break; } // People before bots.
                    q = new Peer(p.from); peers.put(p.from, q); setup.sit(name, team, l, false, p.from);
                }
                q.name = name; q.loadout = l; q.quiet = 0;
                Seat s = seatOf(p.from); if (s != null) { s.name = name; s.loadout = l; }
                rebuildNames();
            } else if (type == T_INPUT) {
                Peer q = peers.get(p.from);
                if (q == null) return;
                q.quiet = 0;
                int seq = p.data.getInt();
                if (seq <= q.lastSeq) return;
                q.lastSeq = seq;
                float pitch = p.data.getFloat(), roll = p.data.getFloat(), th = p.data.getFloat(); int btn = p.data.get(), pick = p.data.get(), pickWave = p.data.getShort();
                if (world != null && q.ship >= 0) {
                    World.Input in = world.ships.get(q.ship).in;
                    in.pitch = V3.clamp(pitch, -1, 1); in.roll = V3.clamp(roll, -1, 1); in.throttle = V3.clamp(th, 0, 1); in.buttons = btn; in.pick = pick; in.pickWave = pickWave;
                }
            } else if (type == T_VOTE) {
                Peer q = peers.get(p.from);
                if (q == null) return;
                q.quiet = 0;
                int seq = p.data.getInt(); int match = p.data.get() & 255; boolean yes = p.data.get() != 0;
                if (seq <= q.voteSeq || match != lobby.matchNo || world == null || world.state == World.RUNNING) return;
                q.voteSeq = seq; q.vote = yes;
            } else if (type == T_BYE) {
                drop(p.from);
            }
        }

        private void sendBeacon() {
            ByteBuffer b = begin(T_BEACON);
            putStr(b, hostName); b.put((byte) setup.mode); b.put((byte) humans());
            try {
                Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces();
                while (e != null && e.hasMoreElements()) {
                    NetworkInterface n = e.nextElement();
                    if (!n.isUp() || n.isLoopback()) continue;
                    for (InterfaceAddress a : n.getInterfaceAddresses()) {
                        if (a.getBroadcast() != null) beacon.send(b, new InetSocketAddress(a.getBroadcast(), BEACON_PORT));
                    }
                }
            } catch (IOException | RuntimeException e) { /* No usable interface yet. */ }
            for (SocketAddress t : extraBeaconTargets) beacon.send(b, t);
        }

        private void sendSnapshot() {
            ByteBuffer b = begin(T_SNAP);
            World w = world;
            b.putInt(w.tick).put((byte) w.state).putShort((short) w.score[0]).putShort((short) w.score[1]).putShort((short) w.wave);
            b.putFloat(w.timeLeft);
            b.put((byte) w.flagCarrier[0]).put((byte) w.flagCarrier[1]);
            for (int f = 0; f < 2; f++) { b.putFloat(w.flagPos[f].x).putFloat(w.flagPos[f].y).putFloat(w.flagPos[f].z); }
            int nShips = 0;
            for (Ship s : w.ships) if (s.active) nShips++;
            b.put((byte) nShips);
            for (Ship s : w.ships) if (s.active) writeShip(b, s);
            int nm = Math.min(w.missiles.size(), 12);
            b.put((byte) nm);
            for (int i = 0; i < nm; i++) {
                Missile m = w.missiles.get(i);
                b.putShort((short) m.id).put((byte) m.kind).put((byte) m.team).putShort((short) m.target);
                b.putFloat(m.pos.x).putFloat(m.pos.y).putFloat(m.pos.z);
                b.putShort((short) m.vel.x).putShort((short) m.vel.y).putShort((short) m.vel.z);
            }
            b.put((byte) w.bodies.size());
            for (Body o : w.bodies) {
                b.putShort((short) (o.alive ? Math.ceil(o.hp) : -1));
                if (o.kind == World.B_CAPITAL) b.putFloat(o.pos.x).putFloat(o.pos.y).putFloat(o.pos.z).putFloat(o.yaw);
            }
            for (int t = 0; t < 2; t++) b.put((byte) w.order[t]).put((byte) w.orderBy[t]).putShort((short) w.orderTarget[t]);
            if (w.cfg.mode == World.MODE_SURVIVAL) {
                b.putFloat(w.waveDelay);
                for (Ship s : w.ships) if (s.human) b.put((byte) s.id).putInt(packPerks(s)).putShort((short) s.perkWave);
                b.put((byte) -1);
            }
            int nPos = b.position();
            b.put((byte) 0);
            int count = 0;
            for (int i = w.events.size() - 1; i >= 0 && count < 40 && b.position() < MTU - 40; i--) {
                Event e = w.events.get(i);
                if (w.eventSeq - e.seq > 64) break;
                b.putInt(e.seq).put((byte) e.type).putShort((short) e.a).putShort((short) e.b);
                b.putFloat(e.x).putFloat(e.y).putFloat(e.z);
                b.putShort((short) e.vx).putShort((short) e.vy).putShort((short) e.vz);
                count++;
            }
            b.put(nPos, (byte) count);
            for (Peer p : peers.values()) link.send(b, p.addr);
        }

        /** Three bits for each upgrade. */
        private static int packPerks(Ship s) { int v = 0; for (int k = 0; k < s.perks.length; k++) v |= (s.perks[k] & 7) << (k * 3); return v; }

        private static void writeShip(ByteBuffer b, Ship s) {
            int flags = (s.alive ? 1 : 0) | (s.cloaked() ? 2 : 0) | (s.boosting ? 4 : 0) | (s.ace ? 8 : 0);
            b.put((byte) s.id).put((byte) flags).put((byte) s.loadout.ship);
            b.putFloat(s.pos.x).putFloat(s.pos.y).putFloat(s.pos.z);
            b.putShort((short) (s.rot.x * 32767)).putShort((short) (s.rot.y * 32767)).putShort((short) (s.rot.z * 32767)).putShort((short) (s.rot.w * 32767));
            b.putShort((short) s.vel.x).putShort((short) s.vel.y).putShort((short) s.vel.z);
            b.putShort((short) s.hull).putShort((short) s.shield);
            b.put((byte) s.ammo).put((byte) s.evades).put((byte) s.batteries).put((byte) (s.fuel * 100)).put((byte) (s.reload * 5)).put((byte) (s.heat * 100)).put((byte) Math.ceil(s.ventT * 25));
            b.putShort((short) s.target).put((byte) (s.lockT * 100));
            b.putShort((short) s.kills).putShort((short) s.deaths).put((byte) (s.respawnT * 10));
            b.put((byte) Math.max(0, s.cloakCd));
        }

        public void close() {
            ByteBuffer b = begin(T_BYE);
            for (int i = 0; i < 3; i++) for (Peer p : peers.values()) link.send(b, p.addr);
            link.close(); beacon.close();
        }
    }

    // ---- Client ---------------------------------------------------------------------------
    public static final class Client {
        private final Link link;
        private final SocketAddress host;
        private final String name; private volatile Loadout loadout;
        public final Lobby lobby = new Lobby();
        public World world; public int myShip = -1;
        public boolean connected, hostLeft, kicked; public float quiet;
        /** After a match: this player's vote for a rematch, and what the host last said. people is 0 until it has, which an older host never does. */
        public boolean vote; public int votes, people; public float rematchIn = -1;
        private float helloT, inputT, voteT; private int seq, lastEvent, builtMatch = -1;
        private final ArrayList<Event> pending = new ArrayList<>();

        public Client(InetAddress addr, int port, String name, Loadout l) throws IOException {
            link = new Link(0);
            host = new InetSocketAddress(addr, port);
            this.name = name; loadout = l;
        }

        /** A changed ship is sent with the next lobby hello. */
        public void setLoadout(Loadout l) { loadout = l; }

        /** Call once per frame. in = the local player's input for this frame. */
        public void update(float dt, World.Input in) {
            quiet += dt;
            if (quiet > TIMEOUT && connected) hostLeft = true;
            Packet p;
            while ((p = link.in.poll()) != null) {
                try { handle(p); } catch (RuntimeException e) { /* Malformed packet: ignore it. */ }
            }
            helloT -= dt;
            if (helloT <= 0 && lobby.phase == 0) {
                helloT = .4f;
                ByteBuffer b = begin(T_HELLO);
                putStr(b, name); putStr(b, loadout.encode());
                link.send(b, host);
            }
            inputT -= dt;
            if (inputT <= 0) {
                inputT = 1 / 30f;
                ByteBuffer b = begin(T_INPUT);
                b.putInt(++seq).putFloat(in.pitch).putFloat(in.roll).putFloat(in.throttle).put((byte) in.buttons).put((byte) in.pick).putShort((short) in.pickWave);
                link.send(b, host);
            }
            if (rematchIn > 0) rematchIn = Math.max(0, rematchIn - dt); // In between the host's own counts
            voteT -= dt;
            if (voteT <= 0 && world != null && world.state != World.RUNNING) {
                voteT = .2f;
                ByteBuffer b = begin(T_VOTE);
                b.putInt(++seq).put((byte) builtMatch).put((byte) (vote ? 1 : 0));
                link.send(b, host);
            }
        }

        private void handle(Packet p) {
            byte type = header(p.data);
            if (type == T_LOBBY) {
                quiet = 0; connected = true;
                readLobby(p.data, lobby);
                myShip = p.data.get();
                if (lobby.phase == 1 && lobby.matchNo != builtMatch && myShip >= 0) {
                    builtMatch = lobby.matchNo;
                    world = buildWorld(lobby);
                    lastEvent = 0; vote = false; votes = people = 0; rematchIn = -1;
                    for (Ship s : world.ships) s.human = s.id == myShip;
                }
                if (lobby.phase == 0) world = null;
            } else if (type == T_SNAP) {
                quiet = 0; connected = true;
                if (world != null) readSnapshot(p.data);
            } else if (type == T_RESULT) {
                quiet = 0;
                if (world == null || (p.data.get() & 255) != builtMatch) return;
                votes = p.data.getShort() & 0xffff; people = p.data.get(); int wait = p.data.get();
                if (wait < 0) rematchIn = -1; else if (rematchIn < 0 || Math.abs(rematchIn - wait) > 1) rematchIn = wait;
                int n = p.data.get() & 255;
                for (int i = 0; i < n; i++) {
                    int id = p.data.get() & 255, dealt = p.data.getInt(), shots = p.data.getInt(), hits = p.data.getInt(), best = p.data.get(), goals = p.data.getShort();
                    if (id >= world.ships.size()) continue;
                    Ship s = world.ships.get(id); s.dealt = dealt; s.shots = shots; s.hits = hits; s.bestStreak = best; s.goals = goals;
                }
            } else if (type == T_BYE) {
                hostLeft = true; kicked = p.data.hasRemaining() && p.data.get() == 1;
            }
        }

        private void readSnapshot(ByteBuffer b) {
            World w = world;
            b.getInt();
            w.state = b.get(); w.score[0] = b.getShort(); w.score[1] = b.getShort(); w.wave = b.getShort();
            w.timeLeft = b.getFloat();
            w.flagCarrier[0] = b.get(); w.flagCarrier[1] = b.get();
            for (int f = 0; f < 2; f++) w.flagPos[f].set(b.getFloat(), b.getFloat(), b.getFloat());
            int n = b.get() & 255;
            for (int i = 0; i < n; i++) readShip(b, w);
            int nm = b.get() & 255;
            ArrayList<Missile> old = new ArrayList<>(w.missiles);
            w.missiles.clear();
            for (int i = 0; i < nm; i++) {
                int id = b.getShort() & 0xffff; int kind = b.get(), team = b.get(), target = b.getShort();
                V3 pos = new V3(b.getFloat(), b.getFloat(), b.getFloat());
                V3 vel = new V3(b.getShort(), b.getShort(), b.getShort());
                Missile m = null;
                for (Missile o : old) if (o.id == id) { m = o; break; }
                if (m == null) { m = new Missile(); m.id = id; m.pos.set(pos); }
                m.kind = kind; m.team = team; m.target = target; m.netPos.set(pos); m.vel.set(vel); m.life = 5;
                w.missiles.add(m);
            }
            int nb = b.get() & 255;
            for (int i = 0; i < nb && i < w.bodies.size(); i++) {
                int hp = b.getShort();
                Body o = w.bodies.get(i);
                if (o.kind == World.B_CAPITAL && !o.alive && hp >= 0) { o.dyingT = -1; o.arriveT = World.ARRIVE; w.comm("VARGA: Dreadnought! Take out its engines and the reactor shield drops. Then hit the reactor, at the end of the trench."); }
                if (o.kind == World.B_REACTOR && o.alive && hp < 0 && o.parent >= 0 && w.bodies.get(o.parent).alive) { w.bodies.get(o.parent).dyingT = 6; w.comm("VARGA: Reactor breach! She's going up. Get clear!"); }
                o.alive = hp >= 0; o.hp = Math.max(0, hp);
                if (o.kind == World.B_CAPITAL) {
                    V3 at = new V3(b.getFloat(), b.getFloat(), b.getFloat()); o.yaw = b.getFloat();
                    if (at.dist(o.pos) > 40) o.pos.set(at); else o.pos.lerpTo(at, .2f);
                }
            }
            for (int t = 0; t < 2; t++) { w.order[t] = b.get(); w.orderBy[t] = b.get(); w.orderTarget[t] = b.getShort(); }
            if (w.cfg.mode == World.MODE_SURVIVAL) {
                w.waveDelay = b.getFloat();
                for (int id = b.get(); id >= 0; id = b.get()) {
                    int v = b.getInt(), pw = b.getShort();
                    if (id >= w.ships.size()) continue;
                    Ship s = w.ships.get(id);
                    boolean changed = false;
                    for (int k = 0; k < s.perks.length; k++) { int x = v >> (k * 3) & 7; if (s.perks[k] != x) { s.perks[k] = x; changed = true; } }
                    s.perkWave = pw;
                    if (changed) s.refit();
                }
            }
            int ne = b.get() & 255;
            pending.clear();
            for (int i = 0; i < ne; i++) {
                Event e = new Event();
                e.seq = b.getInt(); e.type = b.get(); e.a = b.getShort(); e.b = b.getShort();
                e.x = b.getFloat(); e.y = b.getFloat(); e.z = b.getFloat();
                e.vx = b.getShort(); e.vy = b.getShort(); e.vz = b.getShort();
                if (e.seq > lastEvent) pending.add(e);
            }
            Collections.sort(pending, new java.util.Comparator<Event>() {
                @Override public int compare(Event x, Event y) { return x.seq - y.seq; }
            });
            for (Event e : pending) { w.applyRemoteEvent(e); lastEvent = e.seq; w.eventSeq = e.seq; }
        }

        private void readShip(ByteBuffer b, World w) {
            int id = b.get() & 255;
            Ship s = id < w.ships.size() ? w.ships.get(id) : null;
            int flags = b.get(); int cls = b.get();
            float x = b.getFloat(), y = b.getFloat(), z = b.getFloat();
            Quat q = new Quat(b.getShort() / 32767f, b.getShort() / 32767f, b.getShort() / 32767f, b.getShort() / 32767f).normalize();
            float vx = b.getShort(), vy = b.getShort(), vz = b.getShort();
            float hull = b.getShort(), shield = b.getShort();
            int ammo = b.get(), ev = b.get(), bat = b.get(); float fuel = b.get() / 100f, reload = b.get() / 5f, heat = b.get() / 100f, vent = b.get() / 25f;
            int target = b.getShort(); float lock = b.get() / 100f;
            int kills = b.getShort(), deaths = b.getShort(); float respawn = (b.get() & 255) / 10f;
            float cloakCd = b.get();
            if (s == null) return;
            if (s.loadout.ship != cls) s.setLoadout(new Loadout(cls, Data.GUN_PULSE, Data.SEC_MISSILE));
            boolean wasAlive = s.alive;
            s.active = true;
            s.alive = (flags & 1) != 0; s.cloakT = (flags & 2) != 0 ? 1 : 0; s.boosting = (flags & 4) != 0; s.ace = (flags & 8) != 0;
            if (hull < s.hull || shield < s.shield - 1) s.hitFlash = 1;
            s.hull = hull; s.shield = shield; s.ammo = ammo; s.evades = ev; s.batteries = bat; s.fuel = fuel; s.reload = reload; s.heat = heat;
            if (vent == 0 || Math.abs(vent - s.ventT) > .15f) s.ventT = vent; // It runs smoothly here in between.
            s.target = target; s.lockT = lock; s.kills = kills; s.deaths = deaths; s.respawnT = respawn; s.cloakCd = cloakCd;
            s.netPos.set(x, y, z); s.netVel.set(vx, vy, vz); s.netRot.set(q);
            if (s.alive && !wasAlive) { // Just spawned: jump there instead of sliding across the map.
                s.pos.set(x, y, z); s.vel.set(vx, vy, vz); s.rot.set(q);
                syncFlightAngles(s, q);
            }
            if (id == myShip) {
                // Own ship is predicted locally. Pull it toward the host's answer, harder as the error grows.
                float err = s.pos.dist(s.netPos);
                if (err > 120) { s.pos.set(s.netPos); s.vel.set(s.netVel); s.rot.set(q); syncFlightAngles(s, q); }
                else s.pos.lerpTo(s.netPos.plus(s.netVel.times(.03f)), Math.min(.5f, .08f + err * .004f));
            }
        }

        private static void syncFlightAngles(Ship s, Quat q) {
            World.level(s, q); s.bank = 0;
            if (Math.abs(s.over) < 1.4f) s.over = 0; // That much is only its bank.
        }

        /** Advance visuals between snapshots. Call at the fixed simulation rate, before world.step(). */
        public void smooth(float dt) {
            if (world == null) return;
            for (Ship s : world.ships) {
                if (s.id == myShip || !s.alive) continue;
                s.netPos.addScaled(s.netVel, dt);
                s.pos.lerpTo(s.netPos, 1 - (float) Math.exp(-dt * 14));
                s.vel.set(s.netVel);
                s.rot.nlerp(s.netRot, 1 - (float) Math.exp(-dt * 14));
            }
        }

        public void close() {
            ByteBuffer b = begin(T_BYE);
            for (int i = 0; i < 3; i++) link.send(b, host); // UDP can drop it; the timeout is the backstop.
            link.close();
        }
    }

    // ---- Discovery ------------------------------------------------------------------------
    /** Listens for hosts announcing themselves on the local link. */
    public static final class Discovery {
        public static final class Found { public InetAddress addr; public String name; public int mode, humans; public float age; }
        private final Link link;
        public final ArrayList<Found> found = new ArrayList<>();
        public Discovery() throws IOException { link = new Link(BEACON_PORT); }
        public void update(float dt) {
            Packet p;
            while ((p = link.in.poll()) != null) {
                try {
                    if (header(p.data) != T_BEACON) continue;
                    InetAddress a = ((InetSocketAddress) p.from).getAddress();
                    Found f = null;
                    for (Found x : found) if (x.addr.equals(a)) f = x;
                    if (f == null) { f = new Found(); f.addr = a; found.add(f); }
                    f.name = cleanName(getStr(p.data)); f.mode = p.data.get(); f.humans = p.data.get(); f.age = 0;
                } catch (RuntimeException e) { /* Malformed packet: ignore it. */ }
            }
            for (int i = found.size() - 1; i >= 0; i--) { found.get(i).age += dt; if (found.get(i).age > 4) found.remove(i); }
        }
        public void close() { link.close(); }
    }
}
