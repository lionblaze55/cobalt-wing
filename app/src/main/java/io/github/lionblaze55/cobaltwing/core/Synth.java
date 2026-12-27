package io.github.lionblaze55.cobaltwing.core;

/**
 * All sound is made by code; there are no audio files. Effects are rendered once into memory when the game
 * starts (see Sfx) and mixed here together with the engine and the music, which are generated live.
 * fill() runs on the audio thread; the setters and play() are called from the game thread.
 */
public final class Synth {
    public static final int RATE = 44100;
    public static final int S_PULSE = 0, S_BEAM = 1, S_SCATTER = 2, S_BOOM = 3, S_BIG_BOOM = 4, S_HIT = 5, S_LAUNCH = 6, S_FLARE = 7, S_LOCK = 8, S_LOCKED = 9, S_WARN = 10, S_CLICK = 11, S_THUNDER = 12, S_ENEMY = 13, S_BOOST = 14, S_TICK = 15, S_KILL = 16, KINDS = 17;

    /** How much of each effect goes to the reverb. Beeps stay dry so they read clearly. */
    private static final float[] REVERB = {.16f, .22f, .2f, .3f, .35f, .1f, .25f, .25f, .06f, .12f, .06f, 0, .4f, .3f, .2f, 0, .22f};

    private static final class Voice { float[] data; float pos, speed, left, right, send; }
    private final Voice[] voices = new Voice[24];
    private final int[] queueKind = new int[64]; private final float[] queueGain = new float[64], queuePan = new float[64];
    private volatile int qHead; private int qTail;
    private int seed = 12345;

    private volatile float[][][] bank; // [kind][variant], once rendered.
    private final Thread loader;

    public volatile float masterVolume = .8f, musicVolume = .5f, engineLevel = 0, enginePitch = .5f, engineBoost = 0, intensity = 0;
    public volatile boolean musicOn = true;

    private final Music music = new Music();
    private final Engine engine = new Engine();
    private final Reverb reverb = new Reverb();
    private float vol, mus;

    public Synth() {
        for (int i = 0; i < voices.length; i++) voices[i] = new Voice();
        loader = new Thread(new Runnable() { @Override public void run() { bank = Sfx.renderAll(); } }, "sfx");
        loader.setDaemon(true);
        loader.start();
    }

    /** Waits until the effects are ready. The game doesn't need this: early sounds are just skipped. */
    public void await() { try { loader.join(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    public void play(int kind, float gain) { play(kind, gain, 0); }

    /** pan runs from -1 (left) to 1 (right). Thread-safe from one producer thread. */
    public void play(int kind, float gain, float pan) {
        int h = qHead;
        queueKind[h & 63] = kind; queueGain[h & 63] = gain; queuePan[h & 63] = V3.clamp(pan, -1, 1);
        qHead = h + 1;
    }

    private float random() { seed = seed * 1664525 + 1013904223; return (seed >>> 8) / 16777216f; }

    private void start(int kind, float gain, float pan) {
        float[][][] b = bank;
        if (b == null) return;
        Voice v = null;
        for (Voice c : voices) if (c.data == null) { v = c; break; }
        if (v == null) { v = voices[0]; for (Voice c : voices) if (c.pos / c.data.length > v.pos / v.data.length) v = c; }
        v.data = b[kind][(int) (random() * b[kind].length)];
        v.pos = 0;
        boolean beep = kind == S_LOCK || kind == S_LOCKED || kind == S_WARN || kind == S_CLICK || kind == S_TICK || kind == S_KILL;
        v.speed = beep ? 1 : .94f + random() * .12f; // Small pitch changes keep repeated shots from sounding like a machine.
        v.left = gain * .55f * (float) Math.sqrt(1 - pan * .8f);
        v.right = gain * .55f * (float) Math.sqrt(1 + pan * .8f);
        v.send = gain * .55f * REVERB[kind];
    }

    /** Fills n frames of interleaved stereo 16-bit samples. */
    public void fill(short[] out, int n) {
        while (qTail != qHead) { start(queueKind[qTail & 63], queueGain[qTail & 63], queuePan[qTail & 63]); qTail++; }
        float volTo = masterVolume, musTo = musicOn ? musicVolume : 0;
        engine.set(engineLevel, enginePitch, engineBoost);
        music.set(intensity);
        for (int i = 0; i < n; i++) {
            vol += (volTo - vol) * .001f; mus += (musTo - mus) * .0005f;
            float l = 0, r = 0, send = 0;
            for (Voice v : voices) {
                if (v.data == null) continue;
                int k = (int) v.pos;
                if (k + 1 >= v.data.length) { v.data = null; continue; }
                float f = v.pos - k, s = v.data[k] + (v.data[k + 1] - v.data[k]) * f;
                l += s * v.left; r += s * v.right; send += s * v.send;
                v.pos += v.speed;
            }
            engine.step();
            l += engine.left; r += engine.right;
            if (mus > .001f) {
                music.step();
                l += music.left * mus; r += music.right * mus; send += music.send * mus;
            }
            reverb.step(send);
            out[i * 2] = (short) (limit((l + reverb.left) * vol) * 32000);
            out[i * 2 + 1] = (short) (limit((r + reverb.right) * vol) * 32000);
        }
    }

    /** Leaves normal levels alone and rounds off peaks, so stacked explosions don't crackle. */
    static float limit(float x) {
        float a = Math.abs(x);
        if (a <= .5f) return x;
        float y = .5f + .5f * (1 - 1 / (1 + (a - .5f) * 2));
        return x < 0 ? -y : y;
    }

    // ---- Building blocks -------------------------------------------------------------------
    private static final float[] SINE = new float[2050];
    static { for (int i = 0; i < SINE.length; i++) SINE[i] = (float) Math.sin(i * Math.PI * 2 / 2048); }
    /** Sine of a phase that runs from 0 to 1. */
    static float sine(float phase) { float p = phase * 2048; int i = (int) p; return SINE[i] + (SINE[i + 1] - SINE[i]) * (p - i); }

    /** One sample of a sawtooth with its corner rounded off (PolyBLEP). A plain one buzzes harshly. */
    static float saw(float phase, float inc) {
        float s = phase * 2 - 1;
        if (phase < inc) { float t = phase / inc; s -= t + t - t * t - 1; }
        else if (phase > 1 - inc) { float t = (phase - 1) / inc; s -= t * t + t + t + 1; }
        return s;
    }

    /** Two-pole filter. Gives a low-pass and a band-pass output. */
    static final class Filter {
        float low, band; private float f, q = 1.2f;
        void set(float hz, float damping) { f = 2 * (float) Math.sin(Math.PI * Math.min(hz, RATE / 7f) / RATE); q = damping; }
        float step(float x) { low += f * band; band += f * (x - low - q * band); return low; }
    }

    // ---- Engine ----------------------------------------------------------------------------
    /**
     * A deep, smooth thrum. Two stacks of soft harmonics run a hair apart in pitch, so they drift in and out of
     * step and the sound throbs slowly, like a pair of engines. Speed raises the pitch, brightens the tone and
     * quickens the throb. There is no hiss: the only noise is a low rumble, plus a roar while boosting.
     */
    private static final class Engine {
        float left, right;
        private static final float[] PART = {.6f, 1, .7f, .42f, .24f, .1f}; // Strength of each harmonic. The lowest is kept down: phone speakers can't play it.
        private float level, pitch, boost, levelTo, pitchTo, boostTo, a, b;
        private int seed = 777, tick;
        private final Filter rumble = new Filter(), roar = new Filter(), roarLow = new Filter();

        void set(float l, float p, float bo) { levelTo = l; pitchTo = p; boostTo = bo; }
        private float noise() { seed = seed * 1664525 + 1013904223; return seed / 2147483648f; }

        private static float stack(float phase, float bright) {
            float s = sine(phase) * PART[0];
            for (int n = 2; n <= PART.length; n++) { float q = phase * n; q -= (int) q; s += sine(q) * PART[n - 1] * bright; }
            return s;
        }

        void step() {
            level += (levelTo - level) * .00008f; pitch += (pitchTo - pitch) * .00006f; boost += (boostTo - boost) * .0003f; // Eases, so it spools up and down.
            if (level < .001f) { left = right = 0; return; }
            if ((tick++ & 63) == 0) { rumble.set(140, 1.2f); roar.set(240 + 140 * boost, .9f); roarLow.set(650, 1.2f); }
            float hz = 48 + 40 * pitch, apart = .4f + .9f * pitch;
            a += (hz - apart / 2) / RATE; if (a >= 1) a -= 1;
            b += (hz + apart / 2) / RATE; if (b >= 1) b -= 1;
            float bright = Math.min(1.3f, .35f + .7f * pitch + .3f * boost);
            float x = stack(a, bright), y = stack(b, bright);
            roar.step(noise());
            float under = rumble.step(noise()) * 2 + roarLow.step(roar.band) * 4 * boost;
            float g = level * (.8f + .12f * boost) * .042f;
            left = (x * .85f + y * .15f + under) * g; // The second stack is quieter, so the throb is gentle.
            right = (x * .7f + y * .3f + under) * g;
        }
    }

    // ---- Music -----------------------------------------------------------------------------
    /**
     * A slow, dark synth score in D minor: wide pads and a deep bass all the time, then a pulsing bass line,
     * bells and a soft kick that fade in as enemies get close.
     */
    private static final class Music {
        float left, right, send;
        private static final int VOICES = 4, STEPS_PER_CHORD = 32;
        private static final float[][] PAD = {{146.83f, 174.61f, 220f, 329.63f}, {116.54f, 174.61f, 220f, 293.66f}, {98f, 146.83f, 233.08f, 349.23f}, {110f, 164.81f, 196f, 261.63f}};
        private static final float[] ROOT = {36.71f, 58.27f, 49f, 55f};
        private static final int[] BELLS = {0, 2, 3, 1, 2, 3, 0, 3};
        private static final int STEP = (int) (RATE * 60 / 96f / 4); // Sixteenth notes at 96 beats per minute.

        private int count = STEP - 1, idx = -1, chord = 0;
        private float heat, heatTo, lfo;
        private final float[] freq = PAD[0].clone(), pl = new float[VOICES], pr = {.3f, .6f, .1f, .8f};
        private final Filter fl = new Filter(), fr = new Filter(), bassF = new Filter();
        private float subP, subHz = ROOT[0], bassP, bassHz = ROOT[0] * 2, bassEnv;
        private float bellP, bellM, bellHz = 440, bellEnv, bellPan = .5f, kickP, kickEnv, kickHz, duck;
        private final float[] echoL = new float[STEP * 3], echoR = new float[STEP * 3]; private int ep;

        void set(float intensity) { heatTo = intensity; }

        private void nextStep() {
            idx++;
            if (idx % STEPS_PER_CHORD == 0) chord = idx / STEPS_PER_CHORD % PAD.length;
            int s = idx % 16;
            if (s % 2 == 0) { bassEnv = s % 8 == 0 ? 1 : .7f; bassHz = ROOT[chord] * (s == 14 ? 3 : 2); }
            if (s % 4 == 0) { kickEnv = 1; kickP = 0; kickHz = 170; if (heat > .3f) duck = Math.min(1, heat); }
            // Calm: a bell now and then. Fighting: a steady figure.
            boolean calm = s == 0 || s == 6 || s == 11;
            if (calm || heat > .35f && s % 2 == 0) { bellEnv = 1; bellP = bellM = 0; bellHz = PAD[chord][BELLS[(idx + idx / 16) % BELLS.length]] * (s % 8 == 6 ? 4 : 2); bellPan = 1 - bellPan; }
        }

        void step() {
            if (++count >= STEP) { count = 0; nextStep(); }
            heat += (heatTo - heat) * .00003f;
            lfo += .05f / RATE; if (lfo >= 1) lfo -= 1;
            if ((count & 63) == 0) {
                float open = 750 + 350 * sine(lfo) + heat * 900;
                fl.set(open, 1.1f); fr.set(open * 1.06f, 1.1f);
                bassF.set(220 + bassEnv * bassEnv * (500 + heat * 500), .8f);
            }
            // Pads: two slightly different sawtooths per note, one per ear, behind a low-pass.
            float l = 0, r = 0;
            for (int v = 0; v < VOICES; v++) {
                freq[v] += (PAD[chord][v] - freq[v]) * .00025f; // Glides to the next chord.
                float a = freq[v] * .9975f / RATE, b = freq[v] * 1.0025f / RATE;
                pl[v] += a; if (pl[v] >= 1) pl[v] -= 1;
                pr[v] += b; if (pr[v] >= 1) pr[v] -= 1;
                l += saw(pl[v], a); r += saw(pr[v], b);
            }
            duck *= .99985f;
            float under = 1 - duck * .45f;
            l = fl.step(l) * .085f * under; r = fr.step(r) * .085f * under;

            subHz += (ROOT[chord] * 2 - subHz) * .0004f;
            subP += subHz / RATE; if (subP >= 1) subP -= 1;
            float sub2 = subP * 2; if (sub2 >= 1) sub2 -= 1;
            float low = (sine(subP) * .09f + sine(sub2) * .05f) * under; // The octave above is for small speakers.

            float bi = bassHz / RATE;
            bassP += bi; if (bassP >= 1) bassP -= 1;
            bassEnv *= .99990f;
            low += bassF.step(saw(bassP, bi)) * bassEnv * .3f * heat * under;

            kickHz += (58 - kickHz) * .0012f;
            kickP += kickHz / RATE; if (kickP >= 1) kickP -= 1;
            kickEnv *= .99978f;
            low += sine(kickP) * kickEnv * .5f * Math.max(0, heat - .25f);

            // Bells: a sine nudged by another sine that dies away faster, through an echo that crosses sides.
            bellP += bellHz / RATE; if (bellP >= 1) bellP -= 1;
            bellM += bellHz * 2.001f / RATE; if (bellM >= 1) bellM -= 1;
            bellEnv *= .99986f;
            float ph = bellP + sine(bellM) * .10f * bellEnv * bellEnv; ph -= (float) Math.floor(ph);
            float attack = Math.min(1, count / 200f + (bellEnv < .96f ? 1 : 0));
            float bell = sine(ph) * bellEnv * bellEnv * attack * (.045f + heat * .04f);
            float el = echoL[ep], er = echoR[ep];
            echoL[ep] = bell * bellPan + er * .42f; echoR[ep] = bell * (1 - bellPan) + el * .42f;
            ep = (ep + 1) % echoL.length;
            left = l + low + bell * (1 - bellPan * .6f) + el * .6f;
            right = r + low + bell * (.4f + bellPan * .6f) + er * .6f;
            send = (l + r) * .22f + bell * .5f;
        }
    }

    // ---- Reverb ----------------------------------------------------------------------------
    /** A plain hall: eight damped echoes per frame, spread over both ears, then smeared. */
    private static final class Reverb {
        float left, right;
        private static final int[] SIZE = {1557, 1617, 1491, 1422, 1277, 1356, 1188, 1116};
        private final float[][] comb = new float[8][]; private final int[] at = new int[8]; private final float[] damp = new float[8];
        private final float[][] pass = {new float[556], new float[441], new float[579], new float[464]}; private final int[] pa = new int[4];
        Reverb() { for (int i = 0; i < 8; i++) comb[i] = new float[SIZE[i]]; }

        void step(float in) {
            float l = 0, r = 0; in += 1e-9f; // Keeps the tail out of very slow denormal numbers.
            for (int i = 0; i < 8; i++) {
                float[] c = comb[i]; int k = at[i];
                float y = c[k];
                damp[i] = y * .6f + damp[i] * .4f;
                c[k] = in + damp[i] * .82f;
                at[i] = k + 1 == c.length ? 0 : k + 1;
                if ((i & 1) == 0) l += y; else r += y;
            }
            left = smear(2, smear(0, l)) * .16f; right = smear(3, smear(1, r)) * .16f;
        }
        private float smear(int i, float x) {
            float[] b = pass[i]; int k = pa[i];
            float y = b[k]; b[k] = x + y * .5f;
            pa[i] = k + 1 == b.length ? 0 : k + 1;
            return y - x * .5f;
        }
    }
}
