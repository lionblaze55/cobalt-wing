package io.github.lionblaze55.cobaltwing.android;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import io.github.lionblaze55.cobaltwing.sound.Synth;

/** Plays what the synth mixes, on a thread of its own. */
final class SoundOutput {
    private final Synth synth;
    /** The thread that plays, or null. One that is no longer this one ends by itself. */
    private volatile Thread thread;

    SoundOutput(Synth synth) {
        this.synth = synth;
    }

    /** Starts playing. Nothing happens if it already is. */
    void start() {
        if (thread != null) {
            return;
        }
        thread = new Thread(this::loop, "cw-audio");
        thread.setPriority(Thread.MAX_PRIORITY);
        thread.start();
    }

    /** Stops playing, and waits a moment for the thread to end. */
    void stop() {
        Thread old = thread;
        thread = null;
        if (old != null) {
            try {
                old.join(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private boolean running() {
        return thread == Thread.currentThread();
    }

    private void loop() {
        while (running()) {
            play();
            // The output went away, as when headphones disconnect. Open it again instead of staying silent.
            if (running()) {
                try {
                    Thread.sleep(300);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    /** Plays until it is stopped or the output fails. */
    private void play() {
        int min =
                AudioTrack.getMinBufferSize(Synth.RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        int bytes = Math.max(min, 2048 * 4);
        AudioTrack track = null;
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
            if (track != null) {
                track.release();
            }
            return; // No audio device: the game still plays.
        }
        short[] buf = new short[1024]; // 512 frames, left and right
        while (running()) {
            synth.fill(buf, buf.length / 2);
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
}
