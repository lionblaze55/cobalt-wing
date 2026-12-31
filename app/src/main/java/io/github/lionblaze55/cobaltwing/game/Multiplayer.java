package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.net.Client;
import io.github.lionblaze55.cobaltwing.net.Discovery;
import io.github.lionblaze55.cobaltwing.net.Host;
import io.github.lionblaze55.cobaltwing.net.Lobby;
import io.github.lionblaze55.cobaltwing.net.Protocol;
import io.github.lionblaze55.cobaltwing.render.Ui;
import java.io.IOException;
import java.net.InetAddress;
import java.util.List;

/** Finding and hosting games, and the lobby. */
final class Multiplayer extends Part {
    /** One of these is set at most: hosting, playing on another phone's match, or looking for one. */
    Host host;

    Client client;
    Discovery discovery;
    /** Why it didn't work, for the first screen. */
    String joinError = "";
    /** The phone whose Wi-Fi Direct group we asked to join. */
    private String pendingP2p;
    /** How long we have been waiting for the host to answer. */
    private float connectT;
    /** Hands off the controls, for when no match is on. */
    final Input idleInput = new Input();

    Multiplayer(App a) {
        super(a);
    }

    // ---- The first screen ----

    /** Host or join, and what that takes. */
    void local(boolean back) {
        if (header("LOCAL MULTIPLAYER", back, App.Screen.TITLE)) {
            return;
        }
        float x = edge(), W = ui.w - 2 * x, w = (W - 10) / 2, y = 58;
        if (button("HOST A GAME", x, y, w, 60, Ui.AMBER, true)) {
            startHosting();
        }
        if (button("JOIN A GAME", x + w + 10, y, w, 60, Ui.COBALT, true)) {
            startJoining();
        }
        y += 70;
        shipRow(x, y, W);
        y += STEP + 12;
        y += ui.wrapped(
                        "Phones connect directly over Wi-Fi Direct. You need no router, server or internet. One phone"
                                + " hosts and up to seven can join.",
                        x,
                        y,
                        W,
                        9,
                        Ui.INK,
                        1)
                + 6;
        y += ui.wrapped(
                        "It also works on a shared Wi-Fi network or a phone hotspot. Keep Wi-Fi and location on, and"
                                + " allow location if Android asks. The game only uses it to find phones.",
                        x,
                        y,
                        W,
                        9,
                        Ui.DIM,
                        1)
                + 12;
        if (!joinError.isEmpty()) {
            ui.wrapped(joinError, x, y, W, 9, Ui.RED, 1);
        }
    }

    /** Opens the port, forms a Wi-Fi Direct group and goes to the lobby. */
    private void startHosting() {
        try {
            host = new Host(prefs.callsign, prefs.hangar[prefs.currentShip], Protocol.GAME_PORT, app.dice());
            joinError = "";
            plat.p2pStartHost();
            app.screen = App.Screen.LOBBY;
        } catch (IOException e) {
            joinError = "Could not open the game port. Close other games and try again.";
        }
    }

    /** Starts to look for hosts on the network and over Wi-Fi Direct. */
    private void startJoining() {
        try {
            discovery = new Discovery();
            plat.p2pStartScan();
            joinError = "";
            app.screen = App.Screen.JOIN;
        } catch (IOException e) {
            joinError = "Could not listen for games. Try again.";
        }
    }

    // ---- Finding a game ----

    /** The hosts found so far. */
    void join(float dt, boolean back) {
        if (header("JOIN A GAME", back, App.Screen.LOCAL)) {
            leave("");
            return;
        }
        discovery.update(dt);
        float x = edge(), W = ui.w - 2 * x, H = ui.h, y = 54;
        ui.text(plat.p2pStatus(), x, H - 22, 7, Ui.DIM, 1, 0);
        if (!joinError.isEmpty()) {
            ui.wrapped(joinError, x, H - 48, W, 7.5f, Ui.RED, 1);
        }
        for (Discovery.Found f : discovery.found) {
            if (row(f.name + " (SAME NETWORK)", World.MODE_NAMES[f.mode] + "  " + f.humans + "P", x, y, W, ROW)) {
                connectTo(f.addr);
                return;
            }
            y += STEP;
        }
        List<Platform.Peer> peers = plat.p2pPeers();
        for (int i = 0; i < peers.size() && y < H - 80; i++) {
            Platform.Peer p = peers.get(i);
            if (row(p.name, p.isHost ? "GAME HOST" : "NEARBY PHONE", x, y, W, ROW)) {
                pendingP2p = p.address;
                plat.p2pConnect(p.address);
            }
            y += STEP;
        }
        if (discovery.found.isEmpty() && peers.isEmpty()) {
            float a = .6f + .4f * (float) Math.sin(app.time * 3);
            ui.text("LOOKING FOR GAMES", ui.w / 2, 120, 14, Ui.INK, a, 1);
            ui.text("ASK THE OTHER PLAYER TO TAP HOST A GAME", ui.w / 2, 150, 8, Ui.DIM, 1, 1);
        }
        InetAddress owner = plat.p2pOwnerAddress();
        if (owner != null && pendingP2p != null) {
            pendingP2p = null;
            connectTo(owner);
        }
    }

    /** Asks a host to let us in. The lobby shows what comes of it. */
    private void connectTo(InetAddress a) {
        try {
            client = new Client(a, Protocol.GAME_PORT, prefs.callsign, prefs.hangar[prefs.currentShip]);
            connectT = 0;
            if (discovery != null) {
                discovery.close();
                discovery = null;
            }
            app.screen = App.Screen.LOBBY;
        } catch (IOException e) {
            joinError = "Could not connect. Try again.";
        }
    }

    // ---- The lobby ----

    /** The host sets up the match here. Guests see it, and can still change ships. */
    void lobby(float dt, boolean back) {
        if (header(host != null ? "HOST LOBBY" : "LOBBY", back, App.Screen.LOCAL)) {
            leave("");
            return;
        }
        if (!tendLobby(dt)) {
            return;
        }
        SetupScreen setup = app.setupScreen;
        Lobby l = host != null ? host.lobby : client.lobby;
        headerNote("PLAYERS " + l.names.size() + "/" + Protocol.MAX_HUMANS, Ui.DIM);
        if (host != null) {
            ui.wrapped(plat.p2pStatus(), setup.rightX(), setup.options(host.setup), setup.rightW(), 7, Ui.DIM, 1);
            if (setup.edit(host.setup)) {
                host.start();
                app.beginMatch(host.world, host.world.ships.get(0));
            }
            return;
        }
        float x = edge(), y = 54;
        if (client.myShip >= 0) {
            setup.sides(l.roster, l.mode == World.MODE_SURVIVAL, client.myShip, null);
        } else {
            for (String n : l.names) {
                // Not in yet.
                ui.rect(x, y, 200, 24, Ui.PANEL, .75f);
                ui.text(n, x + 8, y + 8, 9, Ui.INK, 1, 0);
                y += 27;
            }
        }
        ui.text(World.MODE_NAMES[l.mode], setup.rightX(), 58, 10, Ui.INK, 1, 0);
        ui.text(Env.ALL[l.env].name, setup.rightX(), 76, 9, Ui.DIM, 1, 0);
        shipRow(setup.rightX(), 98, setup.rightW());
        ui.text(
                client.connected ? "THE HOST SETS THE SIDES AND STARTS THE MATCH" : "CONNECTING",
                x,
                ui.h - 30,
                7.5f,
                Ui.AMBER,
                .7f + .3f * (float) Math.sin(app.time * 3),
                0);
    }

    /**
     * Moves the connection along. False if there is no lobby to show anymore: the match started, or the host is gone.
     */
    boolean tendLobby(float dt) {
        if (host != null) {
            host.setup.own().loadout = prefs.hangar[prefs.currentShip];
            host.update(dt);
            return true;
        }
        if (client == null) {
            return true;
        }
        client.setLoadout(prefs.hangar[prefs.currentShip]);
        client.update(dt, idleInput);
        if (client.world != null) {
            app.beginMatch(client.world, client.world.ships.get(client.myShip));
            return false;
        }
        if (client.hostLeft) {
            return leave(client.kicked ? "The host removed you from the game." : "The host closed the game.");
        }
        if (!client.connected && (connectT += dt) > 12) {
            return leave("No answer from that phone. Its game may have started already, be full, or be a different"
                    + " version.");
        }
        return true;
    }

    /** Hangs up and goes back to the first screen, which shows why. */
    private boolean leave(String why) {
        closeNet();
        plat.p2pStop();
        joinError = why;
        app.screen = App.Screen.LOCAL;
        return false;
    }

    /** Hangs up, whatever was open. */
    void closeNet() {
        if (host != null) {
            host.close();
            host = null;
        }
        if (client != null) {
            client.close();
            client = null;
        }
        if (discovery != null) {
            discovery.close();
            discovery = null;
        }
    }

    // ---- During a match ----

    /**
     * Moves a shared match along. False when this frame is over: another match or the lobby has taken its place, or the
     * host is gone.
     */
    boolean tendMatch(float dt, Input in) {
        if (host != null) {
            host.update(dt);
            if (host.world == world) {
                return true;
            }
            app.beginMatch(host.world, host.world.ships.get(0)); // The vote started a rematch.
            return false;
        }
        if (client == null) {
            return true;
        }
        client.update(dt, in);
        if (client.hostLeft) {
            app.endToMenu("The host left the game.");
        } else if (client.world == null) {
            app.leaveMatch(App.Screen.LOBBY);
        } else if (client.world != world) {
            app.beginMatch(client.world, client.world.ships.get(client.myShip));
        } else {
            return true;
        }
        return false;
    }

    // ---- After a match ----

    /** Whether the results are in. A guest gets them from the host, a moment after the match. */
    boolean resultsIn() {
        return client == null || client.people > 0;
    }

    // The rematch vote, the same to the score sheet on the host's phone and on a guest's.
    int votes() {
        return host != null ? host.votes() : client != null ? client.votes : 0;
    }

    int voters() {
        return host != null ? host.humans() : client.people;
    }

    float rematchIn() {
        return host != null ? host.rematchIn : client.rematchIn;
    }

    boolean voted() {
        return host != null ? host.vote : client.vote;
    }

    /** For a rematch, or against it. */
    void vote(boolean yes) {
        if (host != null) {
            host.vote = yes;
        } else {
            client.vote = yes;
        }
    }
}
