package com.example.qluvx.util;

import android.annotation.SuppressLint;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Real-time Android microphone RMS audio level analyser.
 * Samples live microphone PCM frames (when RECORD_AUDIO is granted and unmuted)
 * to drive the pulsing rose speaking ring around the active speaker's Voice Party seat.
 */
public class MicLevelAnalyser {

    public interface Listener {
        void onAudioLevel(float normalizedLevel, boolean isSpeaking);
    }

    private static final int SAMPLE_RATE = 16000;
    private static final float SPEAKING_THRESHOLD = 0.08f;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean muted = new AtomicBoolean(false);
    private Thread captureThread;

    @SuppressLint("MissingPermission")
    public void start(@NonNull Listener listener) {
        if (running.getAndSet(true)) return;

        captureThread = new Thread(() -> {
            AudioRecord recorder = null;
            try {
                int minBuf = AudioRecord.getMinBufferSize(
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                );
                if (minBuf <= 0) {
                    minBuf = 2048;
                }
                recorder = new AudioRecord(
                        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf * 2
                );
                if (recorder.getState() != AudioRecord.STATE_INITIALIZED) {
                    running.set(false);
                    return;
                }

                short[] buffer = new short[minBuf / 2];
                recorder.startRecording();

                while (running.get()) {
                    int read = recorder.read(buffer, 0, buffer.length);
                    if (read > 0) {
                        if (muted.get()) {
                            postLevel(listener, 0f, false);
                        } else {
                            double sumSq = 0.0;
                            for (int i = 0; i < read; i++) {
                                double norm = buffer[i] / 32768.0;
                                sumSq += norm * norm;
                            }
                            double rms = Math.sqrt(sumSq / read);
                            // Boost sensitivity slightly for natural conversation volume
                            float level = (float) Math.min(1.0, rms * 5.5);
                            boolean speaking = level >= SPEAKING_THRESHOLD;
                            postLevel(listener, level, speaking);
                        }
                    }
                    try {
                        Thread.sleep(75);
                    } catch (InterruptedException ignored) {
                        break;
                    }
                }
            } catch (Exception ignored) {
                // Gracefully degrade if emulator/device audio capture is unavailable
            } finally {
                if (recorder != null) {
                    try {
                        recorder.stop();
                    } catch (Exception ignored) {
                    }
                    try {
                        recorder.release();
                    } catch (Exception ignored) {
                    }
                }
                postLevel(listener, 0f, false);
            }
        }, "VelvetMicAnalyser");
        captureThread.start();
    }

    public void setMuted(boolean isMuted) {
        muted.set(isMuted);
    }

    public void stop() {
        running.set(false);
        if (captureThread != null) {
            captureThread.interrupt();
            captureThread = null;
        }
    }

    private void postLevel(@NonNull Listener listener, float level, boolean speaking) {
        mainHandler.post(() -> listener.onAudioLevel(level, speaking));
    }
}
