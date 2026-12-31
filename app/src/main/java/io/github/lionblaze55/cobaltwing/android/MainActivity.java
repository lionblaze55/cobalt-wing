package io.github.lionblaze55.cobaltwing.android;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputFilter;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import io.github.lionblaze55.cobaltwing.game.App;
import io.github.lionblaze55.cobaltwing.game.Platform;
import io.github.lionblaze55.cobaltwing.game.Update;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Where Android and the game meet: the window, the thread that draws, touch and the save. Everything the game asks for
 * through Platform ends up here, and the bigger jobs have a class each.
 */
public final class MainActivity extends Activity implements Platform, GLSurfaceView.Renderer {
    private App app;
    private GLSurfaceView view;
    private RefreshRate refresh;
    private MotionSensor motion;
    private SoundOutput sound;
    private FilePicker files;
    private WifiDirect wifi;
    private Installer installer;
    private Vibrator vibrator;
    private final Update update = new Update();
    /** When the last frame was drawn, or 0 if there wasn't one since the game came back. */
    private long lastFrame;

    // ---- The app ----

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        motion = new MotionSensor(this);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        wifi = new WifiDirect(this);
        installer = new Installer(this, update);
        installer.register();
        view = new GLSurfaceView(this);
        refresh = new RefreshRate(this, view);
        files = new FilePicker(this, this::loadSave, view::queueEvent);
        app = new App(this); // It asks for the save and the refresh rate right away.
        sound = new SoundOutput(app.synth);
        view.setEGLContextClientVersion(3);
        // 16-bit depth would flicker across a 9 km draw distance.
        view.setEGLConfigChooser(8, 8, 8, 0, 24, 0);
        view.setPreserveEGLContextOnPause(true);
        view.setRenderer(this);
        setContentView(view);
        hideSystemBars();
    }

    @Override
    protected void onResume() {
        super.onResume();
        view.onResume();
        hideSystemBars();
        motion.resume();
        refresh.resume();
        wifi.resume();
        sound.start();
        lastFrame = 0;
    }

    @Override
    protected void onPause() {
        super.onPause();
        view.queueEvent(() -> app.onPause());
        view.onPause();
        motion.pause();
        refresh.pause();
        wifi.pause();
        sound.stop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        wifi.stop();
        installer.unregister();
        // Off the main thread, which may not touch the network.
        new Thread((Runnable) () -> app.shutdown(), "cw-close").start();
    }

    @Override
    public void onBackPressed() {
        if (app.atTitle()) {
            finish();
        } else {
            app.back();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) {
            hideSystemBars();
        }
    }

    /** Uses the whole screen, camera hole included. Android brings its bars back at times, so this runs often. */
    private void hideSystemBars() {
        getWindow()
                .getDecorView()
                .setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
    }

    /**
     * While flying, a thumb sliding in from the side of the screen steers. Android would take it for its back swipe.
     */
    @Override
    public void flying(final boolean on) {
        if (Build.VERSION.SDK_INT < 29) {
            return;
        }
        runOnUiThread(() -> view.setSystemGestureExclusionRects(
                on
                        ? Collections.singletonList(new android.graphics.Rect(0, 0, view.getWidth(), view.getHeight()))
                        : Collections.<android.graphics.Rect>emptyList()));
    }

    // ---- Drawing ----

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig cfg) {
        app.surfaceCreated();
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int w, int h) {
        app.surfaceChanged(w, h);
        refresh.surfaceChanged();
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 1 / 60f : (now - lastFrame) / 1e9f;
        lastFrame = now;
        app.frame(refresh.steady(dt));
    }

    @Override
    public void setMaxRefresh(boolean high) {
        refresh.set(high);
    }

    @Override
    public void pace(int fps) {
        refresh.pace(fps);
    }

    @Override
    public void keepScreenOn(boolean on) {
        runOnUiThread(() -> view.setKeepScreenOn(on));
    }

    // ---- Touch ----

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int index = e.getActionIndex(), here = 0;
        for (int i = 0; i < e.getPointerCount(); i++) {
            if (e.getPointerId(i) < 24) {
                here |= 1 << e.getPointerId(i);
            }
        }
        app.touchEvent(4, here, 0, 0);
        switch (action) {
            case MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                app.touchEvent(0, e.getPointerId(index), e.getX(index), e.getY(index));
            case MotionEvent.ACTION_MOVE -> {
                for (int i = 0; i < e.getPointerCount(); i++) {
                    app.touchEvent(1, e.getPointerId(i), e.getX(i), e.getY(i));
                }
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                app.touchEvent(2, e.getPointerId(index), e.getX(index), e.getY(index));
            case MotionEvent.ACTION_CANCEL -> {
                // A system gesture took every finger at once, not just one.
                app.touchEvent(3, 0, 0, 0);
            }
            default -> {}
        }
        return true;
    }

    // ---- Motion ----

    @Override
    public void feelMotion(boolean on) {
        runOnUiThread(() -> motion.need(on));
    }

    @Override
    public float[] tilt() {
        return motion.read();
    }

    @Override
    public void recenterTilt() {
        motion.tilt.center();
    }

    @Override
    public boolean consumeShake() {
        return motion.tilt.takeShake(System.nanoTime());
    }

    @Override
    public void vibrate(int ms) {
        if (vibrator != null && vibrator.hasVibrator()) {
            motion.tilt.deafUntil(System.nanoTime() + (ms + 200) * 1000000L);
            try {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } catch (RuntimeException e) {
                /* Not worth stopping the game. */
            }
        }
    }

    // ---- The save ----

    private File saveFile() {
        return new File(getFilesDir(), "save.txt");
    }

    @Override
    public String loadSave() {
        File f = saveFile();
        if (!f.exists()) {
            return null;
        }
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] d = new byte[(int) f.length()];
            int n = in.read(d);
            return new String(d, 0, Math.max(0, n), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    public void writeSave(String text) {
        File tmp = new File(getFilesDir(), "save.tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            return;
        }
        tmp.renameTo(saveFile()); // Rename so a crash mid-write cannot wipe progress.
    }

    @Override
    public void exportFile(String name, String text, Consumer<Boolean> done) {
        files.save(name, text, done);
    }

    @Override
    public void importFile(Consumer<String> done) {
        files.open(done);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        files.picked(request, result, data);
    }

    // ---- Other apps and the keyboard ----

    @Override
    public void promptText(final String title, final String current, final Consumer<String> done) {
        final Activity self = this;
        runOnUiThread(() -> {
            AlertDialog.Builder dialog =
                    new AlertDialog.Builder(self, android.R.style.Theme_DeviceDefault_Dialog_Alert);
            final EditText box = new EditText(dialog.getContext());
            // Keeps the game in view behind the keyboard.
            box.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            box.setText(current);
            box.setSingleLine(true);
            box.setFilters(new InputFilter[] {new InputFilter.LengthFilter(16)});
            box.setSelection(box.getText().length());
            dialog.setTitle(title)
                    .setView(box)
                    .setPositiveButton("OK", (android.content.DialogInterface.OnClickListener) (d, w) -> {
                        final String s = box.getText().toString();
                        view.queueEvent(() -> done.accept(s));
                        hideSystemBars();
                    })
                    .setNegativeButton(
                            "Cancel", (android.content.DialogInterface.OnClickListener) (d, w) -> hideSystemBars())
                    .show();
        });
    }

    @Override
    public void share(final String text) {
        runOnUiThread(() -> {
            try {
                startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null));
            } catch (ActivityNotFoundException e) {
                /* Nothing to share with. */
            }
        });
    }

    @Override
    public void openUrl(final String url) {
        runOnUiThread(() -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (ActivityNotFoundException e) {
                /* No browser. */
            }
        });
    }

    // ---- Updates ----

    @Override
    public Update update() {
        return update;
    }

    @Override
    public void checkForUpdate() {
        installer.check();
    }

    @Override
    public void installUpdate() {
        installer.downloadAndInstall();
    }

    @Override
    public String version() {
        return installer.installedVersion();
    }

    // ---- Wi-Fi Direct ----

    @Override
    public void p2pStartHost() {
        wifi.startHost();
    }

    @Override
    public void p2pStartScan() {
        wifi.startScan();
    }

    @Override
    public List<Peer> p2pPeers() {
        return wifi.peers();
    }

    @Override
    public void p2pConnect(String address) {
        wifi.connect(address);
    }

    @Override
    public InetAddress p2pOwnerAddress() {
        return wifi.ownerAddress();
    }

    @Override
    public String p2pStatus() {
        return wifi.status();
    }

    @Override
    public void p2pStop() {
        wifi.stop();
    }

    @Override
    public void requestP2pPermission() {
        // From Android 12 on, a request for precise location is ignored unless it also asks for approximate.
        final String perm = WifiDirect.neededPermission();
        if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) {
            runOnUiThread(() -> requestPermissions(new String[] {perm, Manifest.permission.ACCESS_COARSE_LOCATION}, 7));
        }
    }
}
