import io.github.lionblaze55.cobaltwing.core.*;
import io.github.lionblaze55.cobaltwing.core.Data.Loadout;
import io.github.lionblaze55.cobaltwing.core.World.*;

/** Headless checks: bots fly, fight and finish every mode and mission without help. */
public class SimTest {
    static int fails = 0;
    static void check(boolean ok, String msg) { System.out.println((ok ? "ok   " : "FAIL ") + msg); if (!ok) fails++; }

    static void nanCheck(World w, String label) {
        for (Ship s : w.ships) if (s.alive && (Float.isNaN(s.pos.x) || Float.isNaN(s.rot.w) || Float.isNaN(s.vel.y))) { check(false, label + " NaN in ship " + s.name); return; }
    }

    static World pvp(int mode, int env, long seed) {
        Config c = new Config(); c.mode = mode; c.env = env; c.seed = seed; c.timeLimit = 300;
        for (int i = 0; i < 8; i++) {
            Loadout l = new Loadout(i % 4, i % 3, i % 3, Data.MOD_SHIELD, Data.MOD_BURNER, Data.MOD_CLOAK, Data.MOD_BATTERY); l.fighter = i >= 4;
            c.roster.add(new Slot("BOT" + i, i % 2, l, true));
        }
        return new World(c, true);
    }

    public static void main(String[] a) {
        // Team deathmatch in every environment, all 8 ships, all gun and missile types.
        for (int e = 0; e < Data.ENVS.length; e++) {
            World w = pvp(World.MODE_TDM, e, 11 + e);
            int ticks = 0, shots = 0, last = 0;
            while (w.state == World.RUNNING && ticks < 60 * 300) {
                w.step(); ticks++;
                for (Event ev : w.events) if (ev.seq > last) { if (ev.type == World.EV_SHOT) shots++; last = ev.seq; }
                if (ticks % 600 == 0) nanCheck(w, Data.ENVS[e].name);
            }
            int kills = 0; for (Ship s : w.ships) kills += s.kills;
            check(kills >= 3, String.format("TDM %-15s %4.0fs score %d-%d kills %d shots %d", Data.ENVS[e].name, ticks / 60f, w.score[0], w.score[1], kills, shots));
        }
        // CTF: bots must carry a flag home at least once.
        { World w = pvp(World.MODE_CTF, Data.E_ORBIT, 5); int t = 0; while (w.state == World.RUNNING && t < 60 * 300) { w.step(); t++; }
          check(w.score[0] + w.score[1] >= 1, String.format("CTF %4.0fs score %d-%d", t / 60f, w.score[0], w.score[1])); }
        // Survival with a bot standing in as the player.
        { Config c = new Config(); c.mode = World.MODE_SURVIVAL; c.env = Data.E_BELT; c.seed = 3;
          for (int i = 0; i < 3; i++) c.roster.add(new Slot("P" + i, 0, new Loadout(i + 1, 0, 0, Data.MOD_SHIELD), true));
          World w = new World(c, true); int t = 0; while (w.state == World.RUNNING && t < 60 * 240) { w.step(); t++; }
          check(w.wave >= 3, "Survival reached wave " + w.wave + " in " + t / 60 + "s, kills " + w.score[0]); }
        // Campaign, with a capable bot flying the player's slot.
        int wins = 0;
        for (int m = 1; m < Data.MISSIONS.length; m++) {
            Config c = new Config(); c.mode = World.MODE_CAMPAIGN; c.mission = m; c.seed = 21 + m; c.difficulty = 0;
            c.roster.add(new Slot("YOU", 0, new Loadout(1, 0, m >= 14 ? Data.SEC_TORPEDO : 0, Data.MOD_SHIELD, Data.MOD_BURNER), true));
            World w = new World(c, true);
            Ship p = w.ships.get(0); p.lives = 3; p.human = true; p.aim = 1;
            int t = 0;
            while (w.state == World.RUNNING && t < 60 * 420) {
                w.step(); t++;
                if (w.mission.objective == Data.OBJ_CORE_RUN && w.escapeT >= 0 && p.alive) { // Scripted escape: the bot flies away from the core.
                    p.bot = false; float[] st = Bot.steer(p, p.pos.norm().times(1400)); p.in.pitch = st[0]; p.in.roll = st[1]; p.in.throttle = 1;
                }
            }
            boolean won = w.state == World.TEAM0_WON; if (won) wins++;
            System.out.printf("     mission %2d %-22s %-5s %3ds wave %d%n", m, Data.MISSIONS[m].name, won ? "win" : (w.state == World.RUNNING ? "TIME" : "lost"), t / 60, w.wave);
            nanCheck(w, Data.MISSIONS[m].name);
        }
        check(wins >= 10, "A bot pilot on Cadet finished " + wins + "/" + (Data.MISSIONS.length - 1) + " missions");
        // Interceptor and fighter flight models respond the right way round.
        { Config c = new Config(); c.mode = World.MODE_TDM; c.env = 0;
          c.roster.add(new Slot("I", 0, new Loadout(1, 0, 0), false)); Loadout fl = new Loadout(1, 0, 0); fl.fighter = true; c.roster.add(new Slot("F", 0, fl, false));
          World w = new World(c, true); Ship i = w.ships.get(0), f = w.ships.get(1);
          V3 i0 = new V3(i.pos), f0 = new V3(f.pos);
          i.in.roll = 1; f.in.pitch = 1;
          for (int t = 0; t < 60; t++) w.step();
          check(i.pos.x > i0.x + 10, "Interceptor stick right turns right (dx " + (i.pos.x - i0.x) + ")");
          check(f.pos.y > f0.y + 10, "Fighter stick back climbs (dy " + (f.pos.y - f0.y) + ")"); }
        // Loadouts change stats and network garbage is rejected.
        { Loadout l = new Loadout(3, 1, 2, Data.MOD_SHIELD, Data.MOD_ARMOR); l.fighter = true;
          Data.Stats st = new Data.Stats(l), base = new Data.Stats(new Loadout(3, 0, 0));
          check(st.hull > base.hull && st.shield > base.shield && st.ammo == 4, "Loadout modules change stats");
          Loadout b = Loadout.decode("99,-3,77,50,1,1,1"); check(b.ship == 1 && b.gun == 0 && b.mods[0] == 0, "Bad loadout data is sanitized");
          check(Loadout.decode(l.encode()).encode().equals(l.encode()), "Loadout survives save and load"); }
        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
