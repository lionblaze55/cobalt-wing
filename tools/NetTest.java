import java.net.InetAddress;
import java.net.InetSocketAddress;
import io.github.lionblaze55.cobaltwing.core.*;
import io.github.lionblaze55.cobaltwing.core.Data.Loadout;
import io.github.lionblaze55.cobaltwing.core.World.*;

/** Real UDP on loopback: one host and two clients, each with its own world, at real-time pace. */
public class NetTest {
    static int fails = 0;
    static void check(boolean ok, String m) { System.out.println((ok ? "ok   " : "FAIL ") + m); if (!ok) fails++; }

    static Loadout fighter(Loadout l) { l.fighter = true; return l; }

    static void run(float loss, int port) throws Exception {
        Net.testDropRate = loss;
        System.out.println("--- packet loss " + (int) (loss * 100) + "%");
        Net.Host h = new Net.Host("host", new Loadout(1, 0, 0, Data.MOD_SHIELD, Data.MOD_BURNER), port);
        h.lobby.bots = 2; h.lobby.mode = World.MODE_TDM; h.lobby.env = Data.E_BELT;
        h.extraBeaconTargets.add(new InetSocketAddress("127.0.0.1", Net.BEACON_PORT));
        Net.Discovery disc = new Net.Discovery();
        InetAddress lo = InetAddress.getByName("127.0.0.1");
        Net.Client a = new Net.Client(lo, port, "alice!", fighter(new Loadout(2, 1, 1, Data.MOD_CLOAK, Data.MOD_ARMOR)));
        Net.Client b = new Net.Client(lo, port, "bob", new Loadout(3, 2, 2, Data.MOD_BATTERY));
        Input ia = new Input(), ib = new Input(), ih = new Input();
        float dt = 1 / 60f;
        for (int i = 0; i < 90; i++) { // Lobby
            h.update(dt); a.update(dt, ia); b.update(dt, ib); disc.update(dt); Thread.sleep(16);
        }
        check(a.connected && b.connected, "Clients joined the lobby");
        check(h.humans() == 3, "Host counts 3 humans");
        check(a.lobby.names.size() == 3 && a.lobby.names.contains("ALICE"), "Client sees player names " + a.lobby.names);
        check(!disc.found.isEmpty() && "HOST".equals(disc.found.get(0).name), "Beacon discovery finds the host");
        h.start();
        for (int i = 0; i < 60 && (a.world == null || b.world == null); i++) { h.update(dt); a.update(dt, ia); b.update(dt, ib); Thread.sleep(16); }
        check(a.world != null && b.world != null, "Clients built the match");
        if (a.world == null || b.world == null) return;
        World hw = h.world, wa = a.world;
        check(wa.rocks.size() == hw.rocks.size() && wa.rocks.get(5).pos.dist(hw.rocks.get(5).pos) < .001f, "Both sides generated identical asteroids from the seed");
        check(hw.ships.get(a.myShip).loadout.ship == 2 && hw.ships.get(a.myShip).loadout.fighter && hw.ships.get(a.myShip).st.cloak, "Host uses the client's loadout");
        check(wa.ships.get(a.myShip).st.cloak && wa.ships.size() == hw.ships.size(), "Client knows the roster");
        // Alice stick hard right and holds the trigger, Bob flies level, host flies level.
        Ship hostSideAlice = hw.ships.get(a.myShip);
        int aliceId = a.myShip;
        ia.roll = .4f; ia.pitch = 1; ia.throttle = 1; ia.buttons = World.BTN_FIRE;
        V3 startFwd = hostSideAlice.rot.forward();
        float maxErr = 0, otherErr = 0, minDot = 1; int shots = 0, last = 0, snapAcc = 0;
        for (int i = 0; i < 60 * 6; i++) {
            h.update(dt); hw.step(); minDot = Math.min(minDot, startFwd.dot(hostSideAlice.rot.forward()));
            a.update(dt, ia); a.smooth(dt); Ship la = wa.ships.get(aliceId); la.in.pitch = ia.pitch; la.in.roll = ia.roll; la.in.throttle = ia.throttle; la.in.buttons = ia.buttons; wa.step();
            b.update(dt, ib); b.smooth(dt); b.world.step();
            if (i > 120 && hostSideAlice.alive && la.alive) { maxErr = Math.max(maxErr, la.pos.dist(hostSideAlice.pos)); }
            for (Ship s : wa.ships) if (s.id != aliceId && s.alive && hw.ships.get(s.id).alive && i > 120) otherErr = Math.max(otherErr, s.pos.dist(hw.ships.get(s.id).pos));
            Thread.sleep(16);
        }
        for (Event e : wa.events) if (e.type == World.EV_SHOT) shots++;
        check(minDot < .5f, "Client's stick input turned its ship on the host");
        check(maxErr < 45, "Predicted ship stays close to the host's ship (max error " + maxErr + ")");
        check(otherErr < 70, "Other ships track the host (max error " + otherErr + ")");
        check(shots > 8, "Client saw " + shots + " shots via events");
        check(wa.tick > 200, "Client world advanced");
        // Disconnect: Bob vanishes, his ship becomes a bot.
        int bobId = b.myShip;
        b.close();
        for (int i = 0; i < 60; i++) { h.update(dt); hw.step(); a.update(dt, ia); Thread.sleep(16); }
        check(hw.ships.get(bobId).bot, "Host hands a departed player's ship to a bot");
        check(h.humans() == 2, "Host dropped the player");
        // Match end propagates.
        hw.score[0] = 99; for (int i = 0; i < 30; i++) { h.update(dt); hw.step(); a.update(dt, ia); Thread.sleep(16); }
        check(wa.state == World.TEAM0_WON, "Client saw the match end");
        h.backToLobby(); for (int i = 0; i < 40; i++) { h.update(dt); a.update(dt, ia); Thread.sleep(16); }
        check(a.world == null && a.lobby.phase == 0, "Client returned to the lobby for a rematch");
        h.start(); for (int i = 0; i < 60 && a.world == null; i++) { h.update(dt); a.update(dt, ia); Thread.sleep(16); }
        check(a.world != null && a.world != wa && a.world.ships.size() == h.world.ships.size(), "Rematch starts on the same connection");
        h.close(); for (int i = 0; i < 20; i++) { a.update(dt, ia); Thread.sleep(16); }
        check(a.hostLeft, "Client notices the host leaving");
        a.close(); disc.close();
    }

    public static void main(String[] x) throws Exception {
        run(0, 47111);
        run(.2f, 47112);
        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
