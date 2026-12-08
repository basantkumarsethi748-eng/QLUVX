package com.example.qluvx.util;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight Android PCM audio synthesizer for Velvet Voice Party soundboard effects
 * (Vibe, Pulse, Cheer, Hype). Plays crisp harmonic chimes without external audio files.
 */
public final class SoundboardSynth {

    private static final int SAMPLE_RATE = 22050;
    private static final ExecutorService AUDIO_EXECUTOR = Executors.newSingleThreadExecutor();

    private SoundboardSynth() {
    }

    public static void playVibe() {
        playChord(new double[]{392.0, 493.88, 587.33}, 360);
    }

    public static void playPulse() {
        playSweep(180.0, 520.0, 260);
    }

    public static void playCheer() {
        playArpeggio(new double[]{523.25, 659.25, 783.99, 1046.5}, 85);
    }

    public static void playHype() {
        playArpeggio(new double[]{440.0, 554.37, 659.25, 880.0}, 70);
    }

    private static void playChord(double[] freqs, int durationMs) {
        AUDIO_EXECUTOR.execute(() -> {
            int numSamples = (SAMPLE_RATE * durationMs) / 1000;
            short[] buffer = new short[numSamples];
            for (int i = 0; i < numSamples; i++) {
                double t = i / (double) SAMPLE_RATE;
                double env = Math.sin(Math.PI * i / numSamples);
                double sum = 0.0;
                for (double f : freqs) {
                    sum += Math.sin(2.0 * Math.PI * f * t);
                }
                buffer[i] = (short) ((sum / freqs.length) * env * 14000);
            }
            emitPcm(buffer);
        });
    }

    private static void playSweep(double startHz, double endHz, int durationMs) {
        AUDIO_EXECUTOR.execute(() -> {
            int numSamples = (SAMPLE_RATE * durationMs) / 1000;
            short[] buffer = new short[numSamples];
            double phase = 0.0;
            for (int i = 0; i < numSamples; i++) {
                double progress = i / (double) numSamples;
                double freq = startHz + (endHz - startHz) * progress;
                phase += (2.0 * Math.PI * freq) / SAMPLE_RATE;
                double env = Math.sin(Math.PI * progress);
                buffer[i] = (short) (Math.sin(phase) * env * 16000);
            }
            emitPcm(buffer);
        });
    }

    private static void playArpeggio(double[] notes, int stepMs) {
        AUDIO_EXECUTOR.execute(() -> {
            int stepSamples = (SAMPLE_RATE * stepMs) / 1000;
            short[] buffer = new short[stepSamples * notes.length];
            for (int n = 0; n < notes.length; n++) {
                double freq = notes[n];
                for (int i = 0; i < stepSamples; i++) {
                    double t = i / (double) SAMPLE_RATE;
                    double env = Math.sin(Math.PI * i / stepSamples);
                    buffer[n * stepSamples + i] = (short) (Math.sin(2.0 * Math.PI * freq * t) * env * 15000);
                }
            }
            emitPcm(buffer);
        });
    }

    private static void emitPcm(short[] samples) {
        AudioTrack track = null;
        try {
            int minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
            );
            int bufBytes = Math.max(minBuf, samples.length * 2);
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(bufBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            track.write(samples, 0, samples.length);
            track.play();
            Thread.sleep((samples.length * 1000L) / SAMPLE_RATE + 40);
        } catch (Exception ignored) {
        } finally {
            if (track != null) {
                try {
                    track.stop();
                    track.release();
                } catch (Exception ignored) {
                }
            }
        }
    }
}
