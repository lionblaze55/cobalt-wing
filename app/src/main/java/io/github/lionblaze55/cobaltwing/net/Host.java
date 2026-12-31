package io.github.lionblaze55.cobaltwing.net;

import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.core.Config;
import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.MatchSetup;
import io.github.lionblaze55.cobaltwing.core.MatchSetup.Seat;
import io.github.lionblaze55.cobaltwing.core.Names;
import io.github.lionblaze55.cobaltwing.core.Remark;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The phone that runs the match, and everyone who joined it. */
public final class Host {
    /** Seconds until a rematch starts once most people want one, and once all do. */
    public static final float REMATCH_WAIT = 10, REMATCH_NOW = 1.5f;

    /** For the guests, and for calling out to phones that are looking. */
    private final Link link;

    private final Link beacon;
    /** The guests, by address. */
    private final Map<SocketAddress, Peer> peers = new HashMap<>();

    public final Lobby lobby = new Lobby();

    /** The match as the host has set it up. Only the host changes it, and only in the lobby. */
    public final MatchSetup setup;

    /** They can't come back while this lobby is open. */
    private final HashSet<SocketAddress> kicked = new HashSet<>();

    public final String hostName;
    /** The match, or null while everyone is in the lobby. */
    public World world;
    /** Seconds until each of these is sent again. */
    private float lobbyT, beaconT, snapT, resultT;

    /** The rematch vote after a match: the host's own vote, and the seconds until it starts, or -1. */
    public boolean vote;

    public float rematchIn = -1;

    /** Extra beacon targets; tests use loopback. */
    public final List<SocketAddress> extraBeaconTargets = new ArrayList<>();

    public Host(String name, Loadout l, int port) throws IOException {
        this(name, l, port, new Random());
    }

    public Host(String name, Loadout l, int port, Random dice) throws IOException {
        hostName = Names.pilot(name);
        setup = new MatchSetup(hostName, l, 1, 3, dice);
        link = new Link(port);
        beacon = new Link(0);
        lobby.seed = dice.nextLong() & 0xffffff;
        rebuildNames();
    }

    // ---- The lobby ----

    /** Removes a bot, or a player, who is told so. They can join again if they want to. */
    public void kick(Seat s) {
        if (s == setup.own() || !setup.seats.remove(s) || s.addr == null) {
            return;
        }
        peers.remove(s.addr);
        kicked.add(s.addr);
        rebuildNames();
        for (int i = 0; i < 3; i++) {
            sayKicked(s.addr);
        }
    }

    private void sayKicked(SocketAddress a) {
        ByteBuffer b = Protocol.begin(Protocol.BYE);
        b.put((byte) 1);
        link.send(b, a);
    }

    /** The seat of the guest at this address, or null. */
    private Seat seatOf(SocketAddress a) {
        for (Seat s : setup.seats) {
            if (a.equals(s.addr) && !s.bot) {
                return s;
            }
        }
        return null;
    }

    private int placeOf(SocketAddress a) {
        return setup.seats.indexOf(seatOf(a));
    }

    public int humans() {
        return peers.size() + 1;
    }

    public int port() {
        return link.sock.getLocalPort();
    }

    /** The names for the lobby: the host's own first. */
    private void rebuildNames() {
        lobby.names.clear();
        lobby.names.add(hostName);
        for (Peer p : peers.values()) {
            if (p.name != null) {
                lobby.names.add(p.name);
            }
        }
    }

    /** What the guests are told about the setup. During a match it stays as it was at the start. */
    private void fillLobby() {
        lobby.mode = setup.mode;
        lobby.env = setup.env;
        lobby.scoreLimit = MatchSetup.SCORE_LIMIT;
        lobby.roster = setup.slots();
        lobby.bots = setup.seats.size() - humans();
    }

    /** Tells every guest who is in and what will be played. Once a match is on, it is what they build it from. */
    private void sendLobby() {
        if (lobby.phase == 0) {
            fillLobby();
        }
        ByteBuffer b = Protocol.begin(Protocol.LOBBY);
        lobby.write(b);
        for (Peer p : peers.values()) {
            int start = b.position();
            // The recipient's own place goes last.
            b.put((byte) (lobby.phase == 0 ? placeOf(p.addr) : p.ship));
            link.send(b, p.addr);
            b.position(start);
        }
    }

    /** Calls out to phones that are looking for a game. */
    private void sendBeacon() {
        ByteBuffer b = Protocol.begin(Protocol.BEACON);
        Protocol.putString(b, hostName);
        b.put((byte) setup.mode);
        b.put((byte) humans());
        try {
            Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces();
            while (e != null && e.hasMoreElements()) {
                NetworkInterface n = e.nextElement();
                if (!n.isUp() || n.isLoopback()) {
                    continue;
                }
                for (InterfaceAddress a : n.getInterfaceAddresses()) {
                    if (a.getBroadcast() != null) {
                        beacon.send(b, new InetSocketAddress(a.getBroadcast(), Protocol.BEACON_PORT));
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            /* No usable interface yet. */
        }
        for (SocketAddress t : extraBeaconTargets) {
            beacon.send(b, t);
        }
    }

    // ---- Starting and ending a match ----

    /** Starts a match, or the next one, with whoever is in the lobby. */
    public void start() {
        vote = false;
        rematchIn = -1;
        for (Peer p : peers.values()) {
            p.vote = false;
        }
        lobby.matchNo = (lobby.matchNo + 1) & 255;
        lobby.seed = lobby.seed * 31 + lobby.matchNo;
        lobby.phase = 1;
        Config c = setup.config(lobby.seed);
        fillLobby();
        for (Peer p : peers.values()) {
            p.ship = placeOf(p.addr);
        }
        world = new World(c, true);
        sendLobby();
    }

    /** Everyone back to the lobby after a match. */
    public void backToLobby() {
        vote = false;
        rematchIn = -1;
        for (Peer p : peers.values()) {
            p.vote = false;
        }
        lobby.phase = 0;
        world = null;
        for (Peer p : peers.values()) {
            p.ship = -1;
        }
        sendLobby();
    }

    // ---- The rematch vote ----

    /** How many of this many people it takes for a rematch: more than half. */
    public static int votesNeeded(int people) {
        return people / 2 + 1;
    }

    /** Which ships' pilots want a rematch, a bit for each. Only people vote. */
    public int votes() {
        int m = vote ? 1 : 0;
        for (Peer p : peers.values()) {
            if (p.vote && p.ship >= 0) {
                m |= 1 << p.ship;
            }
        }
        return m;
    }

    /**
     * Starts over once more than half the people want to, after a wait for the rest, or right away if everyone does.
     */
    private void countVotes(float dt) {
        int yes = Integer.bitCount(votes()), all = humans();
        if (yes < votesNeeded(all)) {
            rematchIn = -1;
            return;
        }
        if (rematchIn < 0) {
            rematchIn = REMATCH_WAIT;
        }
        if (yes == all) {
            rematchIn = Math.min(rematchIn, REMATCH_NOW);
        }
        rematchIn -= dt;
        if (rematchIn <= 0) {
            start();
        }
    }

    /** The full table and the vote. Snapshots only carry what a pilot needs while flying. */
    private void sendResult() {
        ByteBuffer b = Protocol.begin(Protocol.RESULT);
        b.put((byte) lobby.matchNo)
                .putShort((short) votes())
                .put((byte) humans())
                .put((byte) (rematchIn < 0 ? -1 : Math.ceil(rematchIn)));
        Remark.giveAll(world);
        Snapshot.writeRecords(b, world);
        toAll(b);
    }

    // ---- Every step ----

    /** Call once per rendered frame. Advances network state; the caller steps the world. */
    public void update(float dt) {
        Link.Packet p;
        while ((p = link.in.poll()) != null) {
            try {
                handle(p);
            } catch (RuntimeException e) {
                /* Malformed packet: ignore it. */
            }
        }
        ArrayList<SocketAddress> gone = null;
        for (Peer q : peers.values()) {
            q.quiet += dt;
            if (q.quiet > Protocol.TIMEOUT) {
                if (gone == null) {
                    gone = new ArrayList<>();
                }
                gone.add(q.addr);
            }
        }
        if (gone != null) {
            for (SocketAddress a : gone) {
                drop(a);
            }
        }
        lobbyT -= dt;
        if (lobbyT <= 0) {
            lobbyT = lobby.phase == 0 ? .25f : .75f;
            sendLobby();
        }
        beaconT -= dt;
        if (beaconT <= 0 && lobby.phase == 0) {
            beaconT = 1;
            sendBeacon();
        }
        if (world != null) {
            snapT -= dt;
            if (snapT <= 0) {
                snapT += .05f;
                if (snapT < 0) {
                    snapT = .05f;
                }
                sendSnapshot();
            }
            if (world.state != World.RUNNING) {
                resultT -= dt;
                if (resultT <= 0) {
                    resultT = .25f;
                    sendResult();
                }
                countVotes(dt);
            }
        }
    }

    private void sendSnapshot() {
        ByteBuffer b = Protocol.begin(Protocol.SNAPSHOT);
        Snapshot.write(b, world);
        toAll(b);
    }

    private void toAll(ByteBuffer b) {
        for (Peer p : peers.values()) {
            link.send(b, p.addr);
        }
    }

    // ---- What guests send ----

    /** Sorts what comes in from guests. */
    private void handle(Link.Packet p) {
        switch (Protocol.type(p.data())) {
            case Protocol.HELLO -> hello(p);
            case Protocol.INPUT -> input(p);
            case Protocol.VOTE -> vote(p);
            case Protocol.BYE -> drop(p.from());
            default -> {}
        }
    }

    /** Somebody wants to join, or is still there. It repeats, since packets get lost. */
    private void hello(Link.Packet p) {
        String name = Names.pilot(Protocol.getString(p.data()));
        Loadout l = Loadout.decode(Protocol.getString(p.data()));
        if (l.ship >= ShipClass.PLAYABLE) {
            l.ship = 1;
        }
        if (kicked.contains(p.from())) {
            sayKicked(p.from());
            return;
        }
        Peer q = peers.get(p.from());
        if (q == null) {
            if (lobby.phase != 0 || peers.size() + 1 >= Protocol.MAX_HUMANS) {
                return;
            }
            int team = setup.smaller();
            // People before bots.
            if (setup.seats.size() >= MatchSetup.MAX_SHIPS) {
                for (int i = MatchSetup.MAX_SHIPS - 1; i >= 0; i--) {
                    if (setup.seats.get(i).bot) {
                        team = setup.seats.remove(i).team;
                        break;
                    }
                }
            }
            q = new Peer(p.from());
            peers.put(p.from(), q);
            setup.sit(name, team, l, false, p.from());
        }
        q.name = name;
        q.quiet = 0;
        Seat s = seatOf(p.from());
        if (s != null) {
            s.name = name;
            s.loadout = l;
        }
        rebuildNames();
    }

    /** What a guest does with the controls. */
    private void input(Link.Packet p) {
        Peer q = peers.get(p.from());
        if (q == null) {
            return;
        }
        q.quiet = 0;
        int seq = p.data().getInt();
        if (seq <= q.lastSeq) {
            return;
        }
        q.lastSeq = seq;
        float pitch = p.data().getFloat(),
                roll = p.data().getFloat(),
                th = p.data().getFloat();
        int btn = p.data().get(),
                flight = p.data().get(),
                shown = p.data().getInt(),
                pick = p.data().get(),
                pickWave = p.data().getShort();
        float released = p.data().getFloat();
        if (world != null && q.ship >= 0) {
            Ship s = world.ships.get(q.ship);
            s.behind = shown <= 0 ? 0 : Math.max(0, Math.min(Ship.MOST_BEHIND, world.tick - shown));
            Input in = s.in;
            in.pitch = V3.clamp(real(pitch), -1, 1);
            in.roll = V3.clamp(real(roll), -1, 1);
            in.throttle = V3.clamp(real(th), 0, 1);
            in.buttons = btn;
            in.flight = flight;
            in.pick = pick;
            in.pickWave = pickWave;
            in.released = real(released);
            s.remote = true;
        }
    }

    /** A broken number from a packet would spread through the whole match. */
    private static float real(float f) {
        return Float.isFinite(f) ? f : 0;
    }

    /** A guest wants a rematch, or not after all. */
    private void vote(Link.Packet p) {
        Peer q = peers.get(p.from());
        if (q == null) {
            return;
        }
        q.quiet = 0;
        int seq = p.data().getInt();
        int match = p.data().get() & 255;
        boolean yes = p.data().get() != 0;
        if (seq <= q.voteSeq || match != lobby.matchNo || world == null || world.state == World.RUNNING) {
            return;
        }
        q.voteSeq = seq;
        q.vote = yes;
    }

    /** A guest is gone. During a match a bot flies on in their ship. */
    private void drop(SocketAddress a) {
        Peer q = peers.remove(a);
        if (q == null) {
            return;
        }
        if (world != null && q.ship >= 0) {
            Ship s = world.ships.get(q.ship);
            s.bot = true;
            s.human = false;
            s.behind = 0;
            s.remote = false;
            s.in.buttons = 0;
            s.name = s.name + " BOT";
        }
        Seat s = seatOf(a);
        // A bot flies on in their place.
        if (s != null) {
            if (world == null) {
                setup.seats.remove(s);
            } else {
                s.name = setup.botName();
                s.bot = true;
            }
        }
        rebuildNames();
    }

    // ---- The end ----

    /** Says goodbye, a few times in case one gets lost. */
    public void close() {
        ByteBuffer b = Protocol.begin(Protocol.BYE);
        for (int i = 0; i < 3; i++) {
            toAll(b);
        }
        link.close();
        beacon.close();
    }

    /** A guest's phone. */
    private static final class Peer {
        final SocketAddress addr;
        String name;
        float quiet;
        int ship = -1, lastSeq = -1, voteSeq = -1;
        boolean vote;

        Peer(SocketAddress a) {
            addr = a;
        }
    }
}
