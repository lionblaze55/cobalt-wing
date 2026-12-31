package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.core.Loadout;
import io.github.lionblaze55.cobaltwing.core.MatchSetup;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.net.Client;
import io.github.lionblaze55.cobaltwing.net.Discovery;
import io.github.lionblaze55.cobaltwing.net.Host;
import java.io.IOException;
import java.net.InetAddress;
import java.util.Arrays;

/**
 * Lets the tests and the screenshots in tools look into the game and jump to any screen. Nothing in the game itself uses
 * it, so change it as you like.
 */
public final class Debug {
    private final App app;

    /** Today, and the dice of a bot battle, unless they are below 0. */
    public long day = -1, seed = -1;
    /** The model on show in the hangar in place of your own ship, unless it is below 0, and its team. */
    public int shape = -1, team = 0;
    /** Holds the throttle here, from 0 to 1, unless it is below 0. 2 also boosts. */
    public float throttle = -1;
    /** Leaves out the flight display. */
    public boolean noHud;
    /** If it isn't null, the place where the second ship was last drawn is put in here. */
    public float[] drawn;

    Debug(App app) {
        this.app = app;
    }

    // ---- What is going on ----

    public World world() {
        return app.world;
    }

    public Ship me() {
        return app.me;
    }

    public String screen() {
        return app.screen.name();
    }

    public Host host() {
        return app.net.host;
    }

    public Client client() {
        return app.net.client;
    }

    public boolean inSettings() {
        return app.screen == App.Screen.PAUSE && app.settings.pauseSettings;
    }

    /** True if no mission on the map reaches up under the title bar or down past the bottom line. */
    public boolean mapClear() {
        for (int i = 0; i < Mission.ALL.length; i++) {
            if (MissionMap.nodeY(i) - 13 - 12 < 50 || MissionMap.nodeY(i) + 13 > app.ui.h - 22) {
                return false;
            }
        }
        return true;
    }

    // ---- Going somewhere ----

    /** Opens any screen by name, for the screenshots. */
    public void open(String name) {
        app.net.closeNet();
        app.screen = App.Screen.valueOf(name);
        app.map.mapPlaced = false;
        if (app.screen == App.Screen.LOBBY && app.net.host == null) {
            try {
                app.net.host = new Host(app.prefs.callsign, app.prefs.hangar[app.prefs.currentShip], 0, app.dice());
            } catch (IOException e) {
                app.screen = App.Screen.LOCAL;
            }
        }
        if (app.screen == App.Screen.JOIN && app.net.discovery == null) {
            try {
                app.net.discovery = new Discovery();
            } catch (IOException e) {
                app.screen = App.Screen.LOCAL;
            }
        }
        if (app.screen == App.Screen.LOCAL) {
            app.net.joinError =
                    "No answer from that phone. Its game may have started already, be full, or be a different version.";
        }
    }

    public void settings() {
        app.screen = App.Screen.SETTINGS;
    }

    /** The hangar, with the ship on show turned as it is after t seconds. */
    public void hangar(float t) {
        app.screen = App.Screen.HANGAR;
        app.time = t;
    }

    /** The briefing of a mission of the campaign. */
    public void mission(int m) {
        app.missionIdx = m;
        app.screen = App.Screen.BRIEFING;
    }

    /** The daily patrol of any day. */
    public void daily(long day) {
        this.day = day;
        app.screen = App.Screen.DAILY;
    }

    /** Starts a bot battle. */
    public void skirmish(int mode, int env, int bots) {
        app.net.closeNet();
        MatchSetup s = app.setupScreen.botBattle();
        s.mode = mode;
        s.env = env;
        s.setBots(bots);
        app.startSkirmish();
    }

    /** Joins a match without looking for it first. */
    public void join(InetAddress a, int port) throws IOException {
        app.net.closeNet();
        app.net.client = new Client(a, port, app.prefs.callsign, app.prefs.hangar[app.prefs.currentShip]);
        app.screen = App.Screen.LOBBY;
    }

    /** Straight past the flight around the ship at the start. */
    public void skipIntro() {
        app.cams.introT = 0;
    }

    // ---- Setting things up ----

    /** Picks a ship. */
    public void ship(int ship) {
        app.prefs.currentShip = ship;
    }

    /** Paints every ship. */
    public void paint(int p) {
        for (Loadout l : app.prefs.hangar) {
            l.paint = p;
        }
    }

    /** As if this many missions of the campaign were done. */
    public void progress(int done) {
        for (int i = 0; i < app.prefs.medals.length; i++) {
            app.prefs.medals[i] = i < done ? 2 : 0;
        }
        app.map.mapPlaced = false;
    }

    /** As if every mission but the first had been won with this medal. */
    public void medals(int m) {
        Arrays.fill(app.prefs.medals, m);
        app.prefs.medals[0] = 0;
    }

    /** Shows the banner you get for a kill. */
    public void kill() {
        app.hud.killBanner.show("ACE BANE DESTROYED");
        app.hud.killBanner.streak = 2;
    }

    /** Shows the banner you get for an award. */
    public void award() {
        app.prefs.awards = 0;
        app.hud.awards.unlock(0, "5 ENEMIES DESTROYED");
    }
}
