package io.github.lionblaze55.cobaltwing.net;

import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.World;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;

/** A guest: sends what the player does, and shows the match as the host tells it. */
public final class Client {
    private final Link link;
    private final SocketAddress host;
    private final String name;
    private volatile Loadout loadout;
    /** What the host says about who is in and what will be played. */
    public final Lobby lobby = new Lobby();
    /** The match, or null while everyone is in the lobby, and which ship in it is ours. */
    public World world;

    public int myShip = -1;
    public boolean connected, hostLeft, kicked;
    /** Seconds since the host was last heard. */
    public float quiet;

    /**
     * After a match: this player's vote for a rematch, and what the host last said. people is 0 until it has.
     */
    public boolean vote;

    public int votes, people;
    public float rematchIn = -1;
    /** Seconds until each of these is sent again. */
    private float helloT, inputT, voteT;
    /** The number of the last packet sent, and of the match that world was made for. */
    private int seq, builtMatch = -1;

    private final Snapshot snapshot = new Snapshot();

    /** How long the railgun had charged when the thumb last came up. */
    private float released;

    /** The moment of the match that is on this screen, by the host's clock in ticks. */
    private float shown;

    public Client(InetAddress addr, int port, String name, Loadout l) throws IOException {
        link = new Link(0);
        host = new InetSocketAddress(addr, port);
        this.name = name;
        loadout = l;
    }

    /** A changed ship is sent with the next lobby hello. */
    public void setLoadout(Loadout l) {
        loadout = l;
    }

    /** Call once per frame. in = the local player's input for this frame. */
    public void update(float dt, Input in) {
        quiet += dt;
        if (quiet > Protocol.TIMEOUT && connected) {
            hostLeft = true;
        }
        Link.Packet p;
        while ((p = link.in.poll()) != null) {
            try {
                handle(p);
            } catch (RuntimeException e) {
                /* Malformed packet: ignore it. */
            }
        }
        helloT -= dt;
        if (helloT <= 0 && lobby.phase == 0) {
            helloT = .4f;
            ByteBuffer b = Protocol.begin(Protocol.HELLO);
            Protocol.putString(b, name);
            Protocol.putString(b, loadout.encode());
            link.send(b, host);
        }
        // Right after the thumb came up, the ship still has its charge.
        float charge = world != null && myShip >= 0 ? world.ships.get(myShip).charge : 0;
        released = in.held(Input.MISSILE) ? 0 : charge > 0 ? charge : released;
        inputT -= dt;
        if (inputT <= 0) {
            inputT = 1 / 30f;
            ByteBuffer b = Protocol.begin(Protocol.INPUT);
            b.putInt(++seq)
                    .putFloat(in.pitch)
                    .putFloat(in.roll)
                    .putFloat(in.throttle)
                    .put((byte) in.buttons)
                    .put((byte) in.flight)
                    .putInt(Math.round(shown))
                    .put((byte) in.pick)
                    .putShort((short) in.pickWave)
                    .putFloat(released);
            link.send(b, host);
        }
        // In between the host's own counts
        if (rematchIn > 0) {
            rematchIn = Math.max(0, rematchIn - dt);
        }
        voteT -= dt;
        if (voteT <= 0 && world != null && world.state != World.RUNNING) {
            voteT = .2f;
            ByteBuffer b = Protocol.begin(Protocol.VOTE);
            b.putInt(++seq).put((byte) builtMatch).put((byte) (vote ? 1 : 0));
            link.send(b, host);
        }
    }

    /** Sorts what comes in from the host. */
    private void handle(Link.Packet p) {
        switch (Protocol.type(p.data())) {
            case Protocol.LOBBY -> lobby(p);
            case Protocol.SNAPSHOT -> snapshot(p);
            case Protocol.RESULT -> result(p);
            case Protocol.BYE -> bye(p);
            default -> {}
        }
    }

    /** Who is in and what will be played. When the match starts, it is built here from the same numbers. */
    private void lobby(Link.Packet p) {
        quiet = 0;
        connected = true;
        lobby.read(p.data());
        myShip = p.data().get();
        if (lobby.phase == 1 && lobby.matchNo != builtMatch && myShip >= 0) {
            builtMatch = lobby.matchNo;
            world = lobby.world();
            snapshot.reset();
            vote = false;
            votes = people = 0;
            rematchIn = -1;
            for (Ship s : world.ships) {
                s.human = s.id == myShip;
            }
        }
        if (lobby.phase == 0) {
            world = null;
        }
    }

    /** Where everything is, 20 times a second. */
    private void snapshot(Link.Packet p) {
        quiet = 0;
        connected = true;
        if (world != null) {
            snapshot.read(p.data(), world, myShip);
            shown = snapshot.tick;
        }
    }

    /** The numbers for the table after the match, and the votes for a rematch. */
    private void result(Link.Packet p) {
        quiet = 0;
        if (world == null || (p.data().get() & 255) != builtMatch) {
            return;
        }
        votes = p.data().getShort() & 0xffff;
        people = p.data().get();
        int wait = p.data().get();
        if (wait < 0) {
            rematchIn = -1;
        } else if (rematchIn < 0 || Math.abs(rematchIn - wait) > 1) {
            rematchIn = wait;
        }
        Snapshot.readRecords(p.data(), world);
    }

    private void bye(Link.Packet p) {
        hostLeft = true;
        kicked = p.data().hasRemaining() && p.data().get() == 1;
    }

    /** Advance visuals between snapshots. Call at the fixed simulation rate, before world.step(). */
    public void smooth(float dt) {
        if (world == null) {
            return;
        }
        shown += dt / World.DT;
        for (Ship s : world.ships) {
            if (s.id == myShip && s.alive) {
                s.missileCd -= dt;
                world.weapons.charge(s, dt);
            }
            if (s.id == myShip || !s.alive) {
                continue;
            }
            s.netPos.addScaled(s.netVel, dt);
            // Along with it, and only then closer: chasing it alone would always trail behind.
            s.pos.addScaled(s.netVel, dt);
            s.pos.lerpTo(s.netPos, 1 - (float) Math.exp(-dt * 14));
            s.vel.set(s.netVel);
            s.rot.nlerp(s.netRot, 1 - (float) Math.exp(-dt * 14));
        }
    }

    public void close() {
        ByteBuffer b = Protocol.begin(Protocol.BYE);
        // UDP can drop it; the timeout is the backstop.
        for (int i = 0; i < 3; i++) {
            link.send(b, host);
        }
        link.close();
    }
}
