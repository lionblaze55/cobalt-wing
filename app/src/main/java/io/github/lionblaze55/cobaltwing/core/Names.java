package io.github.lionblaze55.cobaltwing.core;

import java.util.Locale;

/** Names people type, here or on another phone: only plain capitals, digits and a few signs, and not too many. */
public final class Names {
    private Names() {}

    public static String pilot(String s) {
        return clean(s, "PILOT", 12);
    }

    /** other: what it is called when nothing is left. */
    public static String clean(String s, String other, int most) {
        String t = s == null ? "" : s.replaceAll("[^A-Za-z0-9 _\\-]", "").trim().toUpperCase(Locale.ROOT);
        return t.isEmpty() ? other : t.length() > most ? t.substring(0, most) : t;
    }
}
