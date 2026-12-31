package io.github.lionblaze55.cobaltwing.android;

import android.app.Activity;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.view.Display;
import android.view.Surface;
import android.view.WindowManager;

/** How many times a second the screen is drawn: asking for more or fewer, and keeping motion even at any rate. */
final class RefreshRate {
    private final Activity activity;
    private final GLSurfaceView view;
    private int frameCount;
    /** The time between two frames in seconds, or 0 if it isn't known. */
    private volatile float period;
    /** What the setting asked for, in times a second. */
    private volatile float wantedRate;

    RefreshRate(Activity activity, GLSurfaceView view) {
        this.activity = activity;
        this.view = view;
    }

    /** The surface is new or has changed. */
    void surfaceChanged() {
        read();
        vote();
    }

    /**
     * Frames arrive on the display's beat, but the clock wobbles a little. Snapping the time since the last frame to
     * whole refresh periods keeps motion even.
     */
    float steady(float dt) {
        if (frameCount++ % 120 == 0) {
            read();
        }
        if (period > 0) {
            float n = Math.round(dt / period);
            if (n >= 1 && n <= 4 && Math.abs(dt - n * period) < period * .3f) {
                return n * period;
            }
        }
        return dt;
    }

    /** Asks how fast the screen is going. */
    private void read() {
        try {
            float hz = activity.getWindowManager().getDefaultDisplay().getRefreshRate();
            period = hz >= 30 && hz <= 480 ? 1 / hz : 0;
        } catch (RuntimeException e) {
            period = 0;
        }
    }

    /** Android 11 and later also take a frame rate vote on the surface itself. */
    private void vote() {
        if (Build.VERSION.SDK_INT < 30 || wantedRate <= 0) {
            return;
        }
        try {
            view.getHolder().getSurface().setFrameRate(wantedRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);
        } catch (RuntimeException e) {
            /* The surface is gone. */
        }
    }

    /** See Platform.setMaxRefresh. */
    void set(boolean high) {
        activity.runOnUiThread(() -> {
            try {
                Display d = activity.getWindowManager().getDefaultDisplay();
                Display.Mode cur = d.getMode(), best = cur;
                for (Display.Mode m : d.getSupportedModes()) {
                    if (m.getPhysicalWidth() != cur.getPhysicalWidth()
                            || m.getPhysicalHeight() != cur.getPhysicalHeight()) {
                        continue;
                    }
                    float r = m.getRefreshRate(), b = best.getRefreshRate();
                    if (high ? r > b + .5f : Math.abs(r - 60) < Math.abs(b - 60) - .5f) {
                        best = m;
                    }
                }
                WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
                lp.preferredDisplayModeId = best.getModeId();
                lp.preferredRefreshRate = best.getRefreshRate();
                activity.getWindow().setAttributes(lp);
                wantedRate = best.getRefreshRate();
                vote();
            } catch (RuntimeException e) {
                /* Stay on the system's choice. */
            }
        });
    }
}
