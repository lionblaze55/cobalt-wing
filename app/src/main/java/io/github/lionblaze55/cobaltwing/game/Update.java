package io.github.lionblaze55.cobaltwing.game;

/**
 * What the update popup shows. The Android layer fills it in from its own thread (see
 * android/Releases and android/Installer); the game reads it every frame.
 */
public final class Update {
    /** NONE: nothing to show. The rest follow in order; FAILED can come after any of them. */
    public enum State {
        NONE,
        CHECKING,
        CURRENT,
        AVAILABLE,
        DOWNLOADING,
        INSTALLING,
        FAILED
    }

    public volatile State state = State.NONE;
    /** The new version and its release notes. Set before the state becomes AVAILABLE. */
    public volatile String version = "", notes = "";
    /** Download progress, 0 to 1. */
    public volatile float progress;
    /** Why it failed, for the player. */
    public volatile String error = "";

    public void fail(String why) {
        error = why;
        state = State.FAILED;
    }

    /** True if version a is newer than b, number by number, so 1.10.0 is newer than 1.9.2. A leading "v" is ignored. */
    public static boolean isNewer(String a, String b) {
        int[] x = parts(a), y = parts(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? x[i] : 0, q = i < y.length ? y[i] : 0;
            if (p != q) {
                return p > q;
            }
        }
        return false;
    }

    private static int[] parts(String v) {
        String[] s = v.trim().replaceFirst("^v", "").split("[.\\-]");
        int[] n = new int[s.length];
        for (int i = 0; i < s.length; i++) {
            try {
                n[i] = Integer.parseInt(s[i]);
            } catch (NumberFormatException e) {
                n[i] = 0;
            }
        }
        return n;
    }

    /**
     * Release notes as plain text, one paragraph per line: wrapped lines are joined up, bold,
     * headings and links lose their markup, and the install footer is dropped, since it is for
     * people reading the release page.
     */
    public static String cleanNotes(String markdown) {
        StringBuilder out = new StringBuilder();
        for (String raw : markdown.replace("\r", "").split("\n")) {
            String t = raw.trim();
            if (t.startsWith("**Install")) {
                break;
            }
            if (t.isEmpty()) {
                continue;
            }
            boolean wrapped = raw.startsWith("  ") && out.length() > 0;
            t = t.replaceFirst("^#+\\s*", "")
                    .replaceFirst("^\\*\\s+", "- ")
                    .replace("**", "")
                    .replace("`", "")
                    .replaceAll("\\[([^\\]]+)\\]\\([^)]+\\)", "$1");
            if (out.length() > 0) {
                out.append(wrapped ? ' ' : '\n');
            }
            out.append(t);
        }
        return out.toString();
    }
}
