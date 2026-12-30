import java.util.Arrays;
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
        for (int i = 0; i < 600 && (i < 90 || !a.connected || !b.connected || h.humans() < 3 || a.lobby.names.size() < 3 || disc.found.isEmpty()); i++) { // Lobby. With packets going missing, joining can take a few tries.
            h.update(dt); a.update(dt, ia); b.update(dt, ib); disc.update(dt); Thread.sleep(16);
        }
        check(a.connected && b.connected, "Clients joined the lobby");
        check(h.humans() == 3, "Host counts 3 humans");
        check(a.lobby.names.size() == 3 && a.lobby.names.contains("ALICE"), "Client sees player names " + a.lobby.names);
        check(!disc.found.isEmpty() && "HOST".equals(disc.found.get(0).name), "Beacon discovery finds the host");
        h.start();
        for (int i = 0; i < 400 && (a.world == null || b.world == null); i++) { h.update(dt); a.update(dt, ia); b.update(dt, ib); Thread.sleep(16); }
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
        float maxErr = 0, otherErr = 0, minDot = 1; int shots = 0, last = 0, snapAcc = 0, tapAt = 0; boolean cooked = false, reset = false; float gap = 0;
        for (int i = 0; i < 60 * 6; i++) {
            h.update(dt); hw.step(); minDot = Math.min(minDot, startFwd.dot(hostSideAlice.rot.forward()));
            boolean tap = wa.ships.get(aliceId).ventT > 0 && World.canReset(wa.ships.get(aliceId)); if (tap) { cooked = true; tapAt = i; } if (hostSideAlice.ventT > 0) { gap = Math.max(gap, i % 60 > 5 && wa.ships.get(aliceId).ventT > 0 ? Math.abs(wa.ships.get(aliceId).ventT - hostSideAlice.ventT) : 0); }
            ia.buttons = tap ? World.BTN_RESET : World.BTN_FIRE; if (cooked && i > tapAt && i < tapAt + 20 && hostSideAlice.ventT <= 0) reset = true;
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
        check(cooked && reset && gap < .3f, "A client sees its guns cook off, and its reset reaches the host (clocks within " + gap + " s)");
        check(wa.tick > 200, "Client world advanced");
        // Disconnect: Bob vanishes, his ship becomes a bot.
        int bobId = b.myShip;
        b.close();
        for (int i = 0; i < 480 && (i < 60 || h.humans() > 2); i++) { h.update(dt); hw.step(); a.update(dt, ia); Thread.sleep(16); } // A lost goodbye is caught by the timeout.
        check(hw.ships.get(bobId).bot, "Host hands a departed player's ship to a bot");
        check(h.humans() == 2, "Host dropped the player");
        // Match end propagates.
        hw.score[0] = 99; for (int i = 0; i < 30; i++) { h.update(dt); hw.step(); a.update(dt, ia); Thread.sleep(16); }
        check(wa.state == World.TEAM0_WON, "Client saw the match end");
        h.backToLobby(); for (int i = 0; i < 480 && (i < 40 || a.world != null); i++) { h.update(dt); a.update(dt, ia); Thread.sleep(16); }
        check(a.world == null && a.lobby.phase == 0, "Client returned to the lobby for a rematch");
        h.start(); for (int i = 0; i < 400 && a.world == null; i++) { h.update(dt); a.update(dt, ia); Thread.sleep(16); }
        check(a.world != null && a.world != wa && a.world.ships.size() == h.world.ships.size(), "Rematch starts on the same connection");
        h.close(); for (int i = 0; i < 480 && !a.hostLeft; i++) { a.update(dt, ia); Thread.sleep(16); }
        check(a.hostLeft, "Client notices the host leaving");
        a.close(); disc.close();
    }

    /** Upgrades, orders and the dreadnought have to look the same on a guest's phone as on the host's. */
    static void rules() throws Exception {
        Net.testDropRate = .1f; int port = 47113; float dt = 1 / 60f;
        Net.Host h = new Net.Host("host", new Loadout(1, 0, 0), port); h.lobby.bots = 1; h.lobby.mode = World.MODE_SURVIVAL; h.lobby.env = Data.E_BELT;
        Net.Client a = new Net.Client(InetAddress.getByName("127.0.0.1"), port, "alice", new Loadout(1, 0, 0)); Input ia = new Input();
        for (int i = 0; i < 400 && (i < 60 || !a.connected || h.humans() < 2); i++) { h.update(dt); a.update(dt, ia); Thread.sleep(8); }
        h.start(); for (int i = 0; i < 400 && (a.world == null || a.myShip < 0); i++) { h.update(dt); a.update(dt, ia); Thread.sleep(8); }
        if (a.world == null || a.myShip < 0) { check(false, "A guest joins a survival match"); a.close(); h.close(); return; }
        World hw = h.world, wa = a.world; int id = a.myShip; Ship hs = hw.ships.get(id), cs = wa.ships.get(id);
        boolean open = false, same = true, saw = false; float off = 0; int picks = 0;
        for (int i = 0; i < 60 * 45 && !(saw && i > 60 * 30); i++) {
            for (Ship s : hw.ships) { if (s.team == 0) { s.alive = true; s.hull = s.st.hull; } else if (s.alive && hw.wave < 5) hw.hurt(s, 1e6f, 0, false); }
            hw.ships.get(0).in.pick = 1; hw.ships.get(0).in.pickWave = hw.wave;
            if (wa.perkOpen(cs)) { open = true; if (hw.wave == wa.wave && hw.perkOpen(hs)) same &= Arrays.equals(wa.offers(cs), hw.offers(hs)); if (ia.pickWave != wa.wave) { ia.pick = 2; ia.pickWave = wa.wave; picks++; } }
            cs.in.pick = ia.pick; cs.in.pickWave = ia.pickWave;
            h.update(dt); hw.step(); a.update(dt, ia); a.smooth(dt); wa.step(); Thread.sleep(2);
            if (hw.capital().alive && wa.capital().alive) { saw = true; if (i % 20 == 0) off = Math.max(off, wa.capital().pos.dist(hw.capital().pos)); }
        }
        for (int i = 0; i < 30; i++) { h.update(dt); a.update(dt, ia); Thread.sleep(8); }
        check(open && same && picks >= 3, "A guest is offered the same upgrades and can pick them (" + picks + " waves)");
        check(Arrays.equals(hs.perks, cs.perks) && hs.st.hull == cs.st.hull && hs.st.gunDamage == cs.st.gunDamage, "Both phones agree on what the guest's ship can do " + Arrays.toString(cs.perks));
        check(saw && off < 12, "The dreadnought appears for the guest and stays in step (off by " + off + " m at most)");
        ia.buttons = World.BTN_ORDER; for (int i = 0; i < 20; i++) { h.update(dt); hw.step(); a.update(dt, ia); wa.step(); Thread.sleep(8); }
        ia.buttons = 0; for (int i = 0; i < 40; i++) { h.update(dt); hw.step(); a.update(dt, ia); wa.step(); Thread.sleep(8); }
        check(hw.order[0] != World.ORD_FREE && wa.order[0] == hw.order[0], "A guest can give wing orders, and sees them (" + World.ORDER_NAMES[wa.order[0]] + ")");
        a.close(); h.close(); Net.testDropRate = 0;
    }

    public static void main(String[] x) throws Exception {
        run(0, 47111);
        run(.2f, 47112);
        rules();
        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
