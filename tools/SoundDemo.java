import io.github.lionblaze55.cobaltwing.core.Synth;
import java.io.*;

/**
 * Plays the sound effects through the game's mixer into WAV files, so they can be heard (or measured) without a
 * phone.
 *   java SoundDemo <folder>
 * It writes one file per sound, and scenes.wav: the sounds in the order and rhythm they happen in a fight.
 */
public class SoundDemo {
    static Synth s; static ByteArrayOutputStream pcm; static short[] buf = new short[2];
    static void run(float seconds) { for (int i = 0; i < seconds * Synth.RATE; i++) { s.fill(buf, 1); pcm.write(buf[0] & 255); pcm.write(buf[0] >> 8 & 255); pcm.write(buf[1] & 255); pcm.write(buf[1] >> 8 & 255); } }
    static void save(File f) throws IOException {
        byte[] d = pcm.toByteArray();
        try (DataOutputStream o = new DataOutputStream(new FileOutputStream(f))) {
            o.writeBytes("RIFF"); o.writeInt(Integer.reverseBytes(36 + d.length)); o.writeBytes("WAVEfmt ");
            o.writeInt(Integer.reverseBytes(16)); o.writeShort(Short.reverseBytes((short) 1)); o.writeShort(Short.reverseBytes((short) 2));
            o.writeInt(Integer.reverseBytes(Synth.RATE)); o.writeInt(Integer.reverseBytes(Synth.RATE * 4));
            o.writeShort(Short.reverseBytes((short) 4)); o.writeShort(Short.reverseBytes((short) 16));
            o.writeBytes("data"); o.writeInt(Integer.reverseBytes(d.length)); o.write(d);
        }
    }
    static final String[] NAMES = {"pulse", "beam", "scatter", "boom", "big-boom", "hull-hit", "launch", "roll", "lock", "locked", "warn", "click", "thunder", "enemy", "boost", "tick-shield", "kill", "shield-hit",
        "tick-hull", "pop", "torpedo", "boost-end", "deny", "confirm", "radio", "edge", "award", "shield-down", "shield-up", "cell", "cloak", "spawn", "death", "alarm", "bump", "whiz", "enemy-locking", "enemy-locked", "overheat", "reset", "cooled"};

    public static void main(String[] a) throws Exception {
        File dir = new File(a.length > 0 ? a[0] : "sounds"); dir.mkdirs();
        s = new Synth(); s.await(); s.musicOn = false; s.masterVolume = 1;
        pcm = new ByteArrayOutputStream(); run(.3f); // lets the volume settle
        for (int k = 0; k < Synth.KINDS; k++) {
            pcm = new ByteArrayOutputStream();
            s.play(k, 1); run(k == Synth.S_BIG_BOOM || k == Synth.S_THUNDER ? 4.2f : k == Synth.S_BOOM ? 2.4f : 1.6f);
            save(new File(dir, String.format("%02d-%s.wav", k, NAMES[k])));
        }
        // Scenes, at the gains the game uses.
        pcm = new ByteArrayOutputStream();
        s.engineLevel = .85f; s.enginePitch = .6f; s.masterVolume = .8f;
        run(1);
        // Menu: taps, then LAUNCH.
        s.engineLevel = 0; run(.5f);
        for (int i = 0; i < 3; i++) { s.play(Synth.S_CLICK, .6f); run(.35f); }
        s.play(Synth.S_CLICK, .6f); s.play(Synth.S_CONFIRM, .7f); run(1.2f);
        s.engineLevel = .85f; s.play(Synth.S_RADIO, .5f); run(1);
        // Guns on a shielded target, then its hull, then the kill.
        for (int i = 0; i < 20; i++) { s.play(Synth.S_PULSE, .6f); if (i > 3 && i % 2 == 0) s.play(i < 12 ? Synth.S_TICK : Synth.S_TICK_HULL, .55f); run(.125f); }
        s.play(Synth.S_BOOM, .8f, .3f); s.play(Synth.S_KILL, .7f); run(2);
        // Lock and missile, a second kill in a row.
        for (int i = 0; i < 5; i++) { s.play(Synth.S_LOCK, .5f, 0, 1 + i * .05f); run(.3f - i * .045f); }
        s.play(Synth.S_LOCKED, .7f); run(.4f); s.play(Synth.S_LAUNCH, .9f); run(1.3f);
        s.play(Synth.S_POP, .7f, -.4f); run(.08f); s.play(Synth.S_BOOM, .7f, -.4f); s.play(Synth.S_KILL, .7f, 0, 1.06f); run(2);
        // Under fire: enemy shots, near misses, shield hits, shield down, hull hits, alarm.
        for (int i = 0; i < 14; i++) {
            s.play(Synth.S_ENEMY, .3f, i % 2 == 0 ? -.6f : .5f, i % 3 == 0 ? .82f : 1);
            if (i % 3 == 1) s.play(Synth.S_WHIZ, .5f, .4f);
            if (i == 4 || i == 6) s.play(Synth.S_SHIELD_HIT, .85f);
            if (i == 8) { s.play(Synth.S_SHIELD_HIT, .85f); s.play(Synth.S_SHIELD_DOWN, .8f); }
            if (i == 10 || i == 12) s.play(Synth.S_HIT, .85f);
            if (i == 12) s.play(Synth.S_ALARM, .7f);
            run(.2f);
        }
        // An enemy closes a lock, holds it, and fires.
        for (int i = 0; i < 4; i++) { s.play(Synth.S_PAINT, .55f, 0, 1 + i * .04f); run(.3f - i * .045f); }
        for (int i = 0; i < 3; i++) { s.play(Synth.S_PAINTED, .6f); run(.55f); }
        // Missile warning, roll, boost away, boost ends, shield returns.
        for (int i = 0; i < 3; i++) { s.play(Synth.S_WARN, .6f); run(.33f); }
        s.play(Synth.S_ROLL, .9f, .5f); run(.8f);
        s.play(Synth.S_BOOST, .55f); s.engineBoost = 1; run(1.6f); s.engineBoost = 0; s.play(Synth.S_BOOST_END, .4f); run(1);
        s.play(Synth.S_DENY, .6f); run(.5f); s.play(Synth.S_SHIELD_UP, .5f); run(.8f); s.play(Synth.S_CELL, .7f); run(.8f);
        // The other guns.
        for (int i = 0; i < 5; i++) { s.play(Synth.S_BEAM, .72f); run(.33f); }
        run(.4f);
        for (int i = 0; i < 6; i++) { s.play(Synth.S_SCATTER, .72f); run(.2f); }
        run(.4f); s.play(Synth.S_TORP, .9f); run(1.6f); s.play(Synth.S_BIG_BOOM, 1); run(4);
        // Edge warning, a bump, cloak, death and respawn, an award.
        s.play(Synth.S_EDGE, .7f); run(.8f); s.play(Synth.S_BUMP, .95f); run(.9f); s.play(Synth.S_CLOAK, .6f); run(1);
        s.play(Synth.S_BOOM, 1); s.play(Synth.S_DEATH, .9f); s.engineLevel = 0; run(2.5f);
        s.play(Synth.S_SPAWN, .7f); s.engineLevel = .85f; run(1.5f); s.play(Synth.S_AWARD, .9f); run(1.5f);
        save(new File(dir, "scenes.wav"));
        System.out.println("wrote " + Synth.KINDS + " sounds and scenes.wav");
    }
}
