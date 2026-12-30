package io.github.lionblaze55.cobaltwing.sound;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Renders every sound effect into the file the game loads. The build runs it (see app/build.gradle). */
public final class MakeSounds {
    private MakeSounds() {}

    public static void main(String[] args) throws IOException {
        Path file = Path.of(args[0], SoundFile.NAME);
        Files.createDirectories(file.getParent());
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(file)))) {
            for (Sound sound : Sound.values()) {
                for (int n = 0; n < sound.takes; n++) {
                    float[] take = SoundRecipes.render(sound, n);
                    out.writeInt(take.length);
                    for (float x : take) {
                        out.writeShort(Math.round(x * SoundFile.FULL));
                    }
                }
            }
        }
    }
}
