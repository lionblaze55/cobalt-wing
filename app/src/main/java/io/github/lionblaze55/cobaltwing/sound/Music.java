package io.github.lionblaze55.cobaltwing.sound;

import static io.github.lionblaze55.cobaltwing.sound.Score.*;

import io.github.lionblaze55.cobaltwing.core.V3;

/**
 * Plays the pieces in Score with a small band of synthesizers: a pad, a sub bass, a plucked bass, an arpeggio,
 * bells, a lead and three drums. One piece plays at a time; asking for another fades the first out and starts
 * the new one from its first bar. step() makes one stereo sample and runs on the audio thread.
 */
final class Music {
    float left, right, send;

    private static final int RATE = Synth.RATE;
    private Track t;
    private int want = TITLE, cur = -1;
    private float heatTo, tensionTo, muffleTo, heat, tension, muffle, fade;
    private float clock, stepLen, lfo;
    private int step, bar, count, seed = 4242;
    private final float[] gain = new float[LAYERS], gainTo = new float[LAYERS];
    private final float[] padHz = new float[4], freq = new float[4], pl = new float[4], pr = {.3f, .6f, .1f, .8f};
    private final Synth.Filter fl = new Synth.Filter(),
            fr = new Synth.Filter(),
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
    private final float[] echoL = new float[32768], echoR = new float[32768];
    private int ep, echoLen = 1;
    private float ml, mr, mk = 1;

    /** piece is a Score number. heat, tension and muffle run from 0 to 1. */
    void set(int piece, float heat, float tension, float muffle) {
        want = piece;
        heatTo = heat;
        tensionTo = tension;
        muffleTo = muffle;
    }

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

    private static char at(String[] p, int bar, int s) {
        return p[bar % p.length].charAt(s);
    }

    private void load(int piece) {
        cur = piece;
        t = TRACKS[piece];
        stepLen = RATE * 60f / t.bpm / 4;
        clock = stepLen;
        step = -1;
        // The echo repeats a dotted eighth later.
        echoLen = Math.min(echoL.length, (int) (stepLen * 3));
        ep = 0;
        java.util.Arrays.fill(echoL, 0);
        java.util.Arrays.fill(echoR, 0);
        bassEnv = arpEnv = leadEnv = leadGate = leadFEnv = kickEnv = snareEnv = hatEnv = duck = 0;
        bellEnv[0] = bellEnv[1] = 0;
        for (int v = 0; v < 4; v++) {
            freq[v] = hz(t.pad[0][v]);
        }
        subHz = rootHz = hz(t.root[0]);
        java.util.Arrays.fill(gain, 0);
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

        char c = at(t.bass, bar, s);
        if (c != '.') {
            float f = hz(t.root[bar]);
            if (c == 'R') {
                f *= 2;
            } else if (c == 'f') {
                f *= 1.4983f;
            } else if (c == 's') {
                f *= 1.7818f;
            } else if (c == 't') {
                f *= t.third[bar];
            }
            bassHz = f;
            bassEnv = (s & 7) == 0 ? 1 : .78f;
        }
        c = at(t.arp, bar, s);
        if (c != '.') {
            boolean high = c >= 'a';
            arpHz = hz(t.pad[bar][(high ? c - 'a' : c - '0') & 3] + t.arpShift + (high ? 12 : 0));
            arpEnv = (s & 3) == 0 ? 1 : .8f;
            arpAtk = 0;
            arpPan = 1 - arpPan;
        }
        int n = t.note[step];
        if (n > 0) {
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
        c = at(t.kick, bar, s);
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

    void step() {
        if (want != cur) {
            fade -= 1f / (RATE * .3f);
            if (fade <= 0) {
                fade = 0;
                load(want);
            }
        } else if (fade < 1) {
            fade = Math.min(1, fade + 1f / (RATE * .08f));
        }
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
            lfo += 64 * .05f / RATE;
            if (lfo >= 1) {
                lfo -= 1;
            }
            float h = t.fixed ? .35f : heat;
            float open = t.bright + 300 * Synth.sine(lfo) + h * 650 + tension * 300;
            fl.set(open, 1.1f);
            fr.set(open * 1.06f, 1.1f);
            bassF.set(300 + bassEnv * bassEnv * (900 + h * 900), .8f);
            arpF.set(600 + arpEnv * 2200, .9f);
            // Never darker than the note itself.
            leadF.set(Math.max(t.leadDark, leadHz * 2) + leadFEnv * t.leadSweep + tension * 500, 1f);
            snareF.set(1900, .7f);
            mk += (1 - .95f * muffle - mk) * .2f;
        }

        // Pad: two slightly different sawtooths per note, one per ear, behind a low-pass.
        float l = 0, r = 0;
        for (int v = 0; v < 4; v++) {
            freq[v] += (padHz[v] - freq[v]) * .00025f; // Glides to the next chord.
            float a = freq[v] * .9975f / RATE, b = freq[v] * 1.0025f / RATE;
            pl[v] += a;
            if (pl[v] >= 1) {
                pl[v] -= 1;
            }
            pr[v] += b;
            if (pr[v] >= 1) {
                pr[v] -= 1;
            }
            l += Synth.saw(pl[v], a);
            r += Synth.saw(pr[v], b);
        }
        duck *= .99985f;
        float under = 1 - duck * .45f, pg = .046f * t.padLevel * gain[PAD] * under;
        l = fl.step(l) * pg;
        r = fr.step(r) * pg;

        subHz += (rootHz - subHz) * .0004f;
        subP += subHz / RATE;
        if (subP >= 1) {
            subP -= 1;
        }
        float sub2 = subP * 2;
        if (sub2 >= 1) {
            sub2 -= 1;
        }
        // The octave above is for small speakers.
        float low = (Synth.sine(subP) * .04f + Synth.sine(sub2) * .05f) * under * gain[SUB];

        float bi = bassHz / RATE;
        bassP += bi;
        if (bassP >= 1) {
            bassP -= 1;
        }
        bassEnv *= .99990f;
        low += bassF.step(Synth.saw(bassP, bi)) * bassEnv * .22f * under * gain[BASS];

        // Kick: a sine that drops fast from a knock to a thump, with a tick of noise on top. It stays above the
        // range a phone speaker loses.
        float nz = noise();
        kickHz += (72 - kickHz) * .0016f;
        kickP += kickHz / RATE;
        if (kickP >= 1) {
            kickP -= 1;
        }
        kickEnv *= .99974f;
        float k8 = kickEnv * kickEnv;
        k8 *= k8;
        k8 *= k8;
        low += (Synth.sine(kickP) * kickEnv * .28f + nz * k8 * k8 * .09f) * gain[KICK];

        // Snare: a band of noise with a short low thump under it. Hats: only the top of the noise.
        snareF.step(nz);
        snareP += 185f / RATE;
        if (snareP >= 1) {
            snareP -= 1;
        }
        snareEnv *= .9997f;
        float snare = (snareF.band * .9f + Synth.sine(snareP) * snareEnv * .5f) * snareEnv * .3f * gain[SNARE];
        hatLp += (nz - hatLp) * .45f;
        hatEnv *= hatDecay;
        float hat = (nz - hatLp) * hatEnv * hatEnv * .13f * gain[HAT];

        // Arpeggio: a plucked sawtooth whose filter closes as it dies away.
        float ai = arpHz / RATE;
        arpP += ai;
        if (arpP >= 1) {
            arpP -= 1;
        }
        arpEnv *= .99975f;
        if (arpAtk < 1) {
            arpAtk += .02f;
        }
        float arp = arpF.step(Synth.saw(arpP, ai)) * arpEnv * arpAtk * .2f * gain[ARP];

        // Bells: a sine nudged by another sine that dies away faster.
        float bellL = 0, bellR = 0;
        for (int b = 0; b < 2; b++) {
            if (bellEnv[b] < .0005f) {
                continue;
            }
            bellP[b] += bellHz[b] / RATE;
            if (bellP[b] >= 1) {
                bellP[b] -= 1;
            }
            bellM[b] += bellHz[b] * 2.001f / RATE;
            if (bellM[b] >= 1) {
                bellM[b] -= 1;
            }
            bellEnv[b] *= t.bellDecay;
            if (bellAtk[b] < 1) {
                bellAtk[b] += .005f;
            }
            float e = bellEnv[b] * bellEnv[b];
            float ph = bellP[b] + Synth.sine(bellM[b]) * .10f * e;
            ph -= (float) Math.floor(ph);
            float x = Synth.sine(ph) * e * bellAtk[b] * .27f * gain[BELL];
            bellL += x * (1 - bellPan[b]);
            bellR += x * bellPan[b];
        }

        // Lead: two sawtooths a hair apart, with a filter that opens on each note and a slow vibrato on held ones.
        boolean on = --leadGate > 0;
        leadEnv += ((on ? 1 : 0) - leadEnv) * (on ? .006f : .0009f);
        leadHz += (leadTo - leadHz) * .003f;
        leadFEnv *= .99992f;
        float lead = 0;
        if (leadEnv > .0005f) {
            float vib = ++leadAge > 7000 ? Math.min(1, (leadAge - 7000) / 9000f) : 0;
            vibP += 5.4f / RATE;
            if (vibP >= 1) {
                vibP -= 1;
            }
            float f = leadHz * (1 + Synth.sine(vibP) * .0045f * vib), ia = f * .9972f / RATE, ib = f * 1.0028f / RATE;
            leadA += ia;
            if (leadA >= 1) {
                leadA -= 1;
            }
            leadB += ib;
            if (leadB >= 1) {
                leadB -= 1;
            }
            float x = Synth.saw(leadA, ia) + Synth.saw(leadB, ib);
            if (tension > .02f) { // An octave below joins in when an ace is about.
                leadC += f * .5f / RATE;
                if (leadC >= 1) {
                    leadC -= 1;
                }
                x += Synth.saw(leadC, f * .5f / RATE) * tension * .5f;
            }
            lead = leadF.step(x) * leadEnv * .09f * t.leadLevel * gain[LEAD];
        }

        // One echo for everything with a tune. It crosses from side to side.
        float el = echoL[ep], er = echoR[ep];
        echoL[ep] = bellL + lead * .45f + arp * arpPan * .8f + er * .4f;
        echoR[ep] = bellR + lead * .45f + arp * (1 - arpPan) * .8f + el * .4f;
        if (++ep >= echoLen) {
            ep = 0;
        }

        float xl = l + low + snare + hat * .7f + arp * (1 - arpPan * .6f) + bellL + lead + el * .55f;
        float xr = r + low + snare + hat + arp * (.4f + arpPan * .6f) + bellR + lead + er * .55f;
        // Muffled: behind the pause menu the music sounds like it is coming through a wall.
        ml += (xl - ml) * mk;
        mr += (xr - mr) * mk;
        float out = fade * (1 - .3f * muffle) * 1.35f;
        left = ml * out;
        right = mr * out;
        send = ((l + r) * .22f + (bellL + bellR) * .5f + lead * .35f + snare * .3f + arp * .25f) * out;
    }
}
