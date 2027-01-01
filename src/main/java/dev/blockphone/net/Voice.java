package dev.blockphone.net;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import java.util.function.Consumer;

/** Microphone and speaker for one call. The microphone is only open while this exists. */
final class Voice {
    private static final AudioFormat FORMAT = new AudioFormat(16000, 16, 1, true, false);
    private static final int SAMPLES = 640; // 40 ms

    private volatile boolean running = true;
    volatile boolean muted;
    private SourceDataLine speaker;

    Voice(Consumer<byte[]> send, Runnable noMicrophone) {
        try {
            speaker = AudioSystem.getSourceDataLine(FORMAT);
            speaker.open(FORMAT, SAMPLES * 2 * 6);
            speaker.start();
        } catch (Exception e) {
            speaker = null;
        }
        Thread thread = new Thread(() -> {
            try (TargetDataLine mic = AudioSystem.getTargetDataLine(FORMAT)) {
                mic.open(FORMAT, SAMPLES * 2 * 4);
                mic.start();
                byte[] raw = new byte[SAMPLES * 2];
                int quiet = 100;
                while (running) {
                    int read = mic.read(raw, 0, raw.length);
                    byte[] packed = new byte[read / 2];
                    int peak = 0;
                    for (int i = 0; i < packed.length; i++) {
                        short sample = (short) (raw[2 * i] & 255 | raw[2 * i + 1] << 8);
                        peak = Math.max(peak, Math.abs(sample));
                        packed[i] = encode(sample);
                    }
                    quiet = peak < 500 ? quiet + 1 : 0;
                    // Silence is not sent, which saves the relay's free allowance.
                    if (running && !muted && quiet < 15) send.accept(packed);
                }
            } catch (Exception e) {
                if (running) noMicrophone.run();
            }
        }, "Block Phone microphone");
        thread.setDaemon(true);
        thread.start();
    }

    void play(byte[] data, int offset) {
        SourceDataLine line = speaker;
        if (line == null) return;
        byte[] pcm = new byte[(data.length - offset) * 2];
        for (int i = offset; i < data.length; i++) {
            short sample = decode(data[i]);
            pcm[(i - offset) * 2] = (byte) sample;
            pcm[(i - offset) * 2 + 1] = (byte) (sample >> 8);
        }
        // Drop sound rather than fall further behind.
        if (line.available() >= pcm.length) line.write(pcm, 0, pcm.length);
    }

    void stop() {
        running = false;
        if (speaker != null) speaker.close();
        speaker = null;
    }

    /** Mu-law: one byte per sample instead of two. */
    private static byte encode(short sample) {
        int sign = sample < 0 ? 0x80 : 0;
        int magnitude = Math.min(Math.abs((int) sample), 32635) + 132;
        int exponent = 31 - Integer.numberOfLeadingZeros(magnitude) - 7;
        int mantissa = magnitude >> (exponent + 3) & 15;
        return (byte) ~(sign | exponent << 4 | mantissa);
    }

    private static short decode(byte packed) {
        int value = ~packed & 255;
        int magnitude = (((value & 15) << 3) + 132 << (value >> 4 & 7)) - 132;
        return (short) ((value & 0x80) != 0 ? -magnitude : magnitude);
    }
}
