package io.github.lionblaze55.cobaltwing.android;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.net.Uri;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputFilter;
import android.view.Display;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import io.github.lionblaze55.cobaltwing.game.App;
import io.github.lionblaze55.cobaltwing.game.Platform;
import io.github.lionblaze55.cobaltwing.game.Tilt;
import io.github.lionblaze55.cobaltwing.game.Update;
import io.github.lionblaze55.cobaltwing.sound.Synth;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** The whole Android layer: window, GL thread, touch, motion sensors, audio and saves. */
public final class MainActivity extends Activity implements Platform, SensorEventListener, GLSurfaceView.Renderer {
    private App app;
    private GLSurfaceView view;
    private WifiDirect wifi;
    private final Update update = new Update();
    private Installer installer;
    private SensorManager sensors;
    private Sensor motionSensor;
    private boolean rotationVector;
    private Sensor shakeSensor;
    private Vibrator vibrator;
    private volatile boolean audioRun;
    private Thread audioThread;
    private long lastFrame;

    // Tilt state
    private final float[] matrix = new float[9];
    private final Tilt tilt = new Tilt();

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        // Game rotation vector fuses the gyroscope with the accelerometer, so it responds instantly with no compass
        // drift.
        motionSensor = sensors.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        rotationVector = motionSensor != null;
        if (motionSensor == null) {
            motionSensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
        }
        if (motionSensor == null) {
            motionSensor = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        shakeSensor = sensors.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        wifi = new WifiDirect(this);
        installer = new Installer(this, update);
        installer.register();
        app = new App(this);
        view = new GLSurfaceView(this);
        view.setEGLContextClientVersion(3);
        // 16-bit depth would flicker across a 9 km draw distance.
        view.setEGLConfigChooser(8, 8, 8, 0, 24, 0);
        view.setPreserveEGLContextOnPause(true);
        view.setRenderer(this);
        setContentView(view);
        hideSystemBars();
    }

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

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) {
            hideSystemBars();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        view.onResume();
        hideSystemBars();
        awake = true;
        felt = System.nanoTime();
        listen();
        wifi.resume();
        startAudio();
        lastFrame = 0;
    }

    @Override
    protected void onPause() {
        super.onPause();
        awake = false;
        view.queueEvent(() -> app.onPause());
        view.onPause();
        if (motionSensor != null) {
            sensors.unregisterListener(this);
        }
        wifi.pause();
        stopAudio();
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

    // ---- Renderer --------------------------------------------------------------------------
    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig cfg) {
        app.surfaceCreated();
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int w, int h) {
        app.surfaceChanged(w, h);
        readRefresh();
        voteFrameRate();
    }

    private int frameCount;
    private volatile float period, wantedRate;

    private void readRefresh() {
        try {
            float hz = getWindowManager().getDefaultDisplay().getRefreshRate();
            period = hz >= 30 && hz <= 480 ? 1 / hz : 0;
        } catch (RuntimeException e) {
            period = 0;
        }
    }

    /** Android 11 and later also take a frame rate vote on the surface itself. */
    private void voteFrameRate() {
        if (Build.VERSION.SDK_INT < 30 || wantedRate <= 0) {
            return;
        }
        try {
            view.getHolder().getSurface().setFrameRate(wantedRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);
        } catch (RuntimeException e) {
            /* The surface is gone. */
        }
    }

    @Override
    public void setMaxRefresh(final boolean high) {
        runOnUiThread(() -> {
            try {
                Display d = getWindowManager().getDefaultDisplay();
                Display.Mode cur = d.getMode(), best = cur;
                Display.Mode[] modes = d.getSupportedModes();
                for (int i = 0; i < modes.length; i++) {
                    Display.Mode m = modes[i];
                    if (m.getPhysicalWidth() != cur.getPhysicalWidth()
                            || m.getPhysicalHeight() != cur.getPhysicalHeight()) {
                        continue;
                    }
                    float r = m.getRefreshRate(), b = best.getRefreshRate();
                    if (high ? r > b + .5f : Math.abs(r - 60) < Math.abs(b - 60) - .5f) {
                        best = m;
                    }
                }
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.preferredDisplayModeId = best.getModeId();
                lp.preferredRefreshRate = best.getRefreshRate();
                getWindow().setAttributes(lp);
                wantedRate = best.getRefreshRate();
                voteFrameRate();
            } catch (RuntimeException e) {
                /* Stay on the system's choice. */
            }
        });
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 1 / 60f : (now - lastFrame) / 1e9f;
        lastFrame = now;
        // Frames arrive on the display's beat, but the clock read here wobbles a little. Snapping to whole refresh
        // periods keeps motion even.
        if (frameCount++ % 120 == 0) {
            readRefresh();
        }
        if (period > 0) {
            float n = Math.round(dt / period);
            if (n >= 1 && n <= 4 && Math.abs(dt - n * period) < period * .3f) {
                dt = n * period;
            }
        }
        app.frame(dt);
    }

    // ---- Touch -----------------------------------------------------------------------------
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

    // ---- Motion ----------------------------------------------------------------------------
    @Override
    public void onSensorChanged(SensorEvent e) {
        if (e.sensor == shakeSensor && shakeSensor != motionSensor) {
            tilt.jolt(e.values[0], e.values[1], e.values[2], System.nanoTime());
            return;
        }
        felt = System.nanoTime();
        float ux, uy, uz; // World up, in device coordinates.
        if (rotationVector) {
            SensorManager.getRotationMatrixFromVector(matrix, e.values);
            ux = matrix[6];
            uy = matrix[7];
            uz = matrix[8];
        } else {
            float l = (float)
                    Math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]);
            if (l < .01f) {
                return;
            }
            ux = e.values[0] / l;
            uy = e.values[1] / l;
            uz = e.values[2] / l;
        }
        // The game is locked to landscape, but either long edge may be down.
        tilt.feed(
                ux, uy, uz, getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_270, e.timestamp);
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) {}

    @Override
    public float[] tilt() {
        if (motionSensor == null) {
            return null;
        }
        // Some phones let the motion sensor fall silent. Starting it again brings the steering back.
        if (awake && System.nanoTime() - felt > 400000000L) {
            felt = System.nanoTime();
            runOnUiThread(() -> listen());
        }
        return tilt.read();
    }

    private volatile long felt; // When the motion sensor last spoke
    private volatile boolean awake;

    private void listen() {
        if (!awake || motionSensor == null) {
            return;
        }
        sensors.unregisterListener(this);
        sensors.registerListener(this, motionSensor, 10000); // 100 times a second
        if (shakeSensor != null && shakeSensor != motionSensor) {
            sensors.registerListener(this, shakeSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    public void recenterTilt() {
        tilt.center();
    }

    @Override
    public boolean consumeShake() {
        return tilt.takeShake(System.nanoTime());
    }

    // ---- Audio -----------------------------------------------------------------------------
    private void startAudio() {
        if (audioRun) {
            return;
        }
        audioRun = true;
        audioThread = new Thread((Runnable) () -> audioLoop(), "cw-audio");
        audioThread.setPriority(Thread.MAX_PRIORITY);
        audioThread.start();
    }

    private void stopAudio() {
        audioRun = false;
        if (audioThread != null) {
            try {
                audioThread.join(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            audioThread = null;
        }
    }

    private void audioLoop() {
        while (audioRun) {
            playAudio();
            // The output went away, as when headphones disconnect. Open it again instead of staying silent.
            if (audioRun) {
                try {
                    Thread.sleep(300);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    private void playAudio() {
        int min =
                AudioTrack.getMinBufferSize(Synth.RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        int bytes = Math.max(min, 2048 * 4);
        AudioTrack track;
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(Synth.RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build())
                    .setBufferSizeInBytes(bytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            track.play();
        } catch (RuntimeException e) {
            return;
        } // No audio device: the game still plays.
        short[] buf = new short[1024] /* 512 frames, left and right */;
        while (audioRun) {
            app.synth.fill(buf, buf.length / 2);
            if (track.write(buf, 0, buf.length) < 0) {
                break;
            }
        }
        try {
            track.stop();
        } catch (IllegalStateException e) {
            /* It is already gone. */
        }
        track.release();
    }

    // ---- Saves and small services ----------------------------------------------------------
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
    public void vibrate(int ms) {
        if (vibrator != null && vibrator.hasVibrator()) {
            tilt.deafUntil(System.nanoTime() + (ms + 200) * 1000000L);
            try {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } catch (RuntimeException e) {
                /* Not worth stopping the game. */
            }
        }
    }

    // ---- Updates ---------------------------------------------------------------------------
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
                        ? java.util.Collections.singletonList(
                                new android.graphics.Rect(0, 0, view.getWidth(), view.getHeight()))
                        : java.util.Collections.<android.graphics.Rect>emptyList()));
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

    // ---- Files the player picks: Android's own file screen does the rest, so no permission is needed ----
    private static final int EXPORT = 7, IMPORT = 8, LARGEST_FILE = 200_000;
    private String exporting;
    private Consumer<Boolean> exported;
    private Consumer<String> imported;

    @Override
    public void exportFile(final String name, final String text, final Consumer<Boolean> done) {
        runOnUiThread(() -> {
            exporting = text;
            exported = done;
            pickFile(
                    new Intent(Intent.ACTION_CREATE_DOCUMENT)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TITLE, name),
                    EXPORT);
        });
    }

    @Override
    public void importFile(final Consumer<String> done) {
        runOnUiThread(() -> {
            imported = done;
            // Some file managers forget that it is text.
            pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), IMPORT);
        });
    }

    private void pickFile(Intent screen, int request) {
        try {
            startActivityForResult(screen.addCategory(Intent.CATEGORY_OPENABLE), request);
        } catch (ActivityNotFoundException e) {
            onActivityResult(request, RESULT_CANCELED, null);
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        Uri file = result == RESULT_OK && data != null ? data.getData() : null;
        if (request == EXPORT && exported != null) {
            final Consumer<Boolean> done = exported;
            final boolean ok = file != null && writeFile(file, exporting);
            exported = null;
            exporting = null;
            view.queueEvent(() -> done.accept(ok));
        } else if (request == IMPORT && imported != null) {
            final Consumer<String> done = imported;
            final String text = file == null ? null : readFile(file);
            imported = null;
            view.queueEvent(() -> done.accept(text));
        }
    }

    private boolean writeFile(Uri file, String text) {
        // "wt" also cuts off what is left of a longer file that is written over.
        try (OutputStream out = getContentResolver().openOutputStream(file, "wt")) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private String readFile(Uri file) {
        try (InputStream in = getContentResolver().openInputStream(file)) {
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

    // ---- Wi-Fi Direct passthrough ----------------------------------------------------------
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
