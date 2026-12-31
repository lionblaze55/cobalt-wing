package io.github.lionblaze55.cobaltwing.sound;

import io.github.lionblaze55.cobaltwing.core.V3;

/**
 * Mixes the sound effects (see Sound) with the engine and the music, which are generated live (see Engine and Music).
 * fill() runs on the audio thread; the setters and play() are called from the game thread.
 */
public final class Synth {
    /** Samples a second. */
    public static final int RATE = 44100;
    /** How many sounds can play at once. */
    private final Voice[] voices = new Voice[24];
    // Sounds asked for by the game's thread, going around. The sound thread takes them out in fill().
    private final Sound[] queueSound = new Sound[64];
    private final float[] queueGain = new float[64], queuePan = new float[64], queuePitch = new float[64];
    private volatile int qHead;
    private int qTail;
    private int seed = 12345;

    /** The samples by sound and take, or null until they are loaded. */
    private volatile short[][][] samples;
    /** Loads them, so that the game doesn't have to wait. */
    private final Thread loader;

    /** The pieces of music. Set track to pick one; a change fades the old piece out and starts the new one. */
    public static final int M_TITLE = Score.TITLE,
            M_HANGAR = Score.HANGAR,
            M_BRIEF = Score.BRIEF,
            M_INTERCEPT = Score.INTERCEPT,
            M_DRIFT = Score.DRIFT,
            M_SLINGSHOT = Score.SLINGSHOT,
            M_SIEGE = Score.SIEGE,
            M_VICTORY = Score.VICTORY,
            M_DEFEAT = Score.DEFEAT,
            M_COUNT = Score.COUNT;

    /** What the game sets, from 0 to 1. The engine's pitch follows the speed. */
    public volatile float masterVolume = .8f, musicVolume = .5f, engineLevel = 0, enginePitch = .5f, engineBoost = 0;
    /** Battle music: intensity brings its layers in, tension adds an edge, muffle dulls any piece (the pause menu). */
    public volatile float intensity = 0, tension = 0, muffle = 0;

    public volatile int track = M_TITLE;
    public volatile boolean musicOn = true;

    private final Music music = new Music();
    private final Engine engine = new Engine();
    private final Reverb reverb = new Reverb();
    // The two volumes on their way to what is set, and how far a big bang pushes the music down.
    private float vol, mus;
    private float duck;
    /** One turn of a sine wave, to look up. */
    private static final float[] SINE = new float[2050];

    public Synth() {
        for (int i = 0; i < voices.length; i++) {
            voices[i] = new Voice();
        }
        loader = new Thread(() -> samples = SoundFile.load(), "sounds");
        loader.setDaemon(true);
        loader.start();
    }

    // ---- Playing sounds ----

    /** Waits until the effects are loaded. The game doesn't need this: a sound before that is just skipped. */
    public void await() {
        try {
            loader.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void play(Sound sound, float gain) {
        play(sound, gain, 0, 1);
    }

    public void play(Sound sound, float gain, float pan) {
        play(sound, gain, pan, 1);
    }

    /**
     * pan runs from -1 (left) to 1 (right); pitch 1 is as recorded, 2 an octave up. Thread-safe from one producer
     * thread.
     */
    public void play(Sound sound, float gain, float pan, float pitch) {
        int h = qHead;
        queueSound[h & 63] = sound;
        queueGain[h & 63] = gain;
        queuePan[h & 63] = V3.clamp(pan, -1, 1);
        queuePitch[h & 63] = V3.clamp(pitch, .4f, 2.5f);
        qHead = h + 1;
    }

    /** Gives a sound a voice. When all are busy it takes the one that is closest to its end. */
    private void start(Sound sound, float gain, float pan, float pitch) {
        if (samples == null) {
            return;
        }
        short[][] takes = samples[sound.ordinal()];
        Voice v = null;
        for (Voice c : voices) {
            if (c.data == null) {
                v = c;
                break;
            }
        }
        if (v == null) {
            v = voices[0];
            for (Voice c : voices) {
                if (c.pos / c.data.length > v.pos / v.data.length) {
                    v = c;
                }
            }
        }
        v.data = takes[(int) (random() * takes.length)];
        v.pos = 0;
        // Small pitch changes keep repeated shots from sounding like a machine.
        v.speed = pitch * (1 + (random() - .5f) * 2 * sound.jitter);
        float level = gain * .55f * sound.level / SoundFile.FULL;
        v.left = level * (float) Math.sqrt(1 - pan * .8f);
        v.right = level * (float) Math.sqrt(1 + pan * .8f);
        v.send = level * sound.send;
        // A big bang close by pushes the music down for a moment, so it lands.
        if ((sound == Sound.BOOM || sound == Sound.BIG_BOOM || sound == Sound.DEATH) && gain > .5f) {
            duck = Math.max(duck, Math.min(.6f, gain * .6f));
        }
    }

    private float random() {
        seed = seed * 1664525 + 1013904223;
        return (seed >>> 8) / 16777216f;
    }

    // ---- Mixing ----

    /** With the sound turned all the way down there is nothing to work out. The music picks up where it was. */
    private void hush(short[] out, int n) {
        for (Voice v : voices) {
            v.data = null;
        }
        java.util.Arrays.fill(out, 0, n * 2, (short) 0);
    }

    /** Fills n frames of interleaved stereo 16-bit samples. */
    public void fill(short[] out, int n) {
        while (qTail != qHead) {
            start(queueSound[qTail & 63], queueGain[qTail & 63], queuePan[qTail & 63], queuePitch[qTail & 63]);
            qTail++;
        }
        float volTo = masterVolume, musTo = musicOn ? musicVolume : 0;
        if (volTo <= 0 && vol < .0001f) {
            hush(out, n);
            return;
        }
        engine.set(engineLevel, enginePitch, engineBoost);
        music.set(track, intensity, tension, muffle);
        for (int i = 0; i < n; i++) {
            vol += (volTo - vol) * .001f;
            mus += (musTo - mus) * .0005f;
            float l = 0, r = 0, send = 0;
            for (Voice v : voices) {
                if (v.data == null) {
                    continue;
                }
                int k = (int) v.pos;
                if (k + 1 >= v.data.length) {
                    v.data = null;
                    continue;
                }
                float f = v.pos - k, s = v.data[k] + (v.data[k + 1] - v.data[k]) * f;
                l += s * v.left;
                r += s * v.right;
                send += s * v.send;
                v.pos += v.speed;
            }
            engine.step();
            l += engine.left;
            r += engine.right;
            if (mus > .001f) {
                music.step();
                duck *= .99996f;
                float m = mus * (1 - duck);
                l += music.left * m;
                r += music.right * m;
                send += music.send * m;
            }
            reverb.step(send);
            out[i * 2] = (short) (limit((l + reverb.left) * vol) * 32000);
            out[i * 2 + 1] = (short) (limit((r + reverb.right) * vol) * 32000);
        }
    }

    /** Leaves normal levels alone and rounds off peaks, so stacked explosions don't crackle. */
    static float limit(float x) {
        float a = Math.abs(x);
        if (a <= .5f) {
            return x;
        }
        float y = .5f + .5f * (1 - 1 / (1 + (a - .5f) * 2));
        return x < 0 ? -y : y;
    }

    public static String trackName(int track) {
        return Score.TRACKS[track].name;
    }

    private static final class Voice {
        short[] data;
        float pos, speed, left, right, send;
    }

    // ---- Building blocks ----

    static {
        for (int i = 0; i < SINE.length; i++) {
            SINE[i] = (float) Math.sin(i * Math.PI * 2 / 2048);
        }
    }

    /** Sine of a phase that runs from 0 to 1. */
    static float sine(float phase) {
        float p = phase * 2048;
        int i = (int) p;
        return SINE[i] + (SINE[i + 1] - SINE[i]) * (p - i);
    }

    /** One sample of a sawtooth with its corner rounded off (PolyBLEP). A plain one buzzes harshly. */
    static float saw(float phase, float inc) {
        float s = phase * 2 - 1;
        if (phase < inc) {
            float t = phase / inc;
            s -= t + t - t * t - 1;
        } else if (phase > 1 - inc) {
            float t = (phase - 1) / inc;
            s -= t * t + t + t + 1;
        }
        return s;
    }

    /** Two-pole filter. Gives a low-pass and a band-pass output. */
    static final class Filter {
        float low, band;
        private float f, q = 1.2f;

        void set(float hz, float damping) {
            f = 2 * (float) Math.sin(Math.PI * Math.min(hz, RATE / 7f) / RATE);
            q = damping;
        }

        float step(float x) {
            low += f * band;
            band += f * (x - low - q * band);
            return low;
        }
    }

    // ---- The engine ----

    /**
     * A deep, smooth thrum. Two stacks of soft harmonics run a hair apart in pitch, so they drift in and out of
     * step and the sound throbs slowly, like a pair of engines. Speed raises the pitch, brightens the tone and
     * quickens the throb. There is no hiss: the only noise is a low rumble, plus a roar while boosting.
     */
    private static final class Engine {
        float left, right;
        // Strength of each harmonic. The lowest is kept down: phone speakers can't play it.
        private static final float[] PART = {.6f, 1, .7f, .42f, .24f, .1f};
        private float level, pitch, boost, levelTo, pitchTo, boostTo, a, b;
        private int seed = 777, tick;
        private final Filter rumble = new Filter(), roar = new Filter(), roarLow = new Filter();

        void set(float l, float p, float bo) {
            levelTo = l;
            pitchTo = p;
            boostTo = bo;
        }

        private float noise() {
            seed = seed * 1664525 + 1013904223;
            return seed / 2147483648f;
        }

        private static float stack(float phase, float bright) {
            float s = sine(phase) * PART[0];
            for (int n = 2; n <= PART.length; n++) {
                float q = phase * n;
                q -= (int) q;
                s += sine(q) * PART[n - 1] * bright;
            }
            return s;
        }

        void step() {
            // Eases, so it spools up and down.
            level += (levelTo - level) * .00008f;
            pitch += (pitchTo - pitch) * .00006f;
            boost += (boostTo - boost) * .0003f;
            if (level < .001f) {
                left = right = 0;
                return;
            }
            if ((tick++ & 63) == 0) {
                rumble.set(140, 1.2f);
                roar.set(240 + 140 * boost, .9f);
                roarLow.set(650, 1.2f);
            }
            float hz = 48 + 40 * pitch, apart = .4f + .9f * pitch;
            a += (hz - apart / 2) / RATE;
            if (a >= 1) {
                a -= 1;
            }
            b += (hz + apart / 2) / RATE;
            if (b >= 1) {
                b -= 1;
            }
            float bright = Math.min(1.3f, .35f + .7f * pitch + .3f * boost);
            float x = stack(a, bright), y = stack(b, bright);
            roar.step(noise());
            float under = rumble.step(noise()) * 2 + roarLow.step(roar.band) * 4 * boost;
            float g = level * (.8f + .12f * boost) * .042f;
            // The second stack is quieter, so the throb is gentle.
            left = (x * .85f + y * .15f + under) * g;
            right = (x * .7f + y * .3f + under) * g;
        }
    }

    // ---- The echo of the room ----

    /** A plain hall: eight damped echoes per frame, spread over both ears, then smeared. */
    private static final class Reverb {
        float left, right;
        private static final int[] SIZE = {1557, 1617, 1491, 1422, 1277, 1356, 1188, 1116};
        private final float[][] comb = new float[8][];
        private final int[] at = new int[8];
        private final float[] damp = new float[8];
        private final float[][] pass = {new float[556], new float[441], new float[579], new float[464]};
        private final int[] pa = new int[4];

        Reverb() {
            for (int i = 0; i < 8; i++) {
                comb[i] = new float[SIZE[i]];
            }
        }

        void step(float in) {
            // Keeps the tail out of very slow denormal numbers.
            float l = 0, r = 0;
            in += 1e-9f;
            for (int i = 0; i < 8; i++) {
                float[] c = comb[i];
                int k = at[i];
                float y = c[k];
                damp[i] = y * .6f + damp[i] * .4f;
                c[k] = in + damp[i] * .82f;
                at[i] = k + 1 == c.length ? 0 : k + 1;
                if ((i & 1) == 0) {
                    l += y;
                } else {
                    r += y;
                }
            }
            left = smear(2, smear(0, l)) * .16f;
            right = smear(3, smear(1, r)) * .16f;
        }

        private float smear(int i, float x) {
            float[] b = pass[i];
            int k = pa[i];
            float y = b[k];
            b[k] = x + y * .5f;
            pa[i] = k + 1 == b.length ? 0 : k + 1;
            return y - x * .5f;
        }
    }
}
