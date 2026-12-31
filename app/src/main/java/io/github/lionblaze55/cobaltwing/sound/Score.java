package io.github.lionblaze55.cobaltwing.sound;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * The soundtrack, written out as text: chords, a melody and drum, bass and arpeggio patterns for each piece.
 * Music plays it. Everything is in sixteenth notes, sixteen to a bar.
 *
 * Chords: one name per bar, such as Dm, Bbmaj7, Asus4 or Bb/D (a different bass note after the slash).
 * Melody: bars split by "|", each a list of note:length, such as "d5:6 a4:2 r:8" (r is a rest). The lengths in
 * a bar must add up to 16.
 * Patterns: 16 characters, "." for nothing.
 *   bass   r root, R an octave up, f the fifth, s the flat seventh, t the third
 *   arp    0-3 a note of the pad's chord, a-d the same an octave up
 *   drums  x a hit, o a soft kick or snare or an open hat, - a quiet hat
 * Layers, for the "which layers play in this bar" lists: p pad, u sub bass, b bass, a arpeggio, m bell melody,
 * l lead melody, k kick, s snare, h hats.
 */
final class Score {
    static final int TITLE = 0,
            HANGAR = 1,
            BRIEF = 2,
            INTERCEPT = 3,
            DRIFT = 4,
            SLINGSHOT = 5,
            SIEGE = 6,
            VICTORY = 7,
            DEFEAT = 8,
            COUNT = 9;
    static final int PAD = 0, SUB = 1, BASS = 2, ARP = 3, BELL = 4, LEAD = 5, KICK = 6, SNARE = 7, HAT = 8, LAYERS = 9;
    private static final String LAYER_KEYS = "pubamlksh";
    private static final String NONE = "................";
    static final Track[] TRACKS = new Track[COUNT];

    private Score() {}

    // ---- How a piece is written ----

    static final class Track {
        final String name;
        final float bpm;
        /** Menu pieces play their full arrangement. Battle pieces add layers as the fight heats up. */
        final boolean fixed;

        int bars, loopFrom;
        int[][] pad;
        int[] root;
        float[] third;
        int[] mask;
        int[] note, len;
        String[] bass = {NONE}, arp = {NONE}, kick = {NONE}, snare = {NONE}, hat = {NONE};
        /** Pad brightness in Hz, how long bells ring, where the lead sits and how brassy it is. */
        float bright = 750, bellDecay = .99988f, leadDark = 900, leadSweep = 1500, leadLevel = 1, padLevel = 1;
        /** Semitones added to the lead, the bells and the arpeggio. The arpeggio is written relative to the pad. */
        int leadShift, bellShift, arpShift = 12;

        Track(String name, float bpm, boolean fixed) {
            this.name = name;
            this.bpm = bpm;
            this.fixed = fixed;
        }

        Track chords(String text) {
            String[] c = text.trim().split("\\s+");
            bars = c.length;
            pad = new int[bars][];
            root = new int[bars];
            third = new float[bars];
            for (int i = 0; i < bars; i++) {
                chord(i, c[i]);
            }
            return this;
        }

        private void chord(int bar, String name) {
            String body = name, bass = null;
            int slash = name.indexOf('/');
            if (slash > 0) {
                body = name.substring(0, slash);
                bass = name.substring(slash + 1);
            }
            int n = body.length() > 1 && (body.charAt(1) == '#' || body.charAt(1) == 'b') ? 2 : 1;
            int r = pitch(body.substring(0, n));
            String q = body.substring(n);
            int t, seventh = -1;
            switch (q) {
                case "" -> t = 4;
                case "m" -> t = 3;
                case "7" -> {
                    t = 4;
                    seventh = 10;
                }
                case "m7" -> {
                    t = 3;
                    seventh = 10;
                }
                case "maj7" -> {
                    t = 4;
                    seventh = 11;
                }
                case "sus4" -> t = 5;
                default -> throw new IllegalStateException(this.name + ": unknown chord " + name);
            }
            // Every chord note is put inside the same octave window, so notes two chords share stay where they
            // are and the rest move by a step or two. The fourth voice (the root, or the fifth of a seventh chord) sits
            // on top.
            int[] v = {
                place(r, 55),
                place(r + t, 55),
                place(seventh < 0 ? r + 7 : r + seventh, 55),
                place(seventh < 0 ? r : r + 7, 67)
            };
            Arrays.sort(v);
            pad[bar] = v;
            root[bar] = place(bass == null ? r : pitch(bass), 38);
            third[bar] = (float) Math.pow(2, t / 12.0);
        }

        Track melody(String text) {
            String[] b = text.split("\\|");
            if (b.length != bars) {
                throw new IllegalStateException(name + ": melody has " + b.length + " bars, chords have " + bars);
            }
            note = new int[bars * 16];
            len = new int[bars * 16];
            for (int i = 0; i < bars; i++) {
                int at = 0;
                for (String tok : b[i].trim().split("\\s+")) {
                    int colon = tok.indexOf(':');
                    int l = Integer.parseInt(tok.substring(colon + 1));
                    String nm = tok.substring(0, colon);
                    if (!nm.equals("r")) {
                        int oct = nm.charAt(nm.length() - 1) - '0';
                        note[i * 16 + at] = pitch(nm.substring(0, nm.length() - 1)) + 12 * (oct + 1);
                        len[i * 16 + at] = l;
                    }
                    at += l;
                }
                if (at != 16) {
                    throw new IllegalStateException(
                            name + ": melody bar " + (i + 1) + " is " + at + " sixteenths long");
                }
            }
            return this;
        }

        /** Layers per bar: "puam*8 pualk*8" means eight bars of the first set, then eight of the second. */
        Track layers(String text) {
            mask = new int[bars];
            int at = 0;
            for (String tok : text.trim().split("\\s+")) {
                int star = tok.indexOf('*'), times = star < 0 ? 1 : Integer.parseInt(tok.substring(star + 1)), bits = 0;
                String keys = star < 0 ? tok : tok.substring(0, star);
                for (int i = 0; i < keys.length(); i++) {
                    int k = LAYER_KEYS.indexOf(keys.charAt(i));
                    if (k < 0) {
                        throw new IllegalStateException(name + ": unknown layer " + keys.charAt(i));
                    }
                    bits |= 1 << k;
                }
                for (int i = 0; i < times; i++) {
                    mask[at++] = bits;
                }
            }
            if (at != bars) {
                throw new IllegalStateException(name + ": layers cover " + at + " bars of " + bars);
            }
            return this;
        }

        Track loopFrom(int bar) {
            loopFrom = bar;
            return this;
        }

        Track bass(String... p) {
            bass = check(p);
            return this;
        }

        Track arp(String... p) {
            arp = check(p);
            return this;
        }

        Track kick(String... p) {
            kick = check(p);
            return this;
        }

        Track snare(String... p) {
            snare = check(p);
            return this;
        }

        Track hat(String... p) {
            hat = check(p);
            return this;
        }

        Track tone(float bright, float bellDecay) {
            this.bright = bright;
            this.bellDecay = bellDecay;
            return this;
        }

        Track lead(int shift, float dark, float sweep, float level) {
            leadShift = shift;
            leadDark = dark;
            leadSweep = sweep;
            leadLevel = level;
            return this;
        }

        Track shift(int bell, int arp) {
            bellShift = bell;
            arpShift = arp;
            return this;
        }

        private String[] check(String[] p) {
            for (String s : p) {
                if (s.length() != 16) {
                    throw new IllegalStateException(name + ": pattern \"" + s + "\" is not 16 long");
                }
            }
            return p;
        }
    }

    /** A note's name as a number from 0 to 11. */
    private static int pitch(String n) {
        int p = "c d ef g a b".indexOf(Character.toLowerCase(n.charAt(0)));
        if (p < 0) {
            throw new IllegalStateException("unknown note " + n);
        }
        if (n.length() > 1) {
            p += n.charAt(1) == '#' ? 1 : -1;
        }
        return (p + 12) % 12;
    }

    /** The note with this pitch in the octave starting at MIDI note low. */
    private static int place(int pitch, int low) {
        return low + ((pitch - low) % 12 + 12) % 12;
    }

    /** n copies of the given patterns in a row, for pieces whose pattern changes from section to section. */
    private static String[] seq(Object... parts) {
        ArrayList<String> out = new ArrayList<>();
        for (int i = 0; i < parts.length; i += 2) {
            for (int k = 0; k < (Integer) parts[i + 1]; k++) {
                out.add((String) parts[i]);
            }
        }
        return out.toArray(new String[0]);
    }

    // ---- The pieces ----

    static {
        // The mood is dark and tense throughout: minor keys, the flat second (Eb over D) and minor chords a third
        // apart (D minor to B flat minor) in place of bright major ones, bass that stays on one note, and tunes
        // that fall more than they climb.

        // The main theme. Its first bar (D, down to A, back up through F) comes back in the battle music.
        String themeA = "d5:6 a4:2 d5:4 f5:4 | f5:6 d5:2 bb4:8 | d5:6 bb4:2 g4:8 | e5:8 c#5:4 a4:4 |"
                + "d5:6 a4:2 d5:4 f5:4 | g5:6 f5:2 d5:8 | bb5:6 g5:2 eb5:8 | e5:8 c#5:8 |";
        String themeB = "d5:4 g5:4 bb5:6 a5:2 | a5:8 f5:4 d5:4 | g5:6 f5:2 eb5:4 bb4:4 | c#5:8 e5:8 |"
                + "g5:6 bb5:2 a5:4 g5:4 | f5:8 d5:8 | d5:8 f5:8 | c#5:12 r:4";
        String themeChords = "Dm Bb Gm A Dm Bb Eb A  Gm Dm/F Eb A Gm Dm Bb A";
        TRACKS[TITLE] = new Track("Cobalt Wing", 80, true)
                .chords(themeChords + " " + themeChords)
                .melody(themeA + themeB + "|" + themeA + themeB)
                .layers("puam*8 puambh*8 pualbkh*8 pualmbksh*8")
                .arp(seq("0...2...1...3...", 16, "0.2...1.3...2...", 16))
                .bass(seq("r.......r.......", 16, "r...r...r...r.r.", 16))
                .kick("x.........x.....")
                .snare(seq("........x.......", 31, "........x...o.xx", 1))
                .hat(seq("....-.......-...", 16, "..-...-...-...-.", 16))
                .tone(700, .99993f)
                .lead(-12, 600, 1100, 1.1f)
                .shift(0, 0);

        TRACKS[HANGAR] = new Track("Hangar Deck", 96, true)
                .chords("Dm7 Dm7 Bbmaj7 Bbmaj7 Gm7 Gm7 Asus4 A  Dm7 Dm7 Bbmaj7 Bbmaj7 Gm7 Gm7 Asus4 A")
                .melody("r:4 a5:4 f5:4 c5:4 | d5:12 r:4 | r:4 a5:4 f5:4 d5:4 | bb4:12 r:4 |"
                        + "r:4 g5:4 f5:4 d5:4 | bb4:12 r:4 | d5:8 e5:8 | c#5:12 r:4 |"
                        + "r:16 | r:8 f5:4 a5:4 | r:16 | r:8 d5:4 f5:4 | r:16 | r:8 d5:4 g5:4 | a5:8 d5:8 | e5:12 r:4")
                .layers("puabmkh*8 puabmksh*8")
                .arp("0.2...1.3...2...", "3...1.2...0.1...")
                .bass("r.....r.r.......", "r.....r.r...f...")
                .kick("x.........x.....")
                .snare("........o.......")
                .hat("..-...-...-...-.")
                .tone(750, .9999f)
                .shift(-12, 0);

        TRACKS[BRIEF] = new Track("Briefing", 100, true)
                .chords("Dm Dm Bb/D Bb/D Gm/D Gm/D Asus4 A  Dm Dm Bb/D Bb/D Gm/D Gm/D Asus4 A")
                .melody("r:16 | r:8 a4:4 d5:4 | f5:12 d5:4 | r:16 | r:8 bb4:4 d5:4 | g5:12 d5:4 | e5:8 d5:8 | c#5:16 |"
                        + "r:16 | r:8 d5:4 f5:4 | a5:12 f5:4 | r:16 | r:8 d5:4 g5:4 | bb5:12 g5:4 | a5:8 d5:8 | e5:16")
                .layers("pubhm*8 pubhlks*8")
                .bass("r.r.r.r.r.r.r.r.")
                .kick("x.......x.......")
                .snare("....x..o....x.oo")
                .hat("-.-.-.-.-.-.-.-.")
                .tone(650, .9999f)
                .lead(-12, 500, 1100, 1.2f)
                .shift(-12, 0);

        // Battle music. Layers come in with the heat of the fight: the pad and bells alone when nothing is near,
        // then bass, drums, arpeggio and the lead.
        TRACKS[INTERCEPT] = new Track("Intercept", 124, false)
                .chords("Dm Dm Bbm Bbm Dm Dm Eb A  Gm Gm Dm Dm Bbm Bbm Eb A")
                .melody("d5:3 a4:1 d5:2 f5:2 d5:8 | r:8 f5:2 e5:2 d5:2 a4:2 | db5:8 bb4:4 f5:4 | db5:6 c5:2 bb4:8 |"
                        + "d5:3 a4:1 d5:2 f5:2 d5:8 | r:8 a5:2 g5:2 f5:2 e5:2 | eb5:8 g5:4 bb5:4 | a5:8 e5:4 c#5:4 |"
                        + "g5:6 d5:6 bb4:4 | bb4:8 d5:8 | a5:6 f5:6 d5:4 | r:16 |"
                        + "f5:6 db5:2 bb4:8 | db5:6 f5:2 bb5:8 | g5:4 eb5:12 | e5:8 c#5:4 a4:4")
                .layers("pubamlksh*16")
                .bass(seq("r.r.r.rrr.r.r.rr", 8, "r..r..r.r..r..r.", 4, "r.r.r.rrr.r.r.rr", 4))
                .arp("0..2..3.0..2..3.", "1..2..3.1..2..0.")
                .kick(seq("x..x..x.x..x..x.", 7, "x..x..x.x..x.xx.", 1))
                .snare(seq("....x.......x...", 7, "....x.......x.xx", 1, "....x.......x...", 7, "....x...x.x.xxxx", 1))
                .hat("x.-.x.-.x.-.x.-.")
                .tone(600, .9999f)
                .lead(-12, 700, 1700, .95f)
                .shift(-12, 0);

        TRACKS[DRIFT] = new Track("Drift", 112, false)
                .chords("Am Am Bb Bb Am Am Dm E Dm Dm Am Am Bb Bb E E")
                .melody("e5:12 c5:4 | a4:16 | f5:12 d5:4 | bb4:16 | e5:8 a5:8 | g5:4 e5:12 | f5:8 d5:8 | b4:8 g#4:8"
                        + " |a5:12 f5:4 | d5:16 | c5:4 e5:4 a5:8 | r:16 | d5:4 f5:4 bb5:8 | a5:4 f5:12 | e5:8"
                        + " g#5:8 | b5:12 r:4")
                .layers("pubamlksh*16")
                .bass("r.....r.r.......", "r.....r.r...s...")
                .arp("0.12.3.10.12.3.1", "2.13.0.12.13.0.3")
                .kick("x.....x...x.....")
                .snare(seq("....x.......x...", 7, "....x.....x.x.xx", 1))
                .hat("x-x-x-x-x-x-x-o-")
                .tone(550, .99993f)
                .lead(-12, 600, 1300, .9f)
                .shift(-12, 0);

        TRACKS[SLINGSHOT] = new Track("Slingshot", 136, false)
                .chords("Em Em Cm Cm Em Em F B  Am Am Em Em Cm Cm F B")
                .melody("b4:4 e5:4 g5:6 f#5:2 | e5:12 r:4 | g5:6 eb5:2 c5:8 | eb5:8 g5:8 |"
                        + "b4:4 e5:4 g5:6 f#5:2 | b5:12 r:4 | c6:6 a5:2 f5:8 | f#5:8 d#5:8 |"
                        + "e5:4 a5:4 c6:8 | b5:2 a5:2 e5:4 c5:8 | b5:6 g5:6 e5:4 | r:16 |"
                        + "eb5:4 g5:4 c6:8 | bb5:4 g5:4 eb5:8 | a5:8 f5:8 | f#5:8 d#5:4 b4:4")
                .layers("pubamlksh*16")
                .bass(seq("r.rrr.r.r.rrr.r.", 8, "r.r.r.rrr.r.r.rr", 4, "r.rrr.r.r.rrr.r.", 4))
                .arp("0.2.1.3.0.2.1.3.", "0.3.1.2.0.3.1.2.")
                .kick("x...x.x...x.x...")
                .snare(seq("....x.......x...", 7, "....x.......xxxx", 1))
                .hat("x-x-x-x-x-x-x-x-")
                .tone(650, .99988f)
                .lead(-12, 800, 1800, .95f)
                .shift(-12, 0);

        TRACKS[SIEGE] = new Track("Siege", 132, false)
                .chords("Dm Dm Eb Eb Dm Dm Gm A  Gm Gm Eb Eb Dm Dm Eb A")
                .melody("d5:4 d5:2 f5:2 e5:4 d5:4 | a5:12 r:4 | eb5:4 eb5:2 g5:2 f5:4 eb5:4 | bb5:12 r:4 |"
                        + "d5:4 d5:2 f5:2 a5:4 d6:4 | c6:4 a5:12 | bb5:6 g5:6 d5:4 | e5:8 c#5:8 |"
                        + "d6:6 bb5:6 g5:4 | r:8 g5:2 a5:2 bb5:2 d6:2 | bb5:6 g5:6 eb5:4 | r:8 eb5:2 f5:2 g5:2 bb5:2 |"
                        + "d6:12 a5:4 | f5:8 d5:8 | eb5:4 g5:4 bb5:8 | a5:4 e5:4 c#5:8")
                .layers("pubamlksh*16")
                .bass(seq("rrr.rrr.rrr.rrrr", 8, "r.rrr.rrr.rrr.rr", 4, "rrr.rrr.rrr.rrrr", 4))
                .arp("0..2..3.0..2..3.")
                .kick("x..x..x.x..x..x.")
                .snare(seq("....x.......x..x", 7, "....x..x..x.xxxx", 1))
                .hat("x.x.x.x.x.x.x.x.")
                .tone(600, .99988f)
                .lead(-12, 700, 2600, 1f)
                .shift(-12, 0);

        // Four bars of fanfare that climb into D major, then a calm loop for the score screen.
        TRACKS[VICTORY] = new Track("Mission Complete", 108, true)
                .chords("Bb C D D  D Am C G D Am C A")
                .melody("bb4:2 d5:2 f5:2 bb5:2 d6:8 | e6:4 c6:4 g5:8 | a5:4 d6:4 f#6:8 | d6:16 |f#5:8 a5:8 | e5:8 c5:8"
                        + " | e5:8 g5:8 | d5:16 | a5:8 f#5:8 | e5:8 a5:8 | g5:8 e5:8 | c#5:8 e5:8")
                .layers("publksh*4 puambh*8")
                .loopFrom(4)
                .bass(seq("r...r...r.r.r...", 4, "r.......r.......", 8))
                .arp("0...2...1...3...")
                .kick("x...x...x...x...")
                .snare(seq("....x.......x...", 2, "....x...x.x.xxxx", 1, "x...............", 1))
                .hat(seq("x.x.x.x.x.x.x.x.", 4, "....-.......-...", 8))
                .tone(850, .99992f)
                .lead(-12, 700, 2600, 1.3f)
                .shift(0, 0);

        TRACKS[DEFEAT] = new Track("Adrift", 66, true)
                .chords("Dm Bb Gm A Dm Bb Gm Asus4")
                .melody("a5:8 f5:8 | d5:16 | bb5:8 g5:8 | e5:16 | f5:8 d5:8 | bb4:16 | d5:8 g5:8 | e5:8 d5:8")
                .layers("pumk pum*7")
                .kick("x...............")
                .tone(550, .99994f)
                .shift(-12, 0);
    }
}
