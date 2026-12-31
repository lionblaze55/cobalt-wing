package io.github.lionblaze55.cobaltwing.net;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Peer-to-peer multiplayer over UDP on a local link (Wi-Fi Direct, phone hotspot or shared Wi-Fi). No server and no
 * internet: the phone that hosts runs the simulation and the others connect to it.
 *
 * The host is authoritative. Clients send stick input at 30 Hz and get world snapshots at 20 Hz. A client predicts its
 * own ship and smooths everyone else. Events (shots, explosions) are repeated in several snapshots and de-duplicated by
 * sequence number, so a dropped packet costs nothing.
 *
 * This class is what both ends agree on. Raise VERSION whenever the layout of any packet changes: phones with different
 * versions then ignore each other instead of misreading.
 */
public final class Protocol {
    public static final int GAME_PORT = 47011, BEACON_PORT = 47012, MAX_HUMANS = 8;
    static final byte VERSION = 10;
    static final byte HELLO = 1, LOBBY = 2, INPUT = 3, SNAPSHOT = 4, BEACON = 5, BYE = 6, RESULT = 7, VOTE = 8;

    /** The most a packet should hold. Bigger ones get split up on the way and are lost more often. */
    static final int MTU = 1300;

    /** Seconds of silence until the other end counts as gone. */
    static final float TIMEOUT = 6;

    private static final short MAGIC = (short) 0xC0B1;

    private Protocol() {}

    /** A new packet of one of the types above. */
    static ByteBuffer begin(byte type) {
        ByteBuffer b = ByteBuffer.allocate(MTU + 300);
        b.putShort(MAGIC);
        b.put(VERSION);
        b.put(type);
        return b;
    }

    /** What kind of packet this is, or 0 if it isn't one of ours or comes from another version. */
    static byte type(ByteBuffer b) {
        if (b.remaining() < 4 || b.getShort() != MAGIC || b.get() != VERSION) {
            return 0;
        }
        return b.get();
    }

    static void putString(ByteBuffer b, String s) {
        byte[] d = s.getBytes(StandardCharsets.UTF_8);
        int n = Math.min(d.length, 60);
        b.put((byte) n);
        b.put(d, 0, n);
    }

    static String getString(ByteBuffer b) {
        int n = b.get() & 255;
        byte[] d = new byte[n];
        b.get(d);
        return new String(d, StandardCharsets.UTF_8);
    }

    /** Names come from other people's phones: only plain letters, and not too many. */
    static String cleanName(String s) {
        String t = s == null ? "" : s.replaceAll("[^A-Za-z0-9 _\\-]", "").trim().toUpperCase(Locale.ROOT);
        if (t.isEmpty()) {
            t = "PILOT";
        }
        return t.length() > 12 ? t.substring(0, 12) : t;
    }
}
