package io.github.lionblaze55.cobaltwing.sound;

import io.github.lionblaze55.cobaltwing.core.Assets;
import java.nio.ByteBuffer;

/**
 * The sound effects as the build left them (see tools/sounds/MakeSounds): for every take of every Sound, in order, how
 * many samples it has and then the samples, 16 bits each.
 */
final class SoundFile {
    static final String NAME = "sounds.pcm";
    /** The sample that stands for 1. */
    static final float FULL = 32767;

    private SoundFile() {}

    /** The samples of every sound, by its number and take. */
    static short[][][] load() {
        ByteBuffer file = ByteBuffer.wrap(Assets.bytes(NAME));
        Sound[] sounds = Sound.values();
        short[][][] all = new short[sounds.length][][];
        for (Sound sound : sounds) {
            short[][] takes = all[sound.ordinal()] = new short[sound.takes][];
            for (int n = 0; n < takes.length; n++) {
                takes[n] = new short[file.getInt()];
                file.asShortBuffer().get(takes[n]);
                file.position(file.position() + takes[n].length * 2);
            }
        }
        return all;
    }
}
