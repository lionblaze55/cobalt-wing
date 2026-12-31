package io.github.lionblaze55.cobaltwing.android;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInstaller;
import android.os.Build;
import io.github.lionblaze55.cobaltwing.game.Update;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * The built-in updater: checks GitHub, downloads the APK and hands it to Android's installer, which
 * asks the player to confirm. The first time, Android also asks to allow installs from this app.
 */
final class Installer {
    private static final String ACTION = "io.github.lionblaze55.cobaltwing.INSTALL_STATUS";
    private final Activity activity;
    private final Update update;
    private final Releases releases = new Releases(Releases.LATEST);
    private boolean busy;

    private final BroadcastReceiver status = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            int code = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (code == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    activity.startActivity(confirm);
                    return;
                }
            }
            // Success never gets here: Android stops the game to replace it.
            // The player said no.
            if (code == PackageInstaller.STATUS_FAILURE_ABORTED) {
                update.state = Update.State.AVAILABLE;
            } else if (code == PackageInstaller.STATUS_FAILURE_CONFLICT
                    || code == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE) {
                update.fail("This version cannot be installed over the one you have.");
            } else {
                update.fail("Android could not install the update.");
            }
        }
    };

    Installer(Activity a, Update u) {
        activity = a;
        update = u;
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag") // The flag it asks for only exists since Android 13.
    void register() {
        IntentFilter f = new IntentFilter(ACTION);
        if (Build.VERSION.SDK_INT >= 33) {
            activity.registerReceiver(status, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            activity.registerReceiver(status, f);
        }
    }

    void unregister() {
        activity.unregisterReceiver(status);
    }

    String installedVersion() {
        try {
            return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "0";
        }
    }

    void check() {
        update.state = Update.State.CHECKING;
        run("Could not reach GitHub. Check your connection.", () -> releases.check(installedVersion(), update));
    }

    void downloadAndInstall() {
        update.progress = 0;
        update.state = Update.State.DOWNLOADING;
        run("The update did not download. Try again later.", () -> {
            File apk = new File(activity.getCacheDir(), "update.apk");
            releases.download(apk, update);
            update.state = Update.State.INSTALLING;
            install(apk);
            apk.delete();
        });
    }

    /** Hands a downloaded update to Android, which asks the player. */
    private void install(File apk) throws IOException {
        PackageInstaller pi = activity.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(activity.getPackageName());
        int id = pi.createSession(params);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(apk);
                    OutputStream out = s.openWrite("game", 0, apk.length())) {
                byte[] buf = new byte[32 * 1024];
                for (int n; (n = in.read(buf)) >= 0; ) {
                    out.write(buf, 0, n);
                }
                s.fsync(out);
            }
            // Mutable, because Android adds the result to the intent.
            int flags =
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            s.commit(PendingIntent.getBroadcast(
                            activity, id, new Intent(ACTION).setPackage(activity.getPackageName()), flags)
                    .getIntentSender());
        }
    }

    private interface Job {
        void run() throws IOException;
    }

    /** Runs one job at a time in the background. */
    private void run(final String failure, final Job job) {
        synchronized (this) {
            if (busy) {
                return;
            }
            busy = true;
        }
        new Thread(
                        new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    job.run();
                                } catch (IOException | RuntimeException e) {
                                    update.fail(failure);
                                } finally {
                                    synchronized (Installer.this) {
                                        busy = false;
                                    }
                                }
                            }
                        },
                        "updater")
                .start();
    }
}
