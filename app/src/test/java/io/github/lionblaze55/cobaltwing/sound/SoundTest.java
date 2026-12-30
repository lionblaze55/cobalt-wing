package io.github.lionblaze55.cobaltwing.sound;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Every sound effect is made by code when the game is built. These check that each one comes out usable. */
public class SoundTest {
    private static final short[][][] SAMPLES = SoundFile.load();

    /** One take of a sound, from -1 to 1. */
    private static float[] take(Sound s, int n) {
        short[] in = SAMPLES[s.ordinal()][n];
        float[] out = new float[in.length];
        for (int i = 0; i < in.length; i++) {
            out[i] = in[i] / SoundFile.FULL;
        }
        return out;
    }

    private static float peak(float[] o, int from, int to) {
        float p = 0;
        for (int i = from; i < to; i++) p = Math.max(p, Math.abs(o[i]));
        return p;
    }

    @Test
    public void everySoundIsCleanAndEndsQuietly() {
        for (Sound k : Sound.values())
            for (int take = 0; take < k.takes; take++) {
                float[] o = take(k, take);
                double sum = 0;
                for (float x : o) {
                    assertTrue(k + " is finite", x == x && Math.abs(x) <= 1);
                    sum += x * x;
                }
                assertTrue(k + " can be heard", Math.sqrt(sum / o.length) > .02);
                assertTrue(k + " fills its level", peak(o, 0, o.length) > .8f);
                assertTrue(k + " ends without a click", peak(o, o.length - 8, o.length) < .02f);
            }
    }

    /** The sounds of something hitting something have to start at once, or they feel late. */
    @Test
    public void impactsStartHard() {
        Sound[] impacts = {
            Sound.PULSE,
            Sound.SCATTER,
            Sound.ENEMY,
            Sound.HIT,
            Sound.SHIELD_HIT,
            Sound.TICK,
            Sound.TICK_HULL,
            Sound.BUMP,
            Sound.POP,
            Sound.BOOM,
            Sound.KILL,
            Sound.CLICK,
            Sound.CONFIRM
        };
        for (Sound k : impacts) {
            float[] o = take(k, 0);
            assertTrue(k + " is loud within 5 ms", peak(o, 0, Synth.RATE / 200) > .5f * peak(o, 0, o.length));
        }
    }

    /** A phone speaker plays almost nothing below 150 Hz, so no sound may keep most of its energy down there. */
    @Test
    public void nothingLivesOnlyInTheBass() {
        for (Sound k : Sound.values()) {
            float[] o = take(k, 0);
            double low = 0, all = 0;
            float lp = 0, lp2 = 0;
            // Two poles at 150 Hz.
            for (float x : o) {
                lp += (x - lp) * .021f;
                lp2 += (lp - lp2) * .021f;
                low += lp2 * lp2;
                all += x * x;
            }
            assertTrue(k + " has " + Math.round(100 * low / all) + "% of its energy below 150 Hz", low / all < .55);
        }
    }

    @Test
    public void theMixerPlaysEverySoundAtAnyPitch() {
        Synth s = new Synth();
        s.await();
        s.musicOn = false;
        short[] buf = new short[2 * Synth.RATE / 10];
        for (Sound k : Sound.values()) {
            s.play(k, 1, k.ordinal() % 2 == 0 ? -1 : 1, k.ordinal() % 3 == 0 ? .5f : 2);
            s.fill(buf, buf.length / 2);
        }
        boolean sound = false;
        for (short x : buf) sound |= x != 0;
        assertTrue("the mixer made sound", sound);
    }
}
