package io.github.lionblaze55.cobaltwing.core;

import static org.junit.Assert.assertTrue;

import java.util.Random;
import org.junit.Test;

/** Every sound effect is made by code when the game starts. These check each one comes out usable. */
public class SfxTest {
    private static float peak(float[] o, int from, int to) { float p = 0; for (int i = from; i < to; i++) p = Math.max(p, Math.abs(o[i])); return p; }

    @Test public void everySoundIsCleanAndEndsQuietly() {
        for (int k = 0; k < Synth.KINDS; k++) for (int take = 0; take < Sfx.TAKES[k]; take++) {
            float[] o = Sfx.render(k, new Random(k * 31 + take));
            double sum = 0;
            for (float x : o) { assertTrue("sound " + k + " is finite", x == x && Math.abs(x) <= 1); sum += x * x; }
            assertTrue("sound " + k + " can be heard", Math.sqrt(sum / o.length) > .02);
            assertTrue("sound " + k + " fills its level", peak(o, 0, o.length) > .8f);
            assertTrue("sound " + k + " ends without a click", peak(o, o.length - 8, o.length) < .02f);
        }
    }

    /** The sounds of something hitting something have to start at once, or they feel late. */
    @Test public void impactsStartHard() {
        int[] impacts = {Synth.S_PULSE, Synth.S_SCATTER, Synth.S_ENEMY, Synth.S_HIT, Synth.S_SHIELD_HIT, Synth.S_TICK, Synth.S_TICK_HULL, Synth.S_BUMP, Synth.S_POP, Synth.S_BOOM, Synth.S_KILL, Synth.S_CLICK, Synth.S_CONFIRM};
        for (int k : impacts) {
            float[] o = Sfx.render(k, new Random(k * 31));
            assertTrue("sound " + k + " is loud within 5 ms", peak(o, 0, Synth.RATE / 200) > .5f * peak(o, 0, o.length));
        }
    }

    /** A phone speaker plays almost nothing below 150 Hz, so no sound may keep most of its energy down there. */
    @Test public void nothingLivesOnlyInTheBass() {
        for (int k = 0; k < Synth.KINDS; k++) {
            float[] o = Sfx.render(k, new Random(k * 31));
            double low = 0, all = 0; float lp = 0, lp2 = 0;
            for (float x : o) { lp += (x - lp) * .021f; lp2 += (lp - lp2) * .021f; low += lp2 * lp2; all += x * x; } // Two poles at 150 Hz.
            assertTrue("sound " + k + " has " + Math.round(100 * low / all) + "% of its energy below 150 Hz", low / all < .55);
        }
    }

    @Test public void theMixerPlaysEverySoundAtAnyPitch() {
        Synth s = new Synth();
        s.await(); s.musicOn = false;
        short[] buf = new short[2 * Synth.RATE / 10];
        for (int k = 0; k < Synth.KINDS; k++) { s.play(k, 1, k % 2 == 0 ? -1 : 1, k % 3 == 0 ? .5f : 2); s.fill(buf, buf.length / 2); }
        boolean sound = false;
        for (short x : buf) sound |= x != 0;
        assertTrue("the mixer made sound", sound);
    }
}
