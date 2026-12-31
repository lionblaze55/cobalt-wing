package io.github.lionblaze55.cobaltwing.android;

import android.app.Activity;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import io.github.lionblaze55.cobaltwing.game.Tilt;

/** Listens to the phone's motion sensors and hands Tilt which way is up, and any shaking. */
final class MotionSensor implements SensorEventListener {
    /** What the readings turn into. How tilting steers is all in there. */
    final Tilt tilt = new Tilt();

    private final Activity activity;
    private final SensorManager sensors;
    /** The sensor for steering, or null if the phone has none that will do. */
    private Sensor motionSensor;
    /** True if it tells how the phone is turned, false if it only feels which way is down. */
    private final boolean rotationVector;

    private final Sensor shakeSensor;
    private final float[] matrix = new float[9];
    /** When the motion sensor last spoke. */
    private volatile long felt;
    /** Whether the game is in front, and whether it needs the sensors now. They only run when both are true. */
    private volatile boolean awake, needed;

    MotionSensor(Activity activity) {
        this.activity = activity;
        sensors = (SensorManager) activity.getSystemService(Context.SENSOR_SERVICE);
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
    }

    void resume() {
        awake = true;
        listen();
    }

    void pause() {
        awake = false;
        listen();
    }

    /** See Platform.feelMotion. */
    void need(boolean on) {
        needed = on;
        listen();
    }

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
        tilt.feed(ux, uy, uz, activity.getWindowManager().getDefaultDisplay().getRotation(), e.timestamp);
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) {}

    /** The tilt now, as in Platform.tilt. Runs on the game's thread. */
    float[] read() {
        if (motionSensor == null) {
            return null;
        }
        // Some phones let the motion sensor fall silent. Starting it again brings the steering back.
        if (awake && needed && System.nanoTime() - felt > 400000000L) {
            felt = System.nanoTime();
            activity.runOnUiThread(this::listen);
        }
        return tilt.read();
    }

    /** Starts the sensors, once more if they already ran, or stops them while the game has no use for them. */
    private void listen() {
        if (motionSensor == null) {
            return;
        }
        sensors.unregisterListener(this);
        if (!awake || !needed) {
            tilt.rest();
            return;
        }
        felt = System.nanoTime();
        sensors.registerListener(this, motionSensor, 10000); // 100 times a second
        if (shakeSensor != null && shakeSensor != motionSensor) {
            sensors.registerListener(this, shakeSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }
}
