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

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

import io.github.lionblaze55.cobaltwing.core.Synth;
import io.github.lionblaze55.cobaltwing.game.App;
import io.github.lionblaze55.cobaltwing.game.Platform;
import io.github.lionblaze55.cobaltwing.game.Update;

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
    private volatile boolean shaken;
    private long lastShake;
    private Vibrator vibrator;
    private volatile boolean audioRun;
    private Thread audioThread;
    private long lastFrame;

    // Tilt state
    private final float[] matrix = new float[9];
    private volatile float rawPitch, rawRoll;
    private volatile float neutralPitch;
    private volatile boolean needCenter = true, haveSample;
    private final float[] tiltOut = new float[2];

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        // Game rotation vector fuses the gyroscope with the accelerometer, so it responds instantly with no compass drift.
        motionSensor = sensors.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        rotationVector = motionSensor != null;
        if (motionSensor == null) motionSensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
        if (motionSensor == null) motionSensor = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        shakeSensor = sensors.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        wifi = new WifiDirect(this);
        installer = new Installer(this, update);
        installer.register();
        app = new App(this);
        view = new GLSurfaceView(this);
        view.setEGLContextClientVersion(3);
        view.setEGLConfigChooser(8, 8, 8, 0, 24, 0); // 16-bit depth would flicker across a 9 km draw distance.
        view.setPreserveEGLContextOnPause(true);
        view.setRenderer(this);
        setContentView(view);
        hideSystemBars();
    }

    private void hideSystemBars() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
    }

    @Override public void onWindowFocusChanged(boolean focus) { super.onWindowFocusChanged(focus); if (focus) hideSystemBars(); }

    @Override protected void onResume() {
        super.onResume();
        view.onResume();
        hideSystemBars();
        if (motionSensor != null) sensors.registerListener(this, motionSensor, SensorManager.SENSOR_DELAY_GAME);
        if (shakeSensor != null && shakeSensor != motionSensor) sensors.registerListener(this, shakeSensor, SensorManager.SENSOR_DELAY_GAME);
        wifi.resume();
        startAudio();
        lastFrame = 0;
    }

    @Override protected void onPause() {
        super.onPause();
        view.queueEvent(new Runnable() { @Override public void run() { app.onPause(); } });
        view.onPause();
        if (motionSensor != null) sensors.unregisterListener(this);
        wifi.pause();
        stopAudio();
    }

    @Override protected void onDestroy() { super.onDestroy(); wifi.stop(); installer.unregister(); }

    @Override public void onBackPressed() {
        if (app.atTitle()) finish();
        else app.back();
    }

    // ---- Renderer --------------------------------------------------------------------------
    @Override public void onSurfaceCreated(GL10 gl, EGLConfig cfg) { app.surfaceCreated(); }
    @Override public void onSurfaceChanged(GL10 gl, int w, int h) { app.surfaceChanged(w, h); readRefresh(); voteFrameRate(); }

    private int frameCount;
    private volatile float period, wantedRate;
    private void readRefresh() {
        try { float hz = getWindowManager().getDefaultDisplay().getRefreshRate(); period = hz >= 30 && hz <= 480 ? 1 / hz : 0; }
        catch (RuntimeException e) { period = 0; }
    }
    /** Android 11 and later also take a frame rate vote on the surface itself. */
    private void voteFrameRate() {
        if (Build.VERSION.SDK_INT < 30 || wantedRate <= 0) return;
        try { view.getHolder().getSurface().setFrameRate(wantedRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT); } catch (RuntimeException e) { /* The surface is gone. */ }
    }

    @Override public void setMaxRefresh(final boolean high) {
        runOnUiThread(new Runnable() { @Override public void run() {
            try {
                Display d = getWindowManager().getDefaultDisplay();
                Display.Mode cur = d.getMode(), best = cur;
                Display.Mode[] modes = d.getSupportedModes();
                for (int i = 0; i < modes.length; i++) {
                    Display.Mode m = modes[i];
                    if (m.getPhysicalWidth() != cur.getPhysicalWidth() || m.getPhysicalHeight() != cur.getPhysicalHeight()) continue;
                    float r = m.getRefreshRate(), b = best.getRefreshRate();
                    if (high ? r > b + .5f : Math.abs(r - 60) < Math.abs(b - 60) - .5f) best = m;
                }
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.preferredDisplayModeId = best.getModeId();
                lp.preferredRefreshRate = best.getRefreshRate();
                getWindow().setAttributes(lp);
                wantedRate = best.getRefreshRate();
                voteFrameRate();
            } catch (RuntimeException e) { /* Stay on the system's choice. */ }
        } });
    }
    @Override public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 1 / 60f : (now - lastFrame) / 1e9f;
        lastFrame = now;
        // Frames arrive on the display's beat, but the clock read here wobbles a little. Snapping to whole refresh
        // periods keeps motion even.
        if (frameCount++ % 120 == 0) readRefresh();
        if (period > 0) {
            float n = Math.round(dt / period);
            if (n >= 1 && n <= 4 && Math.abs(dt - n * period) < period * .3f) dt = n * period;
        }
        app.frame(dt);
    }

    // ---- Touch -----------------------------------------------------------------------------
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int index = e.getActionIndex();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                app.touchEvent(0, e.getPointerId(index), e.getX(index), e.getY(index));
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++) app.touchEvent(1, e.getPointerId(i), e.getX(i), e.getY(i));
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL:
                app.touchEvent(2, e.getPointerId(index), e.getX(index), e.getY(index));
                break;
            default:
        }
        return true;
    }

    // ---- Motion ----------------------------------------------------------------------------
    @Override public void onSensorChanged(SensorEvent e) {
        if (e.sensor == shakeSensor && shakeSensor != motionSensor) {
            float x = e.values[0], y = e.values[1], z = e.values[2];
            long now = System.nanoTime();
            // A sharp jolt of about 1.5 g, at most once per second.
            if (x * x + y * y + z * z > 15f * 15f && now - lastShake > 1000000000L) { lastShake = now; shaken = true; }
            return;
        }
        float ux, uy, uz; // World up, in device coordinates.
        if (rotationVector) {
            SensorManager.getRotationMatrixFromVector(matrix, e.values);
            ux = matrix[6]; uy = matrix[7]; uz = matrix[8];
        } else {
            float l = (float) Math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]);
            if (l < .01f) return;
            ux = e.values[0] / l; uy = e.values[1] / l; uz = e.values[2] / l;
        }
        // The game is locked to landscape, but either long edge may be down.
        int rot = getWindowManager().getDefaultDisplay().getRotation();
        float sx, sy;
        if (rot == Surface.ROTATION_270) { sx = uy; sy = -ux; }
        else { sx = -uy; sy = ux; }
        float roll = (float) Math.atan2(-sx, Math.sqrt(sy * sy + uz * uz)); // Turn the phone like a wheel. Right edge down is positive.
        float pitch = (float) Math.atan2(uz, sy); // 0 is upright facing you. Larger is lying flatter.
        if (needCenter) { neutralPitch = pitch; needCenter = false; }
        // Light smoothing removes hand tremor. The gyro keeps it responsive.
        rawRoll += (roll - rawRoll) * .5f;
        rawPitch += (pitch - rawPitch) * .5f;
        haveSample = true;
    }
    @Override public void onAccuracyChanged(Sensor s, int a) {}

    @Override public float[] tilt() {
        if (motionSensor == null) return null;
        if (!haveSample) { tiltOut[0] = 0; tiltOut[1] = 0; return tiltOut; }
        tiltOut[0] = neutralPitch - rawPitch; // Top edge toward you climbs.
        tiltOut[1] = rawRoll;
        return tiltOut;
    }
    @Override public void recenterTilt() { needCenter = true; }
    @Override public boolean consumeShake() { if (!shaken) return false; shaken = false; return true; }

    // ---- Audio -----------------------------------------------------------------------------
    private void startAudio() {
        if (audioRun) return;
        audioRun = true;
        audioThread = new Thread(new Runnable() { @Override public void run() { audioLoop(); } }, "cw-audio");
        audioThread.setPriority(Thread.MAX_PRIORITY);
        audioThread.start();
    }
    private void stopAudio() {
        audioRun = false;
        if (audioThread != null) { try { audioThread.join(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } audioThread = null; }
    }
    private void audioLoop() {
        int min = AudioTrack.getMinBufferSize(Synth.RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        int bytes = Math.max(min, 2048 * 4);
        AudioTrack track;
        try {
            track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(Synth.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(bytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build();
            track.play();
        } catch (RuntimeException e) { return; } // No audio device: the game still plays.
        short[] buf = new short[1024] /* 512 frames, left and right */;
        while (audioRun) {
            app.synth.fill(buf, buf.length / 2);
            track.write(buf, 0, buf.length);
        }
        track.stop();
        track.release();
    }

    // ---- Saves and small services ----------------------------------------------------------
    private File saveFile() { return new File(getFilesDir(), "save.txt"); }

    @Override public String loadSave() {
        File f = saveFile();
        if (!f.exists()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] d = new byte[(int) f.length()];
            int n = in.read(d);
            return new String(d, 0, Math.max(0, n), StandardCharsets.UTF_8);
        } catch (IOException e) { return null; }
    }

    @Override public void writeSave(String text) {
        File tmp = new File(getFilesDir(), "save.tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) { out.write(text.getBytes(StandardCharsets.UTF_8)); }
        catch (IOException e) { return; }
        tmp.renameTo(saveFile()); // Rename so a crash mid-write cannot wipe progress.
    }

    @Override public void promptText(final String title, final String current, final Consumer<String> done) {
        final Activity self = this;
        runOnUiThread(new Runnable() { @Override public void run() {
            final EditText box = new EditText(self);
            box.setText(current);
            box.setSingleLine(true);
            box.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});
            box.setSelection(box.getText().length());
            new AlertDialog.Builder(self).setTitle(title).setView(box)
                .setPositiveButton("OK", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        final String s = box.getText().toString();
                        view.queueEvent(new Runnable() { @Override public void run() { done.accept(s); } });
                        hideSystemBars();
                    }
                })
                .setNegativeButton("Cancel", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) { hideSystemBars(); }
                })
                .show();
        } });
    }

    @Override public void vibrate(int ms) {
        if (vibrator != null && vibrator.hasVibrator()) {
            try { vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)); } catch (RuntimeException e) { /* Not worth stopping the game. */ }
        }
    }

    // ---- Updates ---------------------------------------------------------------------------
    @Override public Update update() { return update; }
    @Override public void checkForUpdate() { installer.check(); }
    @Override public void installUpdate() { installer.downloadAndInstall(); }
    @Override public String version() { return installer.installedVersion(); }

    @Override public void openUrl(final String url) {
        runOnUiThread(new Runnable() { @Override public void run() {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (ActivityNotFoundException e) { /* No browser. */ }
        } });
    }

    // ---- Wi-Fi Direct passthrough ----------------------------------------------------------
    @Override public void p2pStartHost() { wifi.startHost(); }
    @Override public void p2pStartScan() { wifi.startScan(); }
    @Override public List<Peer> p2pPeers() { return wifi.peers(); }
    @Override public void p2pConnect(String address) { wifi.connect(address); }
    @Override public InetAddress p2pOwnerAddress() { return wifi.ownerAddress(); }
    @Override public String p2pStatus() { return wifi.status(); }
    @Override public void p2pStop() { wifi.stop(); }

    @Override public void requestP2pPermission() {
        // From Android 12 on, a request for precise location is ignored unless it also asks for approximate.
        final String perm = WifiDirect.neededPermission();
        if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) {
            runOnUiThread(new Runnable() { @Override public void run() { requestPermissions(new String[]{perm, Manifest.permission.ACCESS_COARSE_LOCATION}, 7); } });
        }
    }
}
