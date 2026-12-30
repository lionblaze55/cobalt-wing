package io.github.lionblaze55.cobaltwing.sound;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The music is written as text. A slip in it would stop the sound at startup, so every piece is played here. */
public class ScoreTest {
    @Test
    public void everyPieceIsWellFormed() {
        assertEquals(Score.COUNT, Score.TRACKS.length);
        for (Score.Track t : Score.TRACKS) {
            assertTrue(t.name + " has bars", t.bars > 0 && t.loopFrom < t.bars);
            assertEquals(t.name, t.bars, t.pad.length);
            assertEquals(t.name, t.bars, t.mask.length);
            assertEquals(t.name, t.bars * 16, t.note.length);
            boolean tune = false;
            for (int n : t.note) {
                tune |= n > 0;
                assertTrue(t.name + " melody stays in range", n == 0 || n >= 55 && n <= 90);
            }
            assertTrue(t.name + " has a melody", tune);
        }
    }

    @Test
    public void everyPiecePlaysWithoutClippingOrSilence() {
        for (int id = 0; id < Score.COUNT; id++) {
            Music m = new Music();
            m.set(id, 1, 1, 0);
            double sum = 0;
            float peak = 0;
            int n = Synth.RATE * 40;
            for (int i = 0; i < n; i++) {
                m.step();
                assertTrue(Score.TRACKS[id].name + " stays finite", m.left == m.left && m.right == m.right);
                sum += m.left * m.left + m.right * m.right;
                peak = Math.max(peak, Math.max(Math.abs(m.left), Math.abs(m.right)));
            }
            double rms = Math.sqrt(sum / (2.0 * n));
            assertTrue(Score.TRACKS[id].name + " is audible (rms " + rms + ")", rms > .01);
            // Music plays at half volume by default, so this is a peak of .7 in the mix.
            assertTrue(Score.TRACKS[id].name + " leaves headroom (peak " + peak + ")", peak < 1.4f);
        }
    }

    @Test
    public void changingPieceFadesToSilenceFirst() {
        Music m = new Music();
        m.set(Score.TITLE, 0, 0, 0);
        for (int i = 0; i < Synth.RATE * 5; i++) m.step();
        m.set(Score.SIEGE, 1, 0, 0);
        // Somewhere in the next half second there must be a moment of near silence: the old piece faded all
        // the way out before the new one began. Windows are 5 ms, short enough to sit inside the gap.
        float quietest = 9;
        for (int w = 0; w < 100; w++) {
            float peak = 0;
            for (int i = 0; i < Synth.RATE / 200; i++) {
                m.step();
                peak = Math.max(peak, Math.max(Math.abs(m.left), Math.abs(m.right)));
            }
            quietest = Math.min(quietest, peak);
        }
        assertTrue(
                "the old piece fades out before the new one starts (quietest moment " + quietest + ")",
                quietest < .01f);
    }
}
