import io.github.lionblaze55.cobaltwing.content.*;
import io.github.lionblaze55.cobaltwing.core.*;
import io.github.lionblaze55.cobaltwing.core.Event;
import io.github.lionblaze55.cobaltwing.core.Input;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.MatchSetup;
import io.github.lionblaze55.cobaltwing.core.Orders;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.Slot;
import io.github.lionblaze55.cobaltwing.core.Weapons;
import io.github.lionblaze55.cobaltwing.core.World.*;
import io.github.lionblaze55.cobaltwing.net.Client;
import io.github.lionblaze55.cobaltwing.net.Discovery;
import io.github.lionblaze55.cobaltwing.net.Host;
import io.github.lionblaze55.cobaltwing.net.Link;
import io.github.lionblaze55.cobaltwing.net.Protocol;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.SocketTimeoutException;
import java.util.ArrayDeque;
import java.util.Arrays;

/** Real UDP on loopback: one host and two clients, each with its own world, at real-time pace. */
public class NetTest {
    static int fails = 0;

    // ---- Helpers ----

    static void check(boolean ok, String m) {
        System.out.println((ok ? "ok   " : "FAIL ") + m);
        if (!ok) {
            fails++;
        }
    }

    static Loadout fighter(Loadout l) {
        l.fighter = true;
        return l;
    }

    // ---- A slow connection ----

    /**
     * A guest behind a slow connection flies at the host, who weaves. The guest aims at what is on its own screen and
     * fires the railgun at the right moment by its own clock. Packets take some frames each way.
     */
    static void slowGuest(int port, int delay) throws Exception {
        Link.testDropRate = 0;
        Host h = new Host("host", new Loadout(1, 0, 0), port);
        h.setup.setBots(0);
        h.setup.mode = World.MODE_TDM;
        h.setup.env = Env.ORBIT;
        Relay r = new Relay(port + 1, port, delay);
        Client a = new Client(
                InetAddress.getByName("127.0.0.1"), port + 1, "far", new Loadout(1, Gun.BEAM, Secondary.RAIL));
        Input in = new Input();
        float dt = World.DT;
        for (int i = 0; i < 2000 && (h.humans() < 2 || i < 60); i++) {
            h.update(dt);
            a.update(dt, in);
            r.pump();
        }
        h.start();
        for (int i = 0; i < 2000 && a.world == null; i++) {
            h.update(dt);
            a.update(dt, in);
            r.pump();
        }
        check(a.world != null, "A guest with a slow connection got into the match");
        if (a.world == null) {
            return;
        }
        World hw = h.world, wa = a.world;
        hw.rocks.clear();
        wa.rocks.clear();
        Ship target = hw.ships.get(1 - a.myShip), guest = hw.ships.get(a.myShip);
        Ship shown = wa.ships.get(1 - a.myShip), mine = wa.ships.get(a.myShip);
        in = mine.in;
        int perfect = 0, seq = 0, let = 0, up = 0, onTime = 0, aimed = 0;
        for (int i = 0; i < 60 * 100; i++) {
            float s = i * dt;
            for (Ship o : hw.ships) {
                o.hull = o.st.hull;
                o.shield = o.st.shield;
                o.ammo = o.st.ammo;
            }
            target.in.throttle = .85f;
            target.in.roll = (float) (.75 * Math.sin(.9 * s) + .2 * Math.sin(2.3 * s));
            target.in.pitch = (float) (.45 * Math.sin(.63 * s + 1));
            V3 to = shown.pos.minus(mine.pos);
            float d = to.len();
            to = to.times(1 / d);
            float x = to.dot(mine.rot.right()), y = to.dot(mine.rot.up()), z = to.dot(mine.rot.forward());
            in.roll = z < 0 ? Math.signum(x) : V3.clamp(x * 9, -1, 1);
            in.pitch = V3.clamp(y * 9, -1, 1);
            in.throttle = d > 450 ? 1 : d < 250 ? .35f : .8f;
            // Every third one goes off on time, wherever it points.
            boolean timed = let % 3 == 2 && mine.charge >= 1.1f,
                    go = timed || mine.charge >= 1.1f && z > 0 && Math.hypot(x, y) * d < 4 && d < 700;
            onTime += go && Weapons.isPerfect(mine) ? 1 : 0;
            let += go ? 1 : 0;
            aimed += go && !timed ? 1 : 0;
            up = go ? 6 : up - 1;
            in.buttons = up > 0 ? 0 : Input.MISSILE;
            h.update(dt);
            hw.step();
            a.update(dt, in);
            a.smooth(dt);
            wa.step();
            r.pump();
            for (Event e : hw.events) {
                if (e.seq > seq) {
                    seq = e.seq;
                    perfect += e.type == Event.RAIL && e.b == 1 ? 1 : 0;
                }
            }
        }
        System.out.println("     " + let + " let go, " + guest.rails + " fired, " + perfect + " perfect, "
                + guest.railHits + " hit, with " + delay * 2 * 1000 / 60 + " ms there and back");
        check(aimed >= 4 && guest.railHits >= aimed * .85f, "A guest hits what it sees on its own screen");
        check(
                onTime > 0 && Math.abs(perfect - onTime) <= 1,
                "And its own phone decides which shots were perfect (" + onTime + ")");
        a.close();
        h.close();
        r.close();
    }

    /** Passes packets on between a host and one guest, some frames late. */
    private static final class Relay {
        private record Late(int due, byte[] data, boolean toHost) {}

        private final DatagramSocket guestSide, hostSide = new DatagramSocket();
        private final InetSocketAddress host;
        private final int delay;
        private final ArrayDeque<Late> waiting = new ArrayDeque<>();
        private SocketAddress guest;
        private int now;

        Relay(int port, int hostPort, int delay) throws Exception {
            guestSide = new DatagramSocket(port);
            guestSide.setSoTimeout(1);
            hostSide.setSoTimeout(1);
            host = new InetSocketAddress("127.0.0.1", hostPort);
            this.delay = delay;
        }

        /** Once a frame. It waits until what it passes on has arrived, so a busy computer adds no delay of its own. */
        void pump() throws Exception {
            now++;
            int arrived = Link.testArrived.get();
            take(guestSide, true);
            take(hostSide, false);
            while (!waiting.isEmpty() && waiting.peek().due <= now) {
                Late l = waiting.poll();
                if (l.toHost) {
                    hostSide.send(new DatagramPacket(l.data, l.data.length, host));
                } else {
                    guestSide.send(new DatagramPacket(l.data, l.data.length, guest));
                }
                arrived++;
            }
            for (int i = 0; i < 1000 && Link.testArrived.get() < arrived; i++) {
                Thread.sleep(1);
            }
        }

        private void take(DatagramSocket from, boolean toHost) throws Exception {
            DatagramPacket p = new DatagramPacket(new byte[2048], 2048);
            while (true) {
                try {
                    from.receive(p);
                } catch (SocketTimeoutException e) {
                    return;
                }
                if (toHost) {
                    guest = p.getSocketAddress();
                }
                waiting.add(new Late(now + delay, Arrays.copyOf(p.getData(), p.getLength()), toHost));
                p.setLength(2048);
            }
        }

        void close() {
            guestSide.close();
            hostSide.close();
        }
    }

    // ---- A whole match ----

    static void run(float loss, int port) throws Exception {
        Link.testDropRate = loss;
        System.out.println("--- packet loss " + (int) (loss * 100) + "%");
        Host h = new Host("host", new Loadout(1, 0, 0, ShipModule.SHIELD, ShipModule.BURNER), port);
        h.setup.setBots(2);
        h.setup.mode = World.MODE_TDM;
        h.setup.env = Env.BELT;
        h.extraBeaconTargets.add(new InetSocketAddress("127.0.0.1", Protocol.BEACON_PORT));
        Discovery disc = new Discovery();
        InetAddress lo = InetAddress.getByName("127.0.0.1");
        Client a = new Client(lo, port, "alice!", fighter(new Loadout(2, 1, 1, ShipModule.CLOAK, ShipModule.ARMOR)));
        Client b = new Client(lo, port, "bob", new Loadout(3, 2, 2, ShipModule.BATTERY));
        Input ia = new Input(), ib = new Input(), ih = new Input();
        float dt = 1 / 60f;
        for (int i = 0;
                i < 600
                        && (i < 90
                                || !a.connected
                                || !b.connected
                                || h.humans() < 3
                                || a.lobby.names.size() < 3
                                || disc.found.isEmpty());
                i++) { // Lobby. With packets going missing, joining can take a few tries.
            h.update(dt);
            a.update(dt, ia);
            b.update(dt, ib);
            disc.update(dt);
            Thread.sleep(16);
        }
        check(a.connected && b.connected, "Clients joined the lobby");
        check(h.humans() == 3, "Host counts 3 humans");
        check(
                a.lobby.names.size() == 3 && a.lobby.names.contains("ALICE"),
                "Client sees player names " + a.lobby.names);
        check(!disc.found.isEmpty() && "HOST".equals(disc.found.get(0).name), "Beacon discovery finds the host");
        h.start();
        for (int i = 0; i < 400 && (a.world == null || b.world == null); i++) {
            h.update(dt);
            a.update(dt, ia);
            b.update(dt, ib);
            Thread.sleep(16);
        }
        check(a.world != null && b.world != null, "Clients built the match");
        if (a.world == null || b.world == null) {
            return;
        }
        World hw = h.world, wa = a.world;
        check(
                wa.rocks.size() == hw.rocks.size() && wa.rocks.get(5).pos.dist(hw.rocks.get(5).pos) < .001f,
                "Both sides generated identical asteroids from the seed");
        check(
                hw.ships.get(a.myShip).loadout.ship == 2
                        && hw.ships.get(a.myShip).loadout.fighter
                        && hw.ships.get(a.myShip).st.cloak,
                "Host uses the client's loadout");
        check(wa.ships.get(a.myShip).st.cloak && wa.ships.size() == hw.ships.size(), "Client knows the roster");
        // Alice stick hard right and holds the trigger, Bob flies level, host flies level.
        Ship hostSideAlice = hw.ships.get(a.myShip);
        int aliceId = a.myShip;
        ia.roll = .4f;
        ia.pitch = 1;
        ia.throttle = 1;
        ia.buttons = Input.FIRE;
        boolean seen = true;
        V3 startFwd = hostSideAlice.rot.forward();
        float maxErr = 0, otherErr = 0, minDot = 1;
        int shots = 0, last = 0, snapAcc = 0, tapAt = 0;
        boolean cooked = false, reset = false;
        float gap = 0;
        for (int i = 0; i < 60 * 6; i++) {
            h.update(dt);
            hw.step();
            minDot = Math.min(minDot, startFwd.dot(hostSideAlice.rot.forward()));
            boolean tap = wa.ships.get(aliceId).ventT > 0 && Weapons.canReset(wa.ships.get(aliceId));
            if (tap) {
                cooked = true;
                tapAt = i;
            }
            if (hostSideAlice.ventT > 0) {
                gap = Math.max(
                        gap,
                        i % 60 > 5 && wa.ships.get(aliceId).ventT > 0
                                ? Math.abs(wa.ships.get(aliceId).ventT - hostSideAlice.ventT)
                                : 0);
            }
            ia.buttons = tap ? Input.RESET : Input.FIRE;
            if (cooked && i > tapAt && i < tapAt + 20 && hostSideAlice.ventT <= 0) {
                reset = true;
            }
            a.update(dt, ia);
            a.smooth(dt);
            Ship la = wa.ships.get(aliceId);
            la.in.pitch = ia.pitch;
            la.in.roll = ia.roll;
            la.in.throttle = ia.throttle;
            ia.flight = i > 200 ? Input.INTERCEPTOR : Input.FIGHTER;
            la.in.flight = ia.flight;
            seen &= i < 30 || i > 200 && i < 230 || hostSideAlice.fighter == i <= 200 && la.fighter == i <= 200;
            la.in.buttons = ia.buttons;
            wa.step();
            b.update(dt, ib);
            b.smooth(dt);
            b.world.step();
            if (i > 120 && hostSideAlice.alive && la.alive) {
                maxErr = Math.max(maxErr, la.pos.dist(hostSideAlice.pos));
            }
            for (Ship s : wa.ships) {
                if (s.id != aliceId && s.alive && hw.ships.get(s.id).alive && i > 120) {
                    otherErr = Math.max(otherErr, s.pos.dist(hw.ships.get(s.id).pos));
                }
            }
            Thread.sleep(16);
        }
        for (Event e : wa.events) {
            if (e.type == Event.SHOT) {
                shots++;
            }
        }
        check(seen, "A client changes from fighter to interceptor, and so does its ship on the host");
        check(minDot < .5f, "Client's stick input turned its ship on the host");
        check(maxErr < 45, "Predicted ship stays close to the host's ship (max error " + maxErr + ")");
        check(otherErr < 70, "Other ships track the host (max error " + otherErr + ")");
        check(shots > 8, "Client saw " + shots + " shots via events");
        check(
                cooked && reset && gap < .3f,
                "A client sees its guns cook off, and its reset reaches the host (clocks within " + gap + " s)");
        check(wa.tick > 200, "Client world advanced");
        // Disconnect: Bob vanishes, his ship becomes a bot.
        int bobId = b.myShip;
        b.close();
        // A lost goodbye is caught by the timeout.
        for (int i = 0; i < 480 && (i < 60 || h.humans() > 2); i++) {
            h.update(dt);
            hw.step();
            a.update(dt, ia);
            Thread.sleep(16);
        }
        check(hw.ships.get(bobId).bot, "Host hands a departed player's ship to a bot");
        check(h.humans() == 2, "Host dropped the player");
        // Match end propagates.
        hw.score[0] = 99;
        for (int i = 0; i < 30; i++) {
            h.update(dt);
            hw.step();
            a.update(dt, ia);
            Thread.sleep(16);
        }
        check(wa.state == World.TEAM0_WON, "Client saw the match end");
        // The table reaches the guest, and people vote on a rematch.
        hw.ships.get(aliceId).dealt = 1234;
        hw.ships.get(aliceId).shots = 200;
        hw.ships.get(aliceId).hits = 50;
        hw.ships.get(aliceId).bestStreak = 4;
        for (int i = 0; i < 300 && (a.people == 0 || wa.ships.get(aliceId).dealt < 1234); i++) {
            h.update(dt);
            a.update(dt, ia);
            Thread.sleep(16);
        }
        Ship ra = wa.ships.get(aliceId);
        check(
                a.people == 2
                        && ra.dealt == 1234
                        && ra.shots == 200
                        && ra.hits == 50
                        && ra.bestStreak == 4
                        && !Remark.of(wa, ra).isEmpty(),
                "The guest gets the full table");
        a.vote = true;
        for (int i = 0; i < 300 && Integer.bitCount(a.votes) < 1; i++) {
            h.update(dt);
            a.update(dt, ia);
            Thread.sleep(16);
        }
        check(
                h.votes() == 1 << aliceId && a.votes == 1 << aliceId && h.rematchIn < 0 && h.world == hw,
                "One vote of two is seen by both and starts nothing");
        a.vote = false;
        for (int i = 0; i < 300 && a.votes != 0; i++) {
            h.update(dt);
            a.update(dt, ia);
            Thread.sleep(16);
        }
        check(h.votes() == 0, "A vote can be taken back");
        a.vote = h.vote = true;
        for (int i = 0; i < 600 && (h.world == hw || a.world == wa); i++) {
            h.update(dt);
            a.update(dt, ia);
            Thread.sleep(16);
        }
        check(
                h.world != hw
                        && a.world != wa
                        && a.world != null
                        && a.world.state == World.RUNNING
                        && !a.vote
                        && !h.vote
                        && h.votes() == 0
                        && a.world.ships.size() == h.world.ships.size(),
                "When everyone votes, the rematch starts for both");
        hw = h.world;
        wa = a.world;
        for (int i = 0; i < 40; i++) {
            h.update(dt);
            hw.step();
            a.update(dt, ia);
            wa.step();
            Thread.sleep(16);
        }
        check(
                h.world == hw && h.lobby.matchNo > 0 && a.myShip >= 0 && wa.ships.get(a.myShip).human,
                "And the vote doesn't carry over into it");
        h.backToLobby();
        for (int i = 0; i < 480 && (i < 40 || a.world != null); i++) {
            h.update(dt);
            a.update(dt, ia);
            Thread.sleep(16);
        }
        check(a.world == null && a.lobby.phase == 0, "Client returned to the lobby for a rematch");
        h.start();
        for (int i = 0; i < 400 && a.world == null; i++) {
            h.update(dt);
            a.update(dt, ia);
            Thread.sleep(16);
        }
        check(
                a.world != null && a.world != wa && a.world.ships.size() == h.world.ships.size(),
                "Rematch starts on the same connection");
        h.close();
        for (int i = 0; i < 480 && !a.hostLeft; i++) {
            a.update(dt, ia);
            Thread.sleep(16);
        }
        check(a.hostLeft, "Client notices the host leaving");
        a.close();
        disc.close();
    }

    // ---- The lobby and the rematch vote ----

    /** The host's lobby: bots in and out, sides, skill and kicking, all of it seen by the guests. */
    static void seats() throws Exception {
        float dt = 1 / 60f;
        Link.testDropRate = .1f;
        Host h = new Host("host", new Loadout(1, 0, 0), 47116);
        Client[] g = new Client[3];
        Input in = new Input();
        InetAddress here = InetAddress.getByName("127.0.0.1");
        h.setup.setBots(2);
        for (int i = 0; i < 2; i++) {
            g[i] = new Client(here, 47116, "g" + i, new Loadout(i, 0, 0));
            int want = i + 2;
            for (int k = 0; k < 600 && h.humans() < want; k++) {
                h.update(dt);
                g[i].update(dt, in);
                if (i > 0) {
                    g[0].update(dt, in);
                }
                Thread.sleep(4);
            }
        }
        check(
                h.setup.seats.size() == 5
                        && h.setup.count(0) + h.setup.count(1) == 5
                        && Math.abs(h.setup.count(0) - h.setup.count(1)) == 1,
                "People and bots spread over both sides (" + h.setup.count(0) + " and " + h.setup.count(1) + ")");
        MatchSetup.Seat ace = h.setup.addBot(1);
        ace.skill = 2;
        MatchSetup.Seat easy = h.setup.addBot(0);
        easy.skill = 0;
        MatchSetup.Seat g0 = null, g1 = null, bot = null;
        for (MatchSetup.Seat s : h.setup.seats) {
            if (s.name.equals("G0")) {
                g0 = s;
            }
            if (s.name.equals("G1")) {
                g1 = s;
            }
            if (s.bot && s != ace && s != easy) {
                bot = s;
            }
        }
        int was = g0.team, side = ace.team;
        h.setup.switchTeam(g0);
        h.setup.switchTeam(ace);
        h.kick(bot);
        int size = h.setup.seats.size();
        for (int k = 0;
                k < 400
                        && !(g[0].lobby.roster.size() == size
                                && g[0].myShip >= 0
                                && g[0].lobby.roster.get(g[0].myShip).team == 1 - was);
                k++) {
            h.update(dt);
            for (int i = 0; i < 2; i++) {
                g[i].update(dt, in);
            }
            Thread.sleep(4);
        }
        Slot seen = null;
        for (Slot s : g[0].lobby.roster) {
            if (s.name.equals(ace.name)) {
                seen = s;
            }
        }
        check(
                size == 6
                        && g[0].lobby.roster.size() == 6
                        && g[0].lobby.roster.get(g[0].myShip).name.equals("G0")
                        && g[0].lobby.roster.get(g[0].myShip).team == 1 - was
                        && seen != null
                        && seen.skill == 2
                        && seen.team == 1 - side,
                "A guest sees sides, skills and who is gone");
        h.kick(g1);
        for (int k = 0; k < 300 && !g[1].hostLeft; k++) {
            h.update(dt);
            g[0].update(dt, in);
            g[1].update(dt, in);
            Thread.sleep(4);
        }
        check(
                g[1].hostLeft && g[1].kicked && h.humans() == 2 && h.setup.seats.size() == 5,
                "A kicked player is told, and is gone");
        for (int k = 0; k < 120; k++) {
            h.update(dt);
            g[0].update(dt, in);
            g[1].update(dt, in);
            Thread.sleep(4);
        }
        check(h.humans() == 2 && !g[0].hostLeft, "And doesn't slip back in");
        g[1].close();
        g[2] = new Client(here, 47116, "g1", new Loadout(1, 0, 0));
        for (int k = 0; k < 600 && h.humans() < 3; k++) {
            h.update(dt);
            g[0].update(dt, in);
            g[2].update(dt, in);
            Thread.sleep(4);
        }
        check(h.humans() == 3, "Joining again on purpose works");
        while (h.setup.addBot(-1) != null) {}
        check(
                h.setup.seats.size() == MatchSetup.MAX_SHIPS
                        && h.setup.count(0) == 8
                        && !h.setup.switchTeam(h.setup.seats.get(3)),
                "Sixteen is full, eight to a side");
        h.kick(ace);
        for (MatchSetup.Seat s : new java.util.ArrayList<>(h.setup.seats)) {
            if (s.bot && s != easy && h.setup.seats.size() > 6) {
                h.kick(s);
            }
        }
        MatchSetup.Seat keen = h.setup.addBot(1);
        if (keen == null) {
            keen = h.setup.addBot(0);
        }
        keen.skill = 2;
        java.util.ArrayList<Slot> plan = h.setup.slots();
        h.start();
        World w = h.world;
        boolean same = w.ships.size() == plan.size();
        for (int i = 0; same && i < plan.size(); i++) {
            same = w.ships.get(i).name.equals(plan.get(i).name) && w.ships.get(i).team == plan.get(i).team;
        }
        Ship a = w.ships.get(h.setup.seats.indexOf(easy)), b = w.ships.get(h.setup.seats.indexOf(keen));
        check(
                same
                        && a.skill == 0
                        && a.aim == Difficulty.ALL[0].aim
                        && b.skill == 2
                        && b.aim == Difficulty.ALL[2].aim,
                "The match has the sides and skills of the lobby");
        for (int k = 0; k < 400 && (g[0].world == null || g[2].world == null); k++) {
            h.update(dt);
            g[0].update(dt, in);
            g[2].update(dt, in);
            Thread.sleep(4);
        }
        same = true;
        for (int i = 0; i < w.ships.size(); i++) {
            same &= g[0].world.ships.get(i).team == w.ships.get(i).team;
        }
        check(same && w.ships.get(g[0].myShip).name.equals("G0"), "And so on the guests' phones");
        int before = h.setup.seats.size();
        g[2].close();
        for (int k = 0; k < 600 && h.humans() > 2; k++) {
            h.update(dt);
            g[0].update(dt, in);
            Thread.sleep(4);
        }
        h.backToLobby();
        int people = 0;
        for (MatchSetup.Seat s : h.setup.seats) {
            if (!s.bot) {
                people++;
            }
        }
        check(
                h.setup.seats.size() == before && people == 2,
                "Whoever leaves in a match has a bot in their seat afterwards");
        h.setup.mode = World.MODE_SURVIVAL;
        boolean blue = true;
        for (Slot s : h.setup.slots()) {
            blue &= s.team == 0;
        }
        h.setup.mode = World.MODE_TDM;
        h.setup.setBots(0);
        for (MatchSetup.Seat s : h.setup.seats) {
            s.team = 0;
        }
        check(blue && !h.setup.ready(), "Co-op puts everyone together, and a match needs two sides");
        h.start();
        check(
                h.world.ships.size() == 3 && h.world.ships.get(2).team == 1,
                "An empty side gets a bot rather than nobody");
        g[0].close();
        h.close();
        Link.testDropRate = 0;
    }

    /** With three people, two are enough, after a wait for the third. */
    static void majority() throws Exception {
        float dt = 1 / 60f;
        Link.testDropRate = 0;
        Host h = new Host("host", new Loadout(1, 0, 0), 47114);
        h.setup.setBots(3);
        Client[] g = new Client[2];
        Input in = new Input();
        for (int i = 0; i < 2; i++) {
            g[i] = new Client(InetAddress.getByName("127.0.0.1"), 47114, "g" + i, new Loadout(1, 0, 0));
        }
        for (int i = 0; i < 400 && h.humans() < 3; i++) {
            h.update(dt);
            for (Client c : g) {
                c.update(dt, in);
            }
            Thread.sleep(4);
        }
        h.start();
        World first = h.world;
        for (int i = 0; i < 400 && (g[0].world == null || g[1].world == null); i++) {
            h.update(dt);
            for (Client c : g) {
                c.update(dt, in);
            }
            Thread.sleep(4);
        }
        first.state = World.TEAM0_WON;
        g[0].vote = true;
        h.vote = true;
        float shown = -1;
        int n = 0, started = -1;
        for (; n < 60 * 14 && started < 0; n++) {
            h.update(dt);
            for (Client c : g) {
                c.update(dt, in);
            }
            shown = Math.max(shown, g[1].rematchIn);
            if (h.world != first) {
                started = n;
            }
            Thread.sleep(4);
        }
        check(
                started > 60 * 9 && started < 60 * 12 && shown > 8,
                "Two of three start a rematch after a wait (" + started / 60f + " s, the third saw " + shown + ")");
        World second = h.world;
        second.state = World.DRAW;
        h.vote = true;
        for (int i = 0; i < 200; i++) {
            h.update(dt);
            for (Client c : g) {
                c.update(dt, in);
            }
            Thread.sleep(4);
        }
        check(h.world == second && h.rematchIn < 0, "One of three doesn't");
        g[0].close();
        g[1].close();
        for (int i = 0; i < 400 && h.world == second; i++) {
            h.update(dt);
            Thread.sleep(4);
        }
        check(h.humans() == 1 && h.world != second, "Once the others have left, the host's own vote is enough");
        h.close();
    }

    // ---- Rules on both phones ----

    /** Upgrades, orders and the dreadnought have to look the same on a guest's phone as on the host's. */
    static void rules() throws Exception {
        Link.testDropRate = .1f;
        int port = 47113;
        float dt = 1 / 60f;
        Host h = new Host("host", new Loadout(1, 0, 0), port);
        h.setup.setBots(1);
        h.setup.mode = World.MODE_SURVIVAL;
        h.setup.env = Env.BELT;
        Client a = new Client(InetAddress.getByName("127.0.0.1"), port, "alice", new Loadout(1, 0, 0));
        Input ia = new Input();
        for (int i = 0; i < 400 && (i < 60 || !a.connected || h.humans() < 2); i++) {
            h.update(dt);
            a.update(dt, ia);
            Thread.sleep(8);
        }
        h.start();
        for (int i = 0; i < 400 && (a.world == null || a.myShip < 0); i++) {
            h.update(dt);
            a.update(dt, ia);
            Thread.sleep(8);
        }
        if (a.world == null || a.myShip < 0) {
            check(false, "A guest joins a survival match");
            a.close();
            h.close();
            return;
        }
        World hw = h.world, wa = a.world;
        int id = a.myShip;
        Ship hs = hw.ships.get(id), cs = wa.ships.get(id);
        boolean open = false, same = true, saw = false;
        float off = 0;
        int picks = 0;
        for (int i = 0; i < 60 * 45 && !(saw && i > 60 * 30); i++) {
            for (Ship s : hw.ships) {
                if (s.team == 0) {
                    s.alive = true;
                    s.hull = s.st.hull;
                } else if (s.alive && hw.wave < 5) {
                    hw.damage.hurt(s, 1e6f, 0, false);
                }
            }
            hw.ships.get(0).in.pick = 1;
            hw.ships.get(0).in.pickWave = hw.wave;
            if (wa.survival.perkOpen(cs)) {
                open = true;
                if (hw.wave == wa.wave && hw.survival.perkOpen(hs)) {
                    same &= Arrays.equals(wa.survival.offers(cs), hw.survival.offers(hs));
                }
                if (ia.pickWave != wa.wave) {
                    ia.pick = 2;
                    ia.pickWave = wa.wave;
                    picks++;
                }
            }
            cs.in.pick = ia.pick;
            cs.in.pickWave = ia.pickWave;
            h.update(dt);
            hw.step();
            a.update(dt, ia);
            a.smooth(dt);
            wa.step();
            Thread.sleep(2);
            if (hw.dreadnought.hull().alive && wa.dreadnought.hull().alive) {
                saw = true;
                if (i % 20 == 0) {
                    off = Math.max(off, wa.dreadnought.hull().pos.dist(hw.dreadnought.hull().pos));
                }
            }
        }
        for (int i = 0; i < 30; i++) {
            h.update(dt);
            a.update(dt, ia);
            Thread.sleep(8);
        }
        check(
                open && same && picks >= 3,
                "A guest is offered the same upgrades and can pick them (" + picks + " waves)");
        check(
                Arrays.equals(hs.perks, cs.perks) && hs.st.hull == cs.st.hull && hs.st.gunDamage == cs.st.gunDamage,
                "Both phones agree on what the guest's ship can do " + Arrays.toString(cs.perks));
        check(
                saw && off < 12,
                "The dreadnought appears for the guest and stays in step (off by " + off + " m at most)");
        ia.buttons = Input.ORDER;
        for (int i = 0; i < 20; i++) {
            h.update(dt);
            hw.step();
            a.update(dt, ia);
            wa.step();
            Thread.sleep(8);
        }
        ia.buttons = 0;
        for (int i = 0; i < 40; i++) {
            h.update(dt);
            hw.step();
            a.update(dt, ia);
            wa.step();
            Thread.sleep(8);
        }
        check(
                hw.orders.given[0] != Orders.FREE && wa.orders.given[0] == hw.orders.given[0],
                "A guest can give wing orders, and sees them (" + Orders.NAMES[wa.orders.given[0]] + ")");
        a.close();
        h.close();
        Link.testDropRate = 0;
    }

    // ---- All of it ----

    public static void main(String[] x) throws Exception {
        run(0, 47111);
        run(.2f, 47112);
        slowGuest(47120, 0);
        slowGuest(47130, 2);
        majority();
        seats();
        rules();
        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
