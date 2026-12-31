package io.github.lionblaze55.cobaltwing.android;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Saves text to a file the player picks, and reads one back. Android's own file screen does the picking, so the game
 * needs no permission for it.
 */
final class FilePicker {
    private static final int EXPORT = 7, IMPORT = 8, LARGEST_FILE = 200_000;
    // What will be written, and who wants to know how it went. Null when nobody is waiting.
    private String exporting;
    private Consumer<Boolean> exported;
    private Consumer<String> imported;

    private final Activity activity;
    /** The save as it was last stored. */
    private final Supplier<String> stored;
    /** Runs something on the game's thread. */
    private final Consumer<Runnable> gameThread;

    FilePicker(Activity activity, Supplier<String> stored, Consumer<Runnable> gameThread) {
        this.activity = activity;
        this.stored = stored;
        this.gameThread = gameThread;
    }

    /** See Platform.exportFile. */
    void save(final String name, final String text, final Consumer<Boolean> done) {
        activity.runOnUiThread(() -> {
            exporting = text;
            exported = done;
            show(
                    new Intent(Intent.ACTION_CREATE_DOCUMENT)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TITLE, name),
                    EXPORT);
        });
    }

    /** See Platform.importFile. */
    void open(final Consumer<String> done) {
        activity.runOnUiThread(() -> {
            imported = done;
            // Some file managers forget that it is text.
            show(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), IMPORT);
        });
    }

    private void show(Intent screen, int request) {
        try {
            activity.startActivityForResult(screen.addCategory(Intent.CATEGORY_OPENABLE), request);
        } catch (ActivityNotFoundException e) {
            picked(request, Activity.RESULT_CANCELED, null);
        }
    }

    /** Android calls this, by way of MainActivity, once the player has picked a file or gone back. */
    void picked(int request, int result, Intent data) {
        Uri file = result == Activity.RESULT_OK && data != null ? data.getData() : null;
        if (request == EXPORT && exported != null) {
            final Consumer<Boolean> done = exported;
            final boolean ok = file != null && writeFile(file, exporting);
            exported = null;
            exporting = null;
            gameThread.accept(() -> done.accept(ok));
        } else if (request == EXPORT && file != null) {
            // Android closed the game while the file screen was up, and has just started it again.
            String save = stored.get();
            if (save != null) {
                writeFile(file, save);
            }
        } else if (request == IMPORT && imported != null) {
            final Consumer<String> done = imported;
            final String text = file == null ? null : readFile(file);
            imported = null;
            gameThread.accept(() -> done.accept(text));
        }
    }

    private boolean writeFile(Uri file, String text) {
        // "wt" also cuts off what is left of a longer file that is written over.
        try (OutputStream out = activity.getContentResolver().openOutputStream(file, "wt")) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private String readFile(Uri file) {
        try (InputStream in = activity.getContentResolver().openInputStream(file)) {
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] part = new byte[8192];
            for (int n; (n = in.read(part)) > 0 && all.size() < LARGEST_FILE; ) {
                all.write(part, 0, n);
            }
            return new String(all.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            return "";
        }
    }
}
