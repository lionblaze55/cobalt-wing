package io.github.lionblaze55.cobaltwing.sound;

import java.util.Random;

/**
 * The recipes for the sound effects. MakeSounds runs them when the game is built; they are not part of the app. Each one is built the way the action it belongs to happens: a hard start
 * (a click or a crack), a body with some grit in it, and a tail. The grit comes from four things used in short
 * doses: squared-off tones, coarse resampling (crush), crackle, and a hard final squeeze. Long, steady sounds
 * (the engine, the music) stay smooth; it is the short ones that crunch.
 */
final class SoundRecipes {
    private SoundRecipes() {}

    private static final int RATE = Synth.RATE;

    /** Take number n of a sound. The same one every time, on every computer. */
    static float[] render(Sound sound, int n) {
        return render(sound, new Random(sound.ordinal() * 31L + n));
    }

    private static float[] render(Sound sound, Random rng) {
        float v = 1 + (rng.nextFloat() - .5f) * .1f; // Each take is tuned a little differently.
        return switch (sound) {
            // ---- Guns ----------------------------------------------------------------------
            case PULSE -> {
                // Your cannon, eight times a second: a snap, a squared-off "pew", a punch underneath.
                float[] o = new float[len(.2f)];
                click(o, rng, 0, .9f);
                tone(o, 0, 1900 * v, 420, .045f, .075f, .5f, 3.5f, 0);
                tone(o, 0, 260, 120, .03f, .05f, .3f, 1, 0);
                noise(o, rng, 0, 3200, 1400, .035f, .5f, .001f, true);
                crush(o, 0, .2f, 5, .35f);
                yield finish(o, 2.6f, .8f);
            }
            case ENEMY -> {
                // Theirs: lower and nastier, so you can tell it from yours without looking.
                float[] o = new float[len(.25f)];
                click(o, rng, 0, .5f);
                tone(o, 0, 760 * v, 200, .06f, .09f, .6f, 5, .9f);
                noise(o, rng, 0, 2200, 900, .05f, .6f, .001f, true);
                crush(o, 0, .25f, 8, .45f);
                yield finish(o, 2.6f, .6f);
            }
            case BEAM -> {
                // The heavy laser: a chirp as it charges, a searing zap, a boom, then sizzle.
                float[] o = new float[len(.55f)];
                tone(o, 0, 400, 2600, .012f, .02f, .35f, 2, 0);
                click(o, rng, .02f, .9f);
                tone(o, .02f, 2100 * v, 240, .09f, .16f, .42f, 4, 0);
                tone(o, .02f, 2127 * v, 243, .09f, .16f, .42f, 4, 0);
                tone(o, .02f, 200, 70, .08f, .18f, .45f, 2, 0);
                noise(o, rng, .02f, 3000, 900, .1f, .5f, .001f, true);
                crackle(o, rng, .08f, .3f, 180, .3f, 3500);
                crush(o, 0, .3f, 4, .3f);
                yield finish(o, 2.4f, .7f);
            }
            case SCATTER -> {
                // Three barrels a hair apart: a ragged blast with a thump.
                float[] o = new float[len(.3f)];
                click(o, rng, 0, .9f);
                click(o, rng, .009f, .7f);
                click(o, rng, .017f, .8f);
                noise(o, rng, 0, 5000, 1400, .07f, .9f, .0005f, false);
                noise(o, rng, 0, 2200, 900, .05f, .5f, .0005f, true);
                tone(o, 0, 240 * v, 100, .04f, .08f, .3f, 2, 0);
                crackle(o, rng, .02f, .12f, 300, .4f, 2800);
                crush(o, 0, .15f, 6, .3f);
                yield finish(o, 3.2f, 1);
            }
            case WHIZ -> {
                // A shot that just missed you, going past.
                float[] o = new float[len(.18f)];
                noise(o, rng, 0, 3600 * v, 900, .05f, .8f, .02f, true);
                tone(o, 0, 1800 * v, 500, .04f, .05f, .2f, 2, 0);
                yield finish(o, 1.3f, .4f);
            }
            // ---- Hits ----------------------------------------------------------------------
            case HIT -> {
                // Your hull taking a shot: a crunch with a clang in it.
                float[] o = new float[len(.4f)];
                click(o, rng, 0, 1);
                metal(o, rng, 0, 320 * v, .12f, .45f);
                noise(o, rng, 0, 2600, 1100, .05f, .9f, .0005f, true);
                tone(o, 0, 150, 70, .04f, .08f, .4f, 2, 0);
                crackle(o, rng, .01f, .1f, 260, .35f, 2200);
                crush(o, 0, .2f, 6, .4f);
                yield finish(o, 3f, .8f);
            }
            case SHIELD_HIT -> {
                // Your shield taking it instead: a buzzing electric slap that fizzes out.
                float[] o = new float[len(.32f)];
                click(o, rng, 0, .5f);
                noise(o, rng, 0, 3500, 1500, .07f, 1, .0005f, true);
                tone(o, 0, 1200 * v, 700, .05f, .09f, .5f, 2, 1.5f);
                ringmod(o, 0, .32f, 210 * v, .7f);
                tone(o, 0, 180, 90, .03f, .05f, .3f, 1, 0);
                crackle(o, rng, .03f, .2f, 220, .35f, 4200);
                yield finish(o, 2.6f, .5f);
            }
            case TICK -> {
                // One of your shots on a shield: a tiny zap.
                float[] o = new float[len(.07f)];
                noise(o, rng, 0, 4200, 2600, .012f, .8f, .0003f, true);
                ringmod(o, 0, .07f, 260, .6f);
                tone(o, 0, 2200, 1700, .01f, .012f, .35f, 1.5f, 0);
                yield finish(o, 1.5f, .4f);
            }
            case TICK_HULL -> {
                // One of your shots biting into a hull: a dry crunch.
                float[] o = new float[len(.09f)];
                click(o, rng, 0, 1);
                noise(o, rng, 0, 3500, 1500, .014f, .8f, .0003f, false);
                tone(o, 0, 1100, 600, .01f, .02f, .45f, 3, 0);
                crush(o, 0, .09f, 6, .4f);
                yield finish(o, 2.6f, 1);
            }
            case BUMP -> {
                // Flying into something: a dull, heavy crunch of metal.
                float[] o = new float[len(.5f)];
                click(o, rng, 0, .9f);
                metal(o, rng, 0, 170 * v, .12f, .5f);
                noise(o, rng, 0, 2400, 700, .09f, 1, .001f, false);
                noise(o, rng, 0, 1800, 900, .06f, .5f, .001f, true);
                tone(o, 0, 120, 55, .05f, .1f, .45f, 2, 0);
                crackle(o, rng, .02f, .16f, 240, .4f, 1600);
                crush(o, 0, .25f, 7, .4f);
                yield finish(o, 3f, .8f);
            }
            // ---- Explosions ----------------------------------------------------------------
            case POP -> {
                // A missile going off: a crack and a short, hard thump.
                float[] o = new float[len(.6f)];
                click(o, rng, 0, 1);
                noise(o, rng, 0, 4500, 1200, .08f, .9f, .0005f, false);
                tone(o, 0, 220 * v, 80, .05f, .09f, .45f, 2, 0);
                crackle(o, rng, .03f, .25f, 200, .35f, 2400);
                crush(o, 0, .2f, 5, .3f);
                yield finish(o, 3f, 1);
            }
            case BOOM -> {
                // A ship breaking up: crack, a torn-up body, falling debris, and a low roll.
                float[] o = new float[len(1.8f)];
                click(o, rng, 0, 1);
                noise(o, rng, 0, 5000, 1500, .04f, .8f, .0005f, false);
                noise(o, rng, 0, 2200, 500, .3f, 1.2f, .003f, false);
                noise(o, rng, 0, 1200, 500, .25f, .5f, .003f, true);
                tone(o, 0, 180 * v, 55, .1f, .25f, .5f, 2.5f, 0);
                crush(o, 0, .4f, 6, .3f);
                drive(o, 2.2f);
                crackle(o, rng, .05f, 1, 140, .4f, 2500);
                noise(o, rng, .1f, 700, 200, .6f, .4f, .05f, false);
                yield finish(o, 3f, .9f);
            }
            case BIG_BOOM -> {
                // Something large: two blasts, the second bigger, and a long way to fall quiet.
                float[] o = new float[len(3.6f)];
                click(o, rng, 0, .8f);
                noise(o, rng, 0, 4500, 1200, .04f, .6f, .0005f, false);
                tone(o, 0, 200, 70, .06f, .15f, .4f, 2, 0);
                click(o, rng, .09f, 1);
                noise(o, rng, .09f, 3800, 700, .14f, 1, .0005f, false);
                noise(o, rng, .09f, 1600, 400, .7f, 1.3f, .004f, false);
                tone(o, .09f, 150 * v, 50, .2f, .6f, .4f, 2.5f, 0);
                crush(o, 0, .7f, 7, .3f);
                drive(o, 2.4f);
                crackle(o, rng, .15f, 2.2f, 130, .4f, 2200);
                noise(o, rng, .3f, 500, 150, 1.3f, .6f, .1f, false);
                yield finish(o, 3f, .9f);
            }
            case THUNDER -> {
                float[] o = new float[len(4)];
                click(o, rng, 0, .5f);
                noise(o, rng, 0, 5000, 800, .05f, .5f, .0005f, false);
                crackle(o, rng, .02f, .45f, 220, .25f, 3200);
                noise(o, rng, .03f, 1800, 300, .16f, .8f, .01f, false);
                noise(o, rng, .03f, 600, 200, 1.3f, 1.2f, .12f, false);
                // Rolls.
                for (int i = 0; i < o.length; i++) {
                    o[i] *= .75f + .25f * (float) Math.sin(i / (float) RATE * 19 + Math.sin(i / (float) RATE * 7) * 2);
                }
                yield finish(o, 2.4f, .6f);
            }
            case DEATH -> {
                // Your own ship going: everything winding down under the explosion.
                float[] o = new float[len(1.4f)];
                tone(o, 0, 700, 70, .45f, .7f, .6f, 4, .6f);
                tone(o, 0, 350, 45, .45f, .7f, .35f, 2, 0);
                crackle(o, rng, 0, .9f, 90, .4f, 3000);
                crush(o, 0, 1.4f, 9, .45f);
                yield finish(o, 1.8f, .6f);
            }
            // ---- Missiles ------------------------------------------------------------------
            case LAUNCH -> {
                // The clamp lets go, the motor lights with a sputter, and it rushes away.
                float[] o = new float[len(1.1f)];
                click(o, rng, 0, .9f);
                metal(o, rng, 0, 180 * v, .04f, .4f);
                tone(o, .04f, 220, 90, .05f, .1f, .5f, 2, 0);
                noise(o, rng, .04f, 500, 2200, .3f, .7f, .05f, true);
                noise(o, rng, .04f, 900, 300, .3f, .6f, .02f, false);
                crackle(o, rng, .04f, .4f, 110, .3f, 2000);
                yield finish(o, 1.8f, .3f);
            }
            case TORP -> {
                // A torpedo: a heavier clamp and a slow, deep push.
                float[] o = new float[len(1.5f)];
                click(o, rng, 0, 1);
                metal(o, rng, 0, 130 * v, .07f, .5f);
                tone(o, .05f, 150, 60, .12f, .25f, .5f, 2.5f, 0);
                noise(o, rng, .05f, 400, 1600, .6f, .8f, .1f, false);
                crackle(o, rng, .05f, .5f, 70, .3f, 1400);
                yield finish(o, 2.6f, .7f);
            }
            case LOCK -> {
                // Closing on a lock: a hard little pip.
                float[] o = new float[len(.07f)];
                click(o, rng, 0, .35f);
                tone(o, 0, 1046.5f, 1046.5f, 1, .016f, .6f, 2.5f, 0);
                yield finish(o, 1.4f, .4f);
            }
            case LOCKED -> {
                // Locked: two rising notes with an edge.
                float[] o = new float[len(.36f)];
                click(o, rng, 0, .4f);
                tone(o, 0, 1046.5f, 1046.5f, 1, .05f, .5f, 2.5f, 0);
                tone(o, .075f, 1568, 1568, 1, .1f, .5f, 2.5f, 0);
                crush(o, 0, .36f, 4, .25f);
                yield finish(o, 1.5f, .4f);
            }
            case PAINT -> {
                // Someone is closing a lock on you: a low, hollow blip, well under the pip of your own.
                float[] o = new float[len(.12f)];
                click(o, rng, 0, .25f);
                tone(o, 0, 440, 415.3f, .04f, .03f, .6f, 2.5f, .5f);
                tone(o, 0, 220, 207.7f, .04f, .035f, .35f, 1.5f, 0);
                crush(o, 0, .12f, 4, .2f);
                yield finish(o, 1.5f, .4f);
            }
            case PAINTED -> {
                // Their lock is complete: the same voice twice, quick and higher. A missile can come any moment.
                float[] o = new float[len(.26f)];
                for (int i = 0; i < 2; i++) {
                    click(o, rng, i * .095f, .3f);
                    tone(o, i * .095f, 554.4f, 554.4f, 1, .034f, .55f, 3, .5f);
                    tone(o, i * .095f, 277.2f, 277.2f, 1, .035f, .35f, 1.5f, 0);
                }
                crush(o, 0, .26f, 4, .25f);
                yield finish(o, 1.6f, .4f);
            }
            case WARN -> {
                // A missile is on you: a harsh two-note alarm.
                float[] o = new float[len(.22f)];
                tone(o, 0, 698.5f, 698.5f, 1, .05f, .5f, 4, .8f);
                tone(o, .08f, 587.3f, 587.3f, 1, .06f, .5f, 4, .8f);
                crush(o, 0, .22f, 5, .3f);
                yield finish(o, 1.7f, .4f);
            }
            // ---- Moves ---------------------------------------------------------------------
            case ROLL -> {
                // A barrel roll: a thruster puff, then air tearing past as the ship comes around.
                float[] o = new float[len(.7f)];
                click(o, rng, 0, .4f);
                tone(o, 0, 300 * v, 120, .05f, .08f, .4f, 2, 0);
                noise(o, rng, 0, 500, 3000, .16f, .7f, .1f, true);
                noise(o, rng, .2f, 2800, 450, .2f, .8f, .06f, true);
                crackle(o, rng, 0, .12f, 160, .2f, 1800);
                yield finish(o, 1.6f, .4f);
            }
            case BOOST -> {
                // The burner lighting: a bang, a roar that opens up, a few pops.
                float[] o = new float[len(.9f)];
                click(o, rng, 0, .9f);
                tone(o, 0, 200 * v, 80, .08f, .12f, .45f, 2, 0);
                noise(o, rng, 0, 500, 2600, .3f, .8f, .04f, false);
                crackle(o, rng, .02f, .3f, 130, .4f, 1500);
                drive(o, 2);
                yield finish(o, 1.9f, .7f);
            }
            case COOKOFF -> {
                // Your guns giving up: a heavy clunk, then the steam coming off them.
                float[] o = new float[len(.95f)];
                click(o, rng, 0, 1);
                tone(o, 0, 210 * v, 62, .04f, .09f, .9f, 3, 0);
                crush(o, 0, .1f, 6, .4f);
                noise(o, rng, .05f, 3000, 900, .28f, .5f, .02f, true);
                crackle(o, rng, .1f, .55f, 60, .3f, 2000); // Hot metal ticking
                yield finish(o, 1.6f, .4f);
            }
            case RESET -> {
                // The reset, on time: a bolt slammed home, and the charge jumping back up.
                float[] o = new float[len(.42f)];
                click(o, rng, 0, .9f);
                tone(o, 0, 300 * v, 120, .02f, .035f, .8f, 3, 0);
                click(o, rng, .07f, 1);
                tone(o, .07f, 190 * v, 70, .03f, .07f, .9f, 2, 0);
                crush(o, 0, .14f, 5, .4f);
                tone(o, .09f, 392, 1174.7f, .05f, .12f, .4f, 1.5f, 0);
                yield finish(o, 1.8f, .4f);
            }
            case VENTED -> {
                // Guns back by themselves: the same bolt, without the hurry.
                float[] o = new float[len(.2f)];
                click(o, rng, 0, .5f);
                tone(o, 0, 170 * v, 80, .03f, .05f, .7f, 1.5f, 0);
                yield finish(o, 1.4f, .4f);
            }
            case COIL -> {
                // One coil of the railgun energizing: a relay tick and an electric chirp.
                float[] o = new float[len(.16f)];
                click(o, rng, 0, .6f);
                tone(o, 0, 420, 700, .03f, .035f, .6f, 3, .8f);
                tone(o, 0, 120, 100, .05f, .04f, .5f, 2, 0);
                yield finish(o, 1.5f, .3f);
            }
            case CHARGED -> {
                // All of them full: a bright, steady ring that says now.
                float[] o = new float[len(.4f)];
                click(o, rng, 0, .5f);
                tone(o, 0, 1174.7f, 1174.7f, 1, .12f, .5f, 1.5f, 0);
                tone(o, 0, 1762, 1762, 1, .09f, .3f, 1, 0);
                crackle(o, rng, 0, .25f, 90, .25f, 4500);
                yield finish(o, 1.4f, .4f);
            }
            case LANCE -> {
                // The heavy laser: a hard crack, a long searing dive, and a slow electric hiss as the lens cools.
                float[] o = new float[len(.9f)];
                click(o, rng, 0, 1);
                tone(o, 0, 2700 * v, 150, .07f, .16f, .6f, 4, .3f);
                tone(o, 0, 2731 * v, 152, .07f, .16f, .4f, 4, 0);
                tone(o, 0, 170 * v, 55, .06f, .2f, .8f, 2.5f, 0);
                noise(o, rng, 0, 5000, 1200, .07f, .6f, .0005f, true);
                crush(o, 0, .18f, 4, .35f);
                noise(o, rng, .12f, 2600, 1500, .4f, .16f, .05f, true);
                crackle(o, rng, .1f, .45f, 120, .25f, 4200);
                yield finish(o, 2.6f, .6f);
            }
            case RAIL -> {
                // A slug leaving at impossible speed: a whip crack, a slam underneath, plasma tearing, metal ringing
                // out.
                float[] o = new float[len(1.4f)];
                click(o, rng, 0, 1);
                noise(o, rng, 0, 9000, 1800, .03f, 1, .0003f, false);
                tone(o, 0, 3400 * v, 180, .035f, .09f, .6f, 5, .5f);
                tone(o, 0, 150 * v, 38, .07f, .3f, 1, 3, 0);
                tone(o, .004f, 95, 32, .12f, .4f, .7f, 1.5f, 0);
                crush(o, 0, .22f, 5, .4f);
                noise(o, rng, .02f, 3200, 500, .25f, .45f, .01f, true);
                tone(o, .03f, 880 * v, 860 * v, 1, .35f, .1f, 1, 0);
                tone(o, .03f, 1318 * v, 1290 * v, 1, .25f, .07f, 1, 0);
                crackle(o, rng, .06f, .7f, 170, .35f, 3800);
                yield finish(o, 3, .6f);
            }
            case FLIGHT -> {
                // Interceptor to fighter or back: a switch thrown, a short rising hum, and a relay closing.
                float[] o = new float[len(.36f)];
                click(o, rng, 0, .8f);
                tone(o, 0, 260 * v, 120, .02f, .03f, .7f, 2.5f, 0);
                tone(o, .03f, 330, 740, .05f, .07f, .4f, 1.5f, 0);
                click(o, rng, .13f, .9f);
                tone(o, .13f, 180 * v, 75, .025f, .06f, .9f, 2, 0);
                yield finish(o, 1.6f, .4f);
            }
            case BOOST_END -> {
                // And going out: the roar falls away.
                float[] o = new float[len(.4f)];
                noise(o, rng, 0, 2000, 300, .15f, .6f, .005f, false);
                tone(o, 0, 400 * v, 120, .1f, .12f, .3f, 1, 0);
                yield finish(o, 1.4f, .4f);
            }
            case CLOAK -> {
                // The cloak: a hollow shimmer.
                float[] o = new float[len(.8f)];
                noise(o, rng, 0, 1200, 2400, .3f, .7f, .1f, true);
                tone(o, 0, 660, 330, .25f, .35f, .3f, 1, 2);
                comb(o, 96, .8f);
                yield finish(o, 1.4f, .4f);
            }
            case CELL -> {
                // A shield cell: a fast charge and a ping as it tops off.
                float[] o = new float[len(.5f)];
                tone(o, 0, 300, 1900, .1f, .16f, .5f, 2, .8f);
                crackle(o, rng, 0, .25f, 200, .3f, 4000);
                click(o, rng, .26f, .5f);
                tone(o, .26f, 1568, 1568, 1, .1f, .5f, 1.5f, 0);
                yield finish(o, 1.6f, .4f);
            }
            case SHIELD_DOWN -> {
                // Your shield giving out: it sags in pitch and spits sparks.
                float[] o = new float[len(.7f)];
                click(o, rng, 0, .8f);
                tone(o, 0, 900, 90, .22f, .3f, .6f, 3, 1);
                ringmod(o, 0, .7f, 170, .5f);
                crackle(o, rng, 0, .4f, 180, .4f, 3600);
                crush(o, 0, .7f, 6, .35f);
                yield finish(o, 1.8f, .4f);
            }
            case SHIELD_UP -> {
                // And coming back: a hum that climbs.
                float[] o = new float[len(.5f)];
                tone(o, 0, 220, 880, .16f, .22f, .5f, 1, .5f);
                tone(o, 0, 331, 1320, .16f, .2f, .25f, 0, 0);
                for (int i = 0; i < o.length; i++) {
                    o[i] *= Math.min(1, i / (RATE * .06f));
                }
                yield finish(o, 1.3f, .4f);
            }
            case SPAWN -> {
                // A new ship powering up, with a chime when it is ready.
                float[] o = new float[len(.85f)];
                tone(o, 0, 110, 700, .3f, .5f, .5f, 2, .5f);
                noise(o, rng, 0, 300, 3000, .4f, .4f, .25f, false);
                for (int i = 0; i < o.length; i++) {
                    o[i] *= Math.min(1, i / (RATE * .1f));
                }
                click(o, rng, .45f, .6f);
                tone(o, .45f, 880, 880, 1, .14f, .5f, 1.5f, 0);
                tone(o, .45f, 1320, 1320, 1, .1f, .25f, 0, 0);
                yield finish(o, 1.5f, .4f);
            }
            // ---- Signals -------------------------------------------------------------------
            case KILL -> {
                // A kill: the crunch of it, then two rising notes.
                float[] o = new float[len(.7f)];
                click(o, rng, 0, 1);
                tone(o, 0, 170, 60, .05f, .12f, .8f, 1.5f, 0);
                crackle(o, rng, 0, .12f, 300, .4f, 2000);
                crush(o, 0, .12f, 6, .35f);
                tone(o, .03f, 784, 784, 1, .08f, .4f, 2.5f, 0);
                tone(o, .12f, 1174.7f, 1174.7f, 1, .16f, .45f, 2.5f, 0);
                yield finish(o, 1.8f, .4f);
            }
            case ALARM -> {
                // Hull critical: three low buzzes.
                float[] o = new float[len(.46f)];
                for (int i = 0; i < 3; i++) {
                    tone(o, i * .14f, 330, 330, 1, .05f, .5f, 5, .6f);
                }
                crush(o, 0, .46f, 7, .35f);
                yield finish(o, 1.8f, .4f);
            }
            case EDGE -> {
                // The edge of the zone: two falling notes.
                float[] o = new float[len(.3f)];
                tone(o, 0, 880, 880, 1, .06f, .5f, 3, 0);
                tone(o, .1f, 660, 660, 1, .08f, .5f, 3, 0);
                yield finish(o, 1.5f, .4f);
            }
            case AWARD -> {
                // An award or a point scored: three notes climbing, with a snap on the first.
                float[] o = new float[len(.75f)];
                click(o, rng, 0, .5f);
                tone(o, 0, 587.3f, 587.3f, 1, .09f, .45f, 2, 0);
                tone(o, .09f, 880, 880, 1, .1f, .45f, 2, 0);
                tone(o, .18f, 1174.7f, 1174.7f, 1, .3f, .5f, 1.5f, 0);
                tone(o, .18f, 1762, 1762, 1, .2f, .15f, 0, 0);
                yield finish(o, 1.5f, .4f);
            }
            case RADIO -> {
                // The radio opening: a burst of static and a pip.
                float[] o = new float[len(.15f)];
                noise(o, rng, 0, 2500, 2500, .035f, .8f, .001f, true);
                crush(o, 0, .06f, 10, .7f);
                tone(o, .055f, 1320, 1320, 1, .02f, .5f, 2, 0);
                yield finish(o, 1.6f, .4f);
            }
            case DENY -> {
                // Nothing to fire, no rolls left: a flat double knock.
                float[] o = new float[len(.2f)];
                tone(o, 0, 230, 215, .05f, .03f, .7f, 4, 0);
                tone(o, .075f, 215, 200, .05f, .035f, .7f, 4, 0);
                crush(o, 0, .2f, 8, .3f);
                yield finish(o, 1.7f, .5f);
            }
            case CONFIRM -> {
                // Launch, start: two soft notes, the second a fifth above the first.
                float[] o = new float[len(.34f)];
                tone(o, 0, 523, 523, 1, .04f, .5f, .3f, 0);
                tone(o, .06f, 784, 784, 1, .08f, .5f, .3f, 0);
                tone(o, .06f, 1568, 1568, 1, .04f, .07f, 0, 0);
                yield soft(finish(o, .9f, 0), .004f);
            }
            case CLICK -> {
                // A menu tap: a soft, round tock. Menus get tapped a lot, so it has no click or grit in it.
                float[] o = new float[len(.07f)];
                tone(o, 0, 760, 600, .012f, .014f, .6f, 0, 0);
                tone(o, 0, 1520, 1200, .012f, .007f, .1f, 0, 0);
                yield soft(finish(o, .8f, 0), .003f);
            }
        };
    }

    private static int len(float seconds) {
        return (int) (seconds * RATE);
    }

    /** Eases a sound in over the given time, so that it starts without a snap. */
    private static float[] soft(float[] o, float seconds) {
        int n = Math.min(o.length, len(seconds));
        for (int i = 0; i < n; i++) {
            float k = i / (float) n;
            o[i] *= k * k * (3 - 2 * k);
        }
        return o;
    }

    // ---- The parts every recipe is made from ---------------------------------------------------
    /**
     * A tone that slides from one pitch to another, starting at a time in seconds. grit 0 is a pure sine; more
     * squares it off, which is where the bite comes from. fm bends it with a second tone an octave down.
     */
    private static void tone(
            float[] o, float at, float from, float to, float slide, float decay, float gain, float grit, float fm) {
        double p = 0, m = 0, norm = grit > 0 ? 1 / Math.tanh(1 + grit) : 1;
        int i0 = (int) (at * RATE);
        for (int i = i0; i < o.length; i++) {
            double t = (i - i0) / (double) RATE;
            double hz = to + (from - to) * Math.exp(-t / slide);
            p += hz / RATE;
            m += hz * .5 / RATE;
            double env = Math.min(1, t / .0015) * Math.exp(-t / decay);
            if (env < 1e-4 && t > .01) {
                break;
            }
            double s = Math.sin(p * 2 * Math.PI + fm * Math.sin(m * 2 * Math.PI));
            if (grit > 0) {
                s = Math.tanh(s * (1 + grit)) * norm;
            }
            o[i] += s * env * gain;
        }
    }

    /** Noise through a filter that slides from one pitch to another: a low-pass, or a narrower band. */
    private static void noise(
            float[] o,
            Random rng,
            float at,
            float from,
            float to,
            float decay,
            float gain,
            float attack,
            boolean band) {
        Synth.Filter f = new Synth.Filter(), g = new Synth.Filter();
        // Filtered noise is far quieter than a tone, and dark noise quieter still; make up for it.
        float level = gain
                * (float) Math.sqrt(1200 / Math.max(400, Math.min(from, to) + (from + to) * .2f))
                * (band ? 3.6f : 2.4f);
        int i0 = (int) (at * RATE);
        for (int i = i0; i < o.length; i++) {
            float t = (i - i0) / (float) RATE, env = (float) Math.exp(-t / decay);
            if (env < 1e-4f) {
                break;
            }
            if (((i - i0) & 31) == 0) {
                float hz = to + (from - to) * (float) Math.exp(-t / decay * 1.4f);
                f.set(hz, band ? .7f : 1.4f);
                g.set(hz * 1.3f, 1.4f);
            }
            float x = rng.nextFloat() * 2 - 1, s;
            if (band) {
                f.step(x);
                s = f.band;
            } else {
                s = g.step(f.step(x));
            }
            o[i] += s * Math.min(1, t / attack) * env * level;
        }
    }

    /** The first three thousandths of a second of something hard: a tick of bright noise. */
    private static void click(float[] o, Random rng, float at, float gain) {
        int i0 = (int) (at * RATE), n = 130;
        float lp = 0;
        for (int i = 0; i < n && i0 + i < o.length; i++) {
            float k = 1 - i / (float) n, x = rng.nextFloat() * 2 - 1;
            lp += (x - lp) * .5f;
            o[i0 + i] += (x - lp * .6f) * k * k * gain;
        }
    }

    /**
     * Crackle: sparks, debris, a sputtering motor. Small pings at random pitches around hz, about `rate` a second
     * at first and thinning out to nothing over the given time.
     */
    private static void crackle(float[] o, Random rng, float at, float seconds, float rate, float gain, float hz) {
        Synth.Filter f = new Synth.Filter();
        float t = at;
        while (true) {
            float k = (t - at) / seconds;
            t += (float) -Math.log(1 - rng.nextFloat() * .999f) / (rate * (1 - k * .85f));
            if (t >= at + seconds) {
                break;
            }
            int i0 = (int) (t * RATE), n = 60 + rng.nextInt(160);
            float g = gain * (1 - k) * (.4f + rng.nextFloat() * .6f) * 4;
            f.set(hz * (.5f + rng.nextFloat()), .5f);
            f.low = 0;
            f.band = 0;
            for (int i = 0; i < n && i0 + i < o.length; i++) {
                f.step(i < 6 ? rng.nextFloat() * 2 - 1 : 0);
                o[i0 + i] += f.band * g;
            }
        }
    }

    /** Struck metal: a handful of tones that don't line up into a note, the high ones dying first. */
    private static void metal(float[] o, Random rng, float at, float base, float decay, float gain) {
        float[] ratio = {1, 1.47f, 2.09f, 2.56f, 3.35f, 4.17f, 5.3f};
        int i0 = (int) (at * RATE);
        for (int k = 0; k < ratio.length; k++) {
            double hz = base * ratio[k] * (1 + (rng.nextFloat() - .5f) * .04f),
                    d = decay / (.6 + ratio[k] * .4),
                    g = gain / (1 + k * .35);
            for (int i = i0; i < o.length; i++) {
                double t = (i - i0) / (double) RATE, env = Math.exp(-t / d);
                if (env < 1e-4) {
                    break;
                }
                o[i] += Math.sin(t * hz * 2 * Math.PI) * env * Math.min(1, t / .0008) * g;
            }
        }
    }

    /** Coarse resampling: holds each sample for several, which adds a hard digital edge. mix is how much of it. */
    private static void crush(float[] o, float from, float to, int hold, float mix) {
        int a = (int) (from * RATE), b = Math.min(o.length, (int) (to * RATE));
        float held = 0;
        for (int i = a; i < b; i++) {
            if ((i - a) % hold == 0) {
                held = o[i];
            }
            o[i] += (held - o[i]) * mix;
        }
    }

    /** Multiplies by a tone, which turns a sound into a buzz: electricity. */
    private static void ringmod(float[] o, float from, float to, float hz, float mix) {
        int a = (int) (from * RATE), b = Math.min(o.length, (int) (to * RATE));
        for (int i = a; i < b; i++) {
            o[i] *= 1 - mix + mix * (float) Math.sin(i * hz * 2 * Math.PI / RATE);
        }
    }

    /** Squeezes what is there so far against a ceiling: quiet detail comes up and the loud part tears a little. */
    private static void drive(float[] o, float amount) {
        float peak = 1e-6f;
        for (float x : o) {
            peak = Math.max(peak, Math.abs(x));
        }
        for (int i = 0; i < o.length; i++) {
            o[i] = (float) Math.tanh(o[i] / peak * amount) * peak;
        }
    }

    /** A short echo fed back on itself: a hollow, pipe-like ring. */
    private static void comb(float[] o, int delay, float feedback) {
        for (int i = delay; i < o.length; i++) {
            o[i] += o[i - delay] * feedback;
        }
    }

    /**
     * Removes rumble too low for any phone to play, lifts the top by `air` (1 doubles everything above about
     * 1.5 kHz, where crunch lives), squeezes the sound up to one level, and fades the end so it never stops with
     * a click.
     */
    private static float[] finish(float[] o, float squeeze, float air) {
        float lp = 0, mid = 0, peak = 1e-6f;
        for (int i = 0; i < o.length; i++) {
            // Cuts below about 75 Hz.
            lp += (o[i] - lp) * .011f;
            o[i] -= lp;
            mid += (o[i] - mid) * .2f;
            o[i] += (o[i] - mid) * air;
            peak = Math.max(peak, Math.abs(o[i]));
        }
        int fade = Math.min(o.length / 4, RATE / 50);
        float top = (float) Math.tanh(squeeze);
        for (int i = 0; i < o.length; i++) {
            o[i] = (float) Math.tanh(o[i] / peak * squeeze) / top * .9f;
            if (i > o.length - fade) {
                o[i] *= (o.length - i) / (float) fade;
            }
        }
        return o;
    }
}
