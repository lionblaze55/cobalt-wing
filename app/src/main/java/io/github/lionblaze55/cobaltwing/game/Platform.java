package io.github.lionblaze55.cobaltwing.game;

import java.net.InetAddress;
import java.util.List;
import java.util.function.Consumer;

/** What the game needs from Android. Tests implement it with fakes. */
public interface Platform {
    String loadSave();

    void writeSave(String text);

    void promptText(String title, String current, Consumer<String> done);

    void vibrate(int ms);

    /** Current tilt as {pitch, roll}, in radians from the calibrated neutral. Null without a motion sensor. */
    float[] tilt();

    void recenterTilt();
    /** Called when flying starts and stops. In flight, Android's back swipe is kept off the edges of the screen. */
    default void flying(boolean on) {}
    /** How many frames a second are enough for now, or 0 for as many as setMaxRefresh allows. */
    default void pace(int fps) {}
    /** Whether the screen stays lit when nobody touches it. Off at the start. */
    default void keepScreenOn(boolean on) {}
    /** Whether tilt() and consumeShake() are needed now. The sensors rest while they aren't. Off at the start. */
    default void feelMotion(boolean on) {}
    /** Offers a line of text to other apps. */
    default void share(String text) {}
    /** Lets the player keep some text as a file, wherever they like. done hears whether it worked. */
    default void exportFile(String name, String text, Consumer<Boolean> done) {}
    /** Lets the player pick a file. done gets what is in it, or null. */
    default void importFile(Consumer<String> done) {}
    /** True once after the player shakes the phone. Shaking breaks missile locks, as in the original. */
    boolean consumeShake();
    /** True asks for the display's fastest refresh rate; false asks for the mode nearest 60 Hz. */
    void setMaxRefresh(boolean high);

    /** The installed version, like "0.8.0". */
    String version();

    void openUrl(String url);

    // ---- Updates ----
    /** What the updater is doing. Always the same object. */
    Update update();
    /** Asks GitHub for a newer release in the background. */
    void checkForUpdate();
    /** Downloads the release checkForUpdate() found and opens Android's installer. */
    void installUpdate();

    // ---- Wi-Fi Direct ----
    final class Peer {
        public String name, address;
        public boolean isHost;

        public Peer(String n, String a, boolean h) {
            name = n;
            address = a;
            isHost = h;
        }
    }

    /** Forms a Wi-Fi Direct group so nearby phones can join with no router or hotspot. */
    void p2pStartHost();
    /** Starts looking for nearby phones. */
    void p2pStartScan();

    List<Peer> p2pPeers();

    void p2pConnect(String address);
    /** Address to reach the group owner once the Wi-Fi Direct link is up, otherwise null. */
    InetAddress p2pOwnerAddress();
    /** One short status line for the screen. */
    String p2pStatus();

    void p2pStop();
    /** Asks for the nearby-devices permission if needed. */
    void requestP2pPermission();
}
