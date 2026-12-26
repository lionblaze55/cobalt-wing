package io.github.lionblaze55.cobaltwing.core;

import java.util.Random;

/**
 * All sound is synthesized live: weapons, explosions, engine, and a generative score. There are no audio
 * files. fill() runs on the audio thread; the setters and play() are called from the game thread.
 */
public final class Synth {
    public static final int RATE = 44100;
    public static final int S_PULSE = 0, S_BEAM = 1, S_SCATTER = 2, S_BOOM = 3, S_BIG_BOOM = 4, S_HIT = 5, S_LAUNCH = 6, S_FLARE = 7, S_LOCK = 8, S_LOCKED = 9, S_WARN = 10, S_CLICK = 11, S_THUNDER = 12, S_ENEMY = 13;

    private static final class Voice { int kind; float t, dur, gain, phase, phase2, pan; boolean on; float lp; }
    private final Voice[] voices = new Voice[28];
    private final Random rng = new Random(1);
    private final int[] queueKind = new int[64]; private final float[] queueGain = new float[64];
    private volatile int qHead; private int qTail;

    public volatile float masterVolume = .8f, musicVolume = .5f, engineLevel = 0, enginePitch = .5f, intensity = 0;
    public volatile boolean musicOn = true;

    private float engPhase, engLp;
    private float mt, step; private int stepIdx, chord;
    private final float[] droneP = new float[3];
    private float arpP, arpEnv, arpFreq, bassP, bassEnv, bassFreq, padLfo;
    private final float[] delay = new float[RATE / 2 * 2]; private int dp;
    private static final float[][] CHORDS = {{55f, 65.41f, 82.41f}, {43.65f, 65.41f, 87.31f}, {49f, 73.42f, 98f}, {41.2f, 61.74f, 82.41f}};
    private static final float[] SCALE = {0, 3, 5, 7, 10, 12, 15, 17};

    public Synth() { for (int i = 0; i < voices.length; i++) voices[i] = new Voice(); }

    /** Thread-safe from one producer thread. */
    public void play(int kind, float gain) {
        int h = qHead;
        queueKind[h & 63] = kind; queueGain[h & 63] = gain;
        qHead = h + 1;
    }

    private void start(int kind, float gain) {
        Voice v = null;
        for (Voice c : voices) if (!c.on) { v = c; break; }
        if (v == null) { v = voices[0]; for (Voice c : voices) if (c.t / c.dur > v.t / v.dur) v = c; }
        v.on = true; v.kind = kind; v.t = 0; v.gain = gain; v.phase = 0; v.phase2 = 0; v.lp = 0;
        switch (kind) {
            case S_PULSE: v.dur = .11f; break;
            case S_ENEMY: v.dur = .10f; break;
            case S_BEAM: v.dur = .22f; break;
            case S_SCATTER: v.dur = .09f; break;
            case S_BOOM: v.dur = .9f; break;
            case S_BIG_BOOM: v.dur = 2.2f; break;
            case S_HIT: v.dur = .1f; break;
            case S_LAUNCH: v.dur = .65f; break;
            case S_FLARE: v.dur = .35f; break;
            case S_LOCK: v.dur = .05f; break;
            case S_LOCKED: v.dur = .2f; break;
            case S_WARN: v.dur = .14f; break;
            case S_THUNDER: v.dur = 2.5f; break;
            default: v.dur = .035f;
        }
    }

    /** Fills a mono buffer of signed 16-bit samples. */
    public void fill(short[] out, int n) {
        while (qTail != qHead) { start(queueKind[qTail & 63], queueGain[qTail & 63]); qTail++; }
        float dt = 1f / RATE, vol = masterVolume, mus = musicOn ? musicVolume : 0, eng = engineLevel, ep = enginePitch;
        for (int i = 0; i < n; i++) {
            float s = 0;
            for (Voice v : voices) if (v.on) s += voice(v, dt);
            // Engine: filtered noise plus a low saw
            engPhase += (42 + ep * 70) * dt; if (engPhase > 1) engPhase -= 1;
            engLp += ((rng.nextFloat() * 2 - 1) - engLp) * (.03f + ep * .05f);
            s += (engLp * 1.3f + (engPhase * 2 - 1) * .07f) * eng * .34f;
            s += music(dt) * mus;
            s *= vol;
            s = s / (1 + Math.abs(s) * .6f); // Soft clip so stacked explosions do not crackle.
            out[i] = (short) (s * 30000);
        }
    }

    private float voice(Voice v, float dt) {
        float p = v.t / v.dur;
        if (p >= 1) { v.on = false; return 0; }
        float env = (1 - p), s;
        switch (v.kind) {
            case S_PULSE: case S_ENEMY: {
                float f = (v.kind == S_PULSE ? 1500 : 820) * (1 - p * .72f);
                v.phase += f * dt; v.phase -= (int) v.phase;
                s = (v.phase < .5f ? .5f : -.5f) * env * env;
                break;
            }
            case S_BEAM: {
                float f = 2300 * (1 - p * .85f);
                v.phase += f * dt; v.phase2 += f * 1.01f * dt; v.phase -= (int) v.phase; v.phase2 -= (int) v.phase2;
                s = ((v.phase * 2 - 1) + (v.phase2 * 2 - 1)) * .26f * env;
                break;
            }
            case S_SCATTER: {
                v.lp += ((rng.nextFloat() * 2 - 1) - v.lp) * .4f;
                s = v.lp * env * env * 1.2f;
                break;
            }
            case S_BOOM: case S_BIG_BOOM: case S_THUNDER: {
                float cut = v.kind == S_BOOM ? .07f : .035f;
                cut = cut * (1 - p * .8f) + .004f;
                v.lp += ((rng.nextFloat() * 2 - 1) - v.lp) * cut;
                v.phase += (58 * (1 - p * .7f)) * dt; v.phase -= (int) v.phase;
                float thump = (float) Math.sin(v.phase * 6.2832f) * Math.max(0, 1 - p * 3.5f);
                s = (v.lp * 3.4f + thump * .9f) * env * env;
                break;
            }
            case S_HIT: {
                v.lp += ((rng.nextFloat() * 2 - 1) - v.lp) * .6f;
                s = v.lp * env * .6f;
                break;
            }
            case S_LAUNCH: {
                v.lp += ((rng.nextFloat() * 2 - 1) - v.lp) * (.1f + p * .2f);
                s = v.lp * 1.1f * (float) Math.sin(Math.min(1, p * 8) * 1.57f) * env;
                break;
            }
            case S_FLARE: {
                v.phase += (2600 + rng.nextFloat() * 1600) * dt; v.phase -= (int) v.phase;
                s = (v.phase < .5f ? .25f : -.25f) * env;
                break;
            }
            case S_LOCK: { v.phase += 1760 * dt; v.phase -= (int) v.phase; s = (v.phase < .5f ? .3f : -.3f) * env; break; }
            case S_LOCKED: { v.phase += (p < .5f ? 1760 : 2350) * dt; v.phase -= (int) v.phase; s = (v.phase < .5f ? .28f : -.28f) * (float) Math.min(1, env * 4); break; }
            case S_WARN: { v.phase += 980 * dt; v.phase -= (int) v.phase; s = (v.phase < .5f ? .34f : -.34f) * (float) Math.min(1, env * 5); break; }
            default: { v.phase += 1100 * dt; v.phase -= (int) v.phase; s = (v.phase < .5f ? .22f : -.22f) * env; }
        }
        v.t += dt;
        return s * v.gain;
    }

    /** Slow brooding drone, with a bass pulse and a delayed arpeggio that come in as combat heats up. */
    private float music(float dt) {
        mt += dt; step += dt;
        float beat = .24f;
        if (step > beat) {
            step -= beat; stepIdx++;
            if (stepIdx % 32 == 0) chord = (chord + 1) % CHORDS.length;
            float[] c = CHORDS[chord];
            if (stepIdx % 4 == 0 || (stepIdx % 8 == 3)) { bassFreq = c[0]; bassEnv = 1; }
            int pat = (stepIdx * 5 + (stepIdx >> 3) * 3) % SCALE.length;
            if (stepIdx % 2 == 0 || rng.nextFloat() < .35f) { arpFreq = c[0] * 4 * (float) Math.pow(2, SCALE[pat] / 12f); arpEnv = 1; }
        }
        float[] c = CHORDS[chord];
        padLfo += dt * .13f;
        float pad = 0;
        for (int k = 0; k < 3; k++) {
            droneP[k] += c[k] * (1 + k * .002f) * dt; droneP[k] -= (int) droneP[k];
            pad += (droneP[k] * 2 - 1) * (.08f + .03f * (float) Math.sin(padLfo + k));
        }
        bassP += bassFreq * dt; bassP -= (int) bassP;
        bassEnv *= .99988f;
        float bass = (bassP < .5f ? 1 : -1) * bassEnv * bassEnv * .16f * (.35f + intensity * .75f);
        arpP += arpFreq * dt; arpP -= (int) arpP;
        arpEnv *= .99982f;
        float arp = ((arpP * 2 - 1)) * arpEnv * arpEnv * .13f * (.2f + intensity * .9f);
        int dl = (int) (RATE * beat * 1.5f);
        int r = dp - dl; if (r < 0) r += delay.length;
        float wet = delay[r];
        delay[dp] = arp + wet * .45f;
        dp = (dp + 1) % delay.length;
        return pad * .75f + bass + arp + wet * .5f;
    }
}
