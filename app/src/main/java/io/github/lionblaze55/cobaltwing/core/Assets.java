package io.github.lionblaze55.cobaltwing.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Reads the files in src/main/resources, the same way on a phone and on a computer. */
public final class Assets {
    private Assets() {}

    /** A file from app/src/main/resources: a shader or a sound. */
    public static byte[] bytes(String name) {
        try (InputStream in = Assets.class.getResourceAsStream("/" + name)) {
            if (in == null) {
                throw new IllegalStateException("Missing from src/main/resources: " + name);
            }
            byte[] all = new byte[Math.max(4096, in.available())];
            int length = 0;
            for (int n; (n = in.read(all, length, all.length - length)) >= 0; ) {
                length += n;
                if (length == all.length) {
                    all = Arrays.copyOf(all, length * 2);
                }
            }
            return Arrays.copyOf(all, length);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String text(String name) {
        return new String(bytes(name), StandardCharsets.UTF_8);
    }
}
