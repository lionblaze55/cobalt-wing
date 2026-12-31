package io.github.lionblaze55.cobaltwing.sound;

import static io.github.lionblaze55.cobaltwing.sound.Score.*;

import io.github.lionblaze55.cobaltwing.core.V3;
import java.util.Arrays;

/**
 * Plays the pieces in Score with a small band of synthesizers: a pad, a sub bass, a plucked bass, an arpeggio,
 * bells, a lead and three drums. One piece plays at a time; asking for another fades the first out and starts
 * the new one from its first bar. step() makes one stereo sample and runs on the audio thread.
 */
final class Music {
    /** The sample that step() just made, and what the reverb gets of it. */
    float left, right, send;

    private static final int RATE = Synth.RATE;
    /** The piece that plays, its number, and the one that should. */
    private Track t;

    private int want = TITLE, cur = -1;
    /** What set() asked for, where they are on the way there, and how far the piece is faded in. */
    private float heatTo, tensionTo, muffleTo, heat, tension, muffle, fade;
    /** Samples into this sixteenth and how many it has, and a slow wave that moves the pad. */
    private float clock, stepLen, lfo;
    /** Which sixteenth and which bar of the piece this is, and samples so far. */
    private int step, bar, count, seed = 4242;
    /** How loud each layer is and where that is going. */
    private final float[] gain = new float[LAYERS], gainTo = new float[LAYERS];

    // The instruments. Hz is the note, Env how loud it still is, P where in its wave it is, and Atk how far it has
    // risen.
    private final float[] padHz = new float[4], freq = new float[4], pl = new float[4], pr = {.3f, .6f, .1f, .8f};
    private float padL, padR, bellsL, bellsR; // What they sound like in this sample
    private final Synth.Filter padFL = new Synth.Filter(),
            padFR = new Synth.Filter(),
            bassF = new Synth.Filter(),
            arpF = new Synth.Filter(),
            leadF = new Synth.Filter(),
            snareF = new Synth.Filter();
    private float subP, subHz = 73, rootHz = 73, bassP, bassHz = 73, bassEnv;
    private float arpP, arpHz = 440, arpEnv, arpAtk, arpPan = .3f;
    private final float[] bellP = new float[2],
            bellM = new float[2],
            bellHz = {440, 440},
            bellEnv = new float[2],
            bellPan = {.3f, .7f},
            bellAtk = new float[2];
    private int bellNext;
    private float leadA, leadB, leadC, leadHz = 440, leadTo = 440, leadEnv, leadGate, leadAge, leadFEnv, vibP;
    private float kickP, kickEnv, kickHz, duck, snareP, snareEnv, hatEnv, hatDecay = .9988f, hatLp;
    /** The echo, going around, and how long it is. */
    private final float[] echoL = new float[32768], echoR = new float[32768];

    private int ep, echoLen = 1;
    /** The mix after the filter that muffles it, and how far that is open. */
    private float ml, mr, mk = 1;

    // ---- The piece that plays ----

    /** piece is a Score number. heat, tension and muffle run from 0 to 1. */
    void set(int piece, float heat, float tension, float muffle) {
        want = piece;
        heatTo = heat;
        tensionTo = tension;
        muffleTo = muffle;
    }

    /** Starts a piece from its beginning. */
    private void load(int piece) {
        cur = piece;
        t = TRACKS[piece];
        stepLen = RATE * 60f / t.bpm / 4;
        clock = stepLen;
        step = -1;
        // The echo repeats a dotted eighth later.
        echoLen = Math.min(echoL.length, (int) (stepLen * 3));
        ep = 0;
        Arrays.fill(echoL, 0);
        Arrays.fill(echoR, 0);
        bassEnv = arpEnv = leadEnv = leadGate = leadFEnv = kickEnv = snareEnv = hatEnv = duck = 0;
        bellEnv[0] = bellEnv[1] = 0;
        for (int v = 0; v < 4; v++) {
            freq[v] = hz(t.pad[0][v]);
        }
        subHz = rootHz = hz(t.root[0]);
        Arrays.fill(gain, 0);
    }

    /** Fades out, loads the piece that is wanted, and fades in. */
    private void changePiece() {
        if (want != cur) {
            fade -= 1f / (RATE * .3f);
            if (fade <= 0) {
                fade = 0;
                load(want);
            }
        } else if (fade < 1) {
            fade = Math.min(1, fade + 1f / (RATE * .08f));
        }
    }

    /** One sample. Leaves it in left and right, and what goes to the reverb in send. */
    void step() {
        changePiece();
        if (++clock >= stepLen) {
            clock -= stepLen;
            nextStep();
        }
        heat += (heatTo - heat) * .00003f;
        tension += (tensionTo - tension) * .00003f;
        muffle += (muffleTo - muffle) * .0001f;
        for (int k = 0; k < LAYERS; k++) {
            gain[k] += (gainTo[k] - gain[k]) * .0004f;
        }
        if ((count++ & 63) == 0) {
            openFilters();
        }
        duck *= .99985f;
        float under = 1 - duck * .45f; // Everything low makes room for the kick.
        pad(under);
        float nz = noise(), low = sub(under) + bass(under) + kick(nz), snare = snare(nz), hat = hat(nz), arp = arp();
        bells();
        float lead = lead();

        // One echo for everything with a tune. It crosses from side to side.
        float el = echoL[ep], er = echoR[ep];
        echoL[ep] = bellsL + lead * .45f + arp * arpPan * .8f + er * .4f;
        echoR[ep] = bellsR + lead * .45f + arp * (1 - arpPan) * .8f + el * .4f;
        if (++ep >= echoLen) {
            ep = 0;
        }

        float xl = padL + low + snare + hat * .7f + arp * (1 - arpPan * .6f) + bellsL + lead + el * .55f;
        float xr = padR + low + snare + hat + arp * (.4f + arpPan * .6f) + bellsR + lead + er * .55f;
        // Muffled: behind the pause menu the music sounds like it is coming through a wall.
        ml += (xl - ml) * mk;
        mr += (xr - mr) * mk;
        float out = fade * (1 - .3f * muffle) * 1.35f;
        left = ml * out;
        right = mr * out;
        send = ((padL + padR) * .22f + (bellsL + bellsR) * .5f + lead * .35f + snare * .3f + arp * .25f) * out;
    }

    // ---- The next notes ----

    /** The next sixteenth of the piece: which instruments start a note, and which. */
    private void nextStep() {
        step++;
        if (step >= t.bars * 16) {
            step = t.loopFrom * 16;
        }
        bar = step >> 4;
        int s = step & 15;
        for (int k = 0; k < LAYERS; k++) {
            gainTo[k] = layer(k);
        }
        if (s == 0) {
            for (int v = 0; v < 4; v++) {
                padHz[v] = hz(t.pad[bar][v]);
            }
            rootHz = hz(t.root[bar]);
        }
        startBass(at(t.bass, bar, s), s);
        startArp(at(t.arp, bar, s), s);
        if (t.note[step] > 0) {
            startMelody(t.note[step]);
        }
        startDrums(s);
    }

    /** The letters are explained at the top of Score. */
    private void startBass(char c, int s) {
        if (c == '.') {
            return;
        }
        bassHz = hz(t.root[bar])
                * switch (c) {
                    case 'R' -> 2;
                    case 'f' -> 1.4983f;
                    case 's' -> 1.7818f;
                    case 't' -> t.third[bar];
                    default -> 1;
                };
        bassEnv = (s & 7) == 0 ? 1 : .78f;
    }

    /** Digits pick a note of the chord, letters the same an octave up. */
    private void startArp(char c, int s) {
        if (c == '.') {
            return;
        }
        boolean high = c >= 'a';
        arpHz = hz(t.pad[bar][(high ? c - 'a' : c - '0') & 3] + t.arpShift + (high ? 12 : 0));
        arpEnv = (s & 3) == 0 ? 1 : .8f;
        arpAtk = 0;
        arpPan = 1 - arpPan;
    }

    /** The bells and the lead play the same tune. */
    private void startMelody(int n) {
        // Two bells take turns, so a note rings on under the next one.
        int b = bellNext;
        bellNext = 1 - bellNext;
        bellHz[b] = hz(n + t.bellShift);
        bellEnv[b] = 1;
        bellP[b] = bellM[b] = 0;
        bellAtk[b] = 0;
        leadTo = hz(n + t.leadShift);
        // Slides only between joined notes.
        if (leadGate <= 0) {
            leadHz = leadTo;
        }
        leadGate = t.len[step] * stepLen - Math.min(stepLen * .5f, 1800);
        leadAge = 0;
        leadFEnv = 1;
    }

    /** x is a loud kick or snare. For the hat, - is soft and o rings on. */
    private void startDrums(int s) {
        char c = at(t.kick, bar, s);
        if (c != '.') {
            kickEnv = c == 'x' ? 1 : .6f;
            kickP = 0;
            kickHz = 260;
            duck = .9f * gain[KICK];
        }
        c = at(t.snare, bar, s);
        if (c != '.') {
            snareEnv = c == 'x' ? 1 : .5f;
        }
        c = at(t.hat, bar, s);
        if (c != '.') {
            hatEnv = c == '-' ? .45f : c == 'o' ? .9f : .8f;
            hatDecay = c == 'o' ? .9996f : .9988f;
        } else if (tension > .4f && (s & 1) == 1) {
            // Busier hats when an ace is about.
            hatEnv = .4f * tension;
            hatDecay = .9988f;
        }
    }

    /** How loud a layer is for the current heat. Each one has its own point where it comes in. */
    private float layer(int k) {
        if ((t.mask[bar] >> k & 1) == 0) {
            return 0;
        }
        if (t.fixed) {
            return 1;
        }
        switch (k) {
            case BASS -> {
                return smooth(.08f, .35f, heat);
            }
            case ARP -> {
                return smooth(.15f, .5f, heat);
            }
            case KICK -> {
                return smooth(.2f, .45f, heat);
            }
            case HAT -> {
                return smooth(.3f, .6f, heat);
            }
            case SNARE -> {
                return smooth(.45f, .75f, heat);
            }
            case LEAD -> {
                return smooth(.35f, .7f, heat);
            }
            // The lead takes the tune over from the bells.
            case BELL -> {
                return 1 - .85f * smooth(.35f, .7f, heat);
            }
            default -> {
                return 1;
            }
        }
    }

    private static char at(String[] p, int bar, int s) {
        return p[bar % p.length].charAt(s);
    }

    // ---- Instruments ----

    /** How bright each instrument is, brought up to date every 64 samples. */
    private void openFilters() {
        lfo = wrap(lfo + 64 * .05f / RATE);
        float h = t.fixed ? .35f : heat;
        float open = t.bright + 300 * Synth.sine(lfo) + h * 650 + tension * 300;
        padFL.set(open, 1.1f);
        padFR.set(open * 1.06f, 1.1f);
        bassF.set(300 + bassEnv * bassEnv * (900 + h * 900), .8f);
        arpF.set(600 + arpEnv * 2200, .9f);
        // Never darker than the note itself.
        leadF.set(Math.max(t.leadDark, leadHz * 2) + leadFEnv * t.leadSweep + tension * 500, 1f);
        snareF.set(1900, .7f);
        mk += (1 - .95f * muffle - mk) * .2f;
    }

    /** Two slightly different sawtooths per note, one per ear, behind a low-pass. Leaves them in padL and padR. */
    private void pad(float under) {
        float l = 0, r = 0;
        for (int v = 0; v < 4; v++) {
            freq[v] += (padHz[v] - freq[v]) * .00025f; // Glides to the next chord.
            float a = freq[v] * .9975f / RATE, b = freq[v] * 1.0025f / RATE;
            pl[v] = wrap(pl[v] + a);
            pr[v] = wrap(pr[v] + b);
            l += Synth.saw(pl[v], a);
            r += Synth.saw(pr[v], b);
        }
        float g = .046f * t.padLevel * gain[PAD] * under;
        padL = padFL.step(l) * g;
        padR = padFR.step(r) * g;
    }

    /** The root of the chord, very low. The octave above it is for small speakers. */
    private float sub(float under) {
        subHz += (rootHz - subHz) * .0004f;
        subP = wrap(subP + subHz / RATE);
        return (Synth.sine(subP) * .04f + Synth.sine(wrap(subP * 2)) * .05f) * under * gain[SUB];
    }

    private float bass(float under) {
        float by = bassHz / RATE;
        bassP = wrap(bassP + by);
        bassEnv *= .99990f;
        return bassF.step(Synth.saw(bassP, by)) * bassEnv * .22f * under * gain[BASS];
    }

    /**
     * A sine that drops fast from a knock to a thump, with a tick of noise on top. It stays above the range a phone
     * speaker loses.
     */
    private float kick(float nz) {
        kickHz += (72 - kickHz) * .0016f;
        kickP = wrap(kickP + kickHz / RATE);
        kickEnv *= .99974f;
        float k8 = kickEnv * kickEnv;
        k8 *= k8;
        k8 *= k8;
        return (Synth.sine(kickP) * kickEnv * .28f + nz * k8 * k8 * .09f) * gain[KICK];
    }

    /** A band of noise with a short low thump under it. */
    private float snare(float nz) {
        snareF.step(nz);
        snareP = wrap(snareP + 185f / RATE);
        snareEnv *= .9997f;
        return (snareF.band * .9f + Synth.sine(snareP) * snareEnv * .5f) * snareEnv * .3f * gain[SNARE];
    }

    /** Only the top of the noise. */
    private float hat(float nz) {
        hatLp += (nz - hatLp) * .45f;
        hatEnv *= hatDecay;
        return (nz - hatLp) * hatEnv * hatEnv * .13f * gain[HAT];
    }

    /** The arpeggio: a plucked sawtooth whose filter closes as it dies away. */
    private float arp() {
        float by = arpHz / RATE;
        arpP = wrap(arpP + by);
        arpEnv *= .99975f;
        if (arpAtk < 1) {
            arpAtk += .02f;
        }
        return arpF.step(Synth.saw(arpP, by)) * arpEnv * arpAtk * .2f * gain[ARP];
    }

    /** A sine nudged by another sine that dies away faster. Leaves them in bellsL and bellsR. */
    private void bells() {
        bellsL = bellsR = 0;
        for (int b = 0; b < 2; b++) {
            if (bellEnv[b] < .0005f) {
                continue;
            }
            bellP[b] = wrap(bellP[b] + bellHz[b] / RATE);
            bellM[b] = wrap(bellM[b] + bellHz[b] * 2.001f / RATE);
            bellEnv[b] *= t.bellDecay;
            if (bellAtk[b] < 1) {
                bellAtk[b] += .005f;
            }
            float e = bellEnv[b] * bellEnv[b];
            float ph = bellP[b] + Synth.sine(bellM[b]) * .10f * e;
            ph -= (float) Math.floor(ph);
            float x = Synth.sine(ph) * e * bellAtk[b] * .27f * gain[BELL];
            bellsL += x * (1 - bellPan[b]);
            bellsR += x * bellPan[b];
        }
    }

    /** Two sawtooths a hair apart, with a filter that opens on each note and a slow vibrato on held ones. */
    private float lead() {
        boolean on = --leadGate > 0;
        leadEnv += ((on ? 1 : 0) - leadEnv) * (on ? .006f : .0009f);
        leadHz += (leadTo - leadHz) * .003f;
        leadFEnv *= .99992f;
        if (leadEnv <= .0005f) {
            return 0;
        }
        float vib = ++leadAge > 7000 ? Math.min(1, (leadAge - 7000) / 9000f) : 0;
        vibP = wrap(vibP + 5.4f / RATE);
        float f = leadHz * (1 + Synth.sine(vibP) * .0045f * vib), a = f * .9972f / RATE, b = f * 1.0028f / RATE;
        leadA = wrap(leadA + a);
        leadB = wrap(leadB + b);
        float x = Synth.saw(leadA, a) + Synth.saw(leadB, b);
        if (tension > .02f) { // An octave below joins in when an ace is about.
            leadC = wrap(leadC + f * .5f / RATE);
            x += Synth.saw(leadC, f * .5f / RATE) * tension * .5f;
        }
        return leadF.step(x) * leadEnv * .09f * t.leadLevel * gain[LEAD];
    }

    // ---- Helpers ----

    private static float hz(float midi) {
        return 440 * (float) Math.pow(2, (midi - 69) / 12.0);
    }

    private static float smooth(float lo, float hi, float x) {
        float v = V3.clamp((x - lo) / (hi - lo), 0, 1);
        return v * v * (3 - 2 * v);
    }

    private float noise() {
        seed = seed * 1664525 + 1013904223;
        return seed / 2147483648f;
    }

    /** A phase that goes round from 0 to 1. */
    private static float wrap(float p) {
        return p >= 1 ? p - 1 : p;
    }
}
