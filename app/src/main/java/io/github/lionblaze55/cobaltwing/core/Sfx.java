package io.github.lionblaze55.cobaltwing.core;

import java.util.Random;

/**
 * The recipes for the sound effects. Everything is sines and low-passed noise with soft starts and natural
 * decays; there are no bare square or sawtooth waves, which is what makes cheap effects tiring to hear.
 */
final class Sfx {
    private Sfx() {}
    private static final int RATE = Synth.RATE;

    static float[][][] renderAll() {
        float[][][] b = new float[Synth.KINDS][][];
        for (int k = 0; k < b.length; k++) {
            boolean beep = k == Synth.S_LOCK || k == Synth.S_LOCKED || k == Synth.S_WARN || k == Synth.S_CLICK || k == Synth.S_TICK || k == Synth.S_KILL;
            b[k] = new float[beep || k == Synth.S_THUNDER ? 1 : 3][];
            for (int v = 0; v < b[k].length; v++) b[k][v] = render(k, new Random(k * 31 + v));
        }
        return b;
    }

    private static float[] render(int kind, Random rng) {
        switch (kind) {
            case Synth.S_PULSE: { // A rounded "pyew" with a little push behind it.
                float[] o = new float[len(.26f)];
                sweep(o, 1900, 430, .04f, .06f, .34f, .4f);
                sweep(o, 330, 120, .03f, .05f, .26f, 0);
                noise(o, rng, 3600, 900, .016f, .2f, .001f);
                return finish(o);
            }
            case Synth.S_ENEMY: { // The same idea, lower and duller, so you can tell theirs from yours.
                float[] o = new float[len(.28f)];
                sweep(o, 820, 230, .05f, .06f, .36f, .8f);
                noise(o, rng, 1800, 500, .02f, .12f, .001f);
                return finish(o);
            }
            case Synth.S_BEAM: { // A heavy, humming shot.
                float[] o = new float[len(.6f)];
                sweep(o, 980, 250, .10f, .13f, .26f, .9f);
                sweep(o, 990, 253, .10f, .13f, .26f, .9f);
                sweep(o, 240, 85, .08f, .14f, .34f, 0);
                noise(o, rng, 2600, 500, .05f, .12f, .002f);
                return finish(o);
            }
            case Synth.S_SCATTER: {
                float[] o = new float[len(.3f)];
                noise(o, rng, 3600, 600, .04f, .7f, .001f);
                sweep(o, 320, 95, .03f, .06f, .4f, 0);
                return finish(o);
            }
            case Synth.S_BOOM: { // Crack, body, then a rolling tail.
                float[] o = new float[len(1.6f)];
                noise(o, rng, 4200, 900, .04f, .5f, .001f);
                noise(o, rng, 1500, 220, .30f, 1.3f, .004f);
                noise(o, rng, 450, 110, .5f, .9f, .02f);
                sweep(o, 150, 50, .09f, .2f, .6f, 0);
                return finish(o);
            }
            case Synth.S_BIG_BOOM: {
                float[] o = new float[len(3.6f)];
                noise(o, rng, 3800, 700, .06f, .5f, .001f);
                noise(o, rng, 1200, 180, .6f, 1.4f, .006f);
                noise(o, rng, 380, 90, 1.2f, 1.2f, .05f);
                sweep(o, 120, 40, .2f, .5f, .7f, 0);
                return finish(o);
            }
            case Synth.S_THUNDER: {
                float[] o = new float[len(4)];
                noise(o, rng, 1800, 300, .16f, .8f, .01f);
                noise(o, rng, 420, 110, 1.3f, 1.6f, .12f);
                for (int i = 0; i < o.length; i++) o[i] *= .75f + .25f * (float) Math.sin(i / (float) RATE * 19 + Math.sin(i / (float) RATE * 7) * 2); // Rolls.
                return finish(o);
            }
            case Synth.S_HIT: { // A dull knock on the hull.
                float[] o = new float[len(.35f)];
                ring(o, 310, .07f, .5f); ring(o, 497, .05f, .3f); ring(o, 811, .03f, .16f);
                noise(o, rng, 2400, 500, .02f, .4f, .001f);
                return finish(o);
            }
            case Synth.S_LAUNCH: { // A thump, then the motor rushing away.
                float[] o = new float[len(1.3f)];
                sweep(o, 210, 75, .05f, .08f, .45f, 0);
                noise(o, rng, 500, 2400, .30f, .7f, .06f);
                noise(o, rng, 900, 250, .3f, .6f, .02f);
                return finish(o);
            }
            case Synth.S_FLARE: { // A soft burst with a glitter of falling notes.
                float[] o = new float[len(.8f)];
                noise(o, rng, 3000, 700, .14f, .4f, .01f);
                for (int i = 0; i < 6; i++) blip(o, i * .045f, 1568 * (float) Math.pow(2, -i * 2 / 12f), .05f, .09f);
                return finish(o);
            }
            case Synth.S_BOOST: { // The afterburner lighting: a soft thump, then a rush.
                float[] o = new float[len(.9f)];
                sweep(o, 150, 60, .08f, .14f, .5f, 0);
                noise(o, rng, 400, 1500, .28f, .45f, .05f);
                return finish(o);
            }
            case Synth.S_TICK: { // A shot of yours landing: a small, dry tick.
                float[] o = new float[len(.06f)];
                blip(o, 0, 1900, .008f, .5f);
                noise(o, rng, 3000, 1500, .006f, .2f, .0005f);
                return finish(o);
            }
            case Synth.S_KILL: { // A kill: a low thud under two rising notes.
                float[] o = new float[len(.7f)];
                sweep(o, 180, 70, .06f, .12f, .5f, 0);
                blip(o, .02f, 784, .09f, .35f); blip(o, .11f, 1174.7f, .16f, .4f);
                return finish(o);
            }
            case Synth.S_LOCK: { float[] o = new float[len(.09f)]; blip(o, 0, 1046.5f, .018f, .5f); return finish(o); }
            case Synth.S_LOCKED: { float[] o = new float[len(.4f)]; blip(o, 0, 1046.5f, .05f, .4f); blip(o, .075f, 1568, .09f, .4f); return finish(o); }
            case Synth.S_WARN: { float[] o = new float[len(.22f)]; blip(o, 0, 698.5f, .05f, .5f); blip(o, .08f, 587.3f, .05f, .5f); return finish(o); }
            default: { float[] o = new float[len(.07f)]; blip(o, 0, 620, .010f, .35f); return finish(o); }
        }
    }

    private static int len(float seconds) { return (int) (seconds * RATE); }

    /** A sine that slides from one pitch to another. fm adds body by bending it with a second sine. */
    private static void sweep(float[] o, float from, float to, float slide, float decay, float gain, float fm) {
        double p = 0, m = 0;
        for (int i = 0; i < o.length; i++) {
            float t = i / (float) RATE;
            double hz = to + (from - to) * Math.exp(-t / slide);
            p += hz / RATE; m += hz * .5 / RATE;
            double env = Math.min(1, t / .003f) * Math.exp(-t / decay);
            o[i] += Math.sin(p * 2 * Math.PI + fm * Math.sin(m * 2 * Math.PI)) * env * gain;
        }
    }

    /** Noise through a low-pass that slides from one cutoff to another. */
    private static void noise(float[] o, Random rng, float from, float to, float decay, float gain, float attack) {
        Synth.Filter f = new Synth.Filter(), g = new Synth.Filter();
        float level = gain * (float) Math.sqrt(1200 / Math.max(80, Math.min(from, to) + (from + to) * .2f)); // Dark noise is quieter; make up for it.
        for (int i = 0; i < o.length; i++) {
            float t = i / (float) RATE;
            if ((i & 31) == 0) { float hz = to + (from - to) * (float) Math.exp(-t / decay * 1.4f); f.set(hz, 1.4f); g.set(hz * 1.3f, 1.4f); }
            float s = g.step(f.step(rng.nextFloat() * 2 - 1));
            o[i] += s * Math.min(1, t / attack) * (float) Math.exp(-t / decay) * level;
        }
    }

    /** A struck tone. */
    private static void ring(float[] o, float hz, float decay, float gain) {
        for (int i = 0; i < o.length; i++) { float t = i / (float) RATE; o[i] += (float) (Math.sin(t * hz * 2 * Math.PI) * Math.exp(-t / decay) * Math.min(1, t / .001f)) * gain; }
    }

    /** A soft, round beep. */
    private static void blip(float[] o, float at, float hz, float decay, float gain) {
        for (int i = (int) (at * RATE); i < o.length; i++) {
            double t = i / (double) RATE - at;
            o[i] += (Math.sin(t * hz * 2 * Math.PI) + .15 * Math.sin(t * hz * 4 * Math.PI)) * Math.min(1, t / .004) * Math.exp(-t / decay) * gain;
        }
    }

    /** Removes any offset, brings the peak to one level, and fades the end so it never stops with a click. */
    private static float[] finish(float[] o) {
        float lp = 0, peak = 1e-6f;
        for (int i = 0; i < o.length; i++) { lp += (o[i] - lp) * .008f; o[i] -= lp; peak = Math.max(peak, Math.abs(o[i])); } // Cuts below about 55 Hz.
        int fade = Math.min(o.length / 4, RATE / 50);
        for (int i = 0; i < o.length; i++) {
            o[i] = (float) Math.tanh(o[i] / peak * 1.3f) * .9f;
            if (i > o.length - fade) o[i] *= (o.length - i) / (float) fade;
        }
        return o;
    }
}
