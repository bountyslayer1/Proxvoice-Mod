package dev.proxvoice.client;

import dev.proxvoice.Adpcm;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

/** Microphone and speakers, each on its own thread so the game never stutters. */
public final class Audio {
    public static final String[] EFFECTS = {"Normal", "Deep", "Chipmunk", "Robot"};
    private static final int N = Adpcm.SAMPLES;
    private static final AudioFormat MONO = new AudioFormat(16000, 16, 1, true, false);
    private static final AudioFormat STEREO = new AudioFormat(16000, 16, 2, true, false);

    public static volatile boolean talkHeld, openMic, muted, inWorld;
    public static volatile boolean talking, showIndicator = true;
    public static volatile int effect, pitchPercent = 100, micSensitivityPercent = 100, voiceVolumePercent = 100;
    public static volatile String error;

    public static final class Speaker {
        final ArrayDeque<short[]> frames = new ArrayDeque<>();
        final short[] echoLine = new short[2400]; // 150 ms
        int echoAt;
        float low;
        public volatile float gain = 1, pan, echo;
        public volatile boolean muffled;
    }

    public static final Map<UUID, Speaker> SPEAKERS = new ConcurrentHashMap<>();

    public static void receive(UUID id, byte[] data) {
        Speaker s = SPEAKERS.computeIfAbsent(id, k -> new Speaker());
        synchronized (s.frames) {
            s.frames.add(Adpcm.decode(data));
            while (s.frames.size() > 10) s.frames.poll();
        }
    }

    public static void start(Consumer<byte[]> send) {
        thread("proxvoice-mic", () -> record(send));
        thread("proxvoice-speakers", Audio::play);
    }

    private static void thread(String name, Runnable task) {
        Thread t = new Thread(task, name);
        t.setDaemon(true);
        t.start();
    }

    private static void record(Consumer<byte[]> send) {
        try (TargetDataLine mic = AudioSystem.getTargetDataLine(MONO)) {
            mic.open(MONO, N * 8);
            mic.start();
            byte[] raw = new byte[N * 2];
            short[] history = new short[2048];
            int written = 0, hangover = 0;
            double phase = 0, wave = 0;
            while (true) {
                if (mic.read(raw, 0, raw.length) < raw.length) continue;
                short[] pcm = new short[N];
                for (int i = 0; i < N; i++) pcm[i] = (short) ((raw[i * 2] & 255) | (raw[i * 2 + 1] << 8));

                float sensitivity = micSensitivityPercent / 100.0f;
                for (int i = 0; i < N; i++) pcm[i] = clip(pcm[i] * sensitivity);
                if (Adpcm.loudness(pcm) > 700) hangover = 20;
                else if (hangover > 0) hangover--;
                boolean shouldTalk = !muted && inWorld && (openMic ? hangover > 0 : talkHeld);
                talking = shouldTalk;

                int fx = effect;
                double ratio = pitchPercent / 100.0 * (fx == 1 ? 0.75 : fx == 2 ? 1.5 : 1);
                for (int i = 0; i < N; i++) {
                    history[written & 2047] = pcm[i];
                    if (Math.abs(ratio - 1) > 0.001) {
                        // pitch shift: two read heads that fade into each other
                        phase = (phase + (1 - ratio) / 800 + 1) % 1;
                        double a = tap(history, written, phase * 800);
                        double b = tap(history, written, ((phase + 0.5) % 1) * 800);
                        double fade = Math.sin(Math.PI * phase);
                        pcm[i] = clip(a * fade * fade + b * (1 - fade * fade));
                    }
                    if (fx == 3) {
                        wave += 2 * Math.PI * 70 / 16000;
                        pcm[i] = clip(pcm[i] * Math.sin(wave) * 1.6);
                    }
                    written++;
                }
                if (shouldTalk) send.accept(Adpcm.encode(pcm));
            }
        } catch (Exception e) {
            error = "No microphone: " + e.getMessage();
        }
    }

    private static double tap(short[] history, int written, double delay) {
        return history[(written - (int) delay - 1) & 2047];
    }

    private static void play() {
        try (SourceDataLine out = AudioSystem.getSourceDataLine(STEREO)) {
            out.open(STEREO, N * 4 * 4);
            out.start();
            float[] mix = new float[N * 2];
            byte[] raw = new byte[N * 4];
            short[] silence = new short[N];
            while (true) {
                java.util.Arrays.fill(mix, 0);
                for (Speaker s : SPEAKERS.values()) {
                    short[] frame;
                    synchronized (s.frames) { frame = s.frames.poll(); }
                    if (frame == null) frame = silence;
                    float volume = voiceVolumePercent / 100.0f;
                    float left = s.gain * volume * Math.min(1, 1 - s.pan);
                    float right = s.gain * volume * Math.min(1, 1 + s.pan);
                    for (int i = 0; i < N; i++) {
                        float x = frame[i];
                        s.low += (x - s.low) * (s.muffled ? 0.12f : 1f);
                        float y = s.low + s.echoLine[s.echoAt] * s.echo;
                        s.echoLine[s.echoAt] = clip(y);
                        s.echoAt = (s.echoAt + 1) % s.echoLine.length;
                        mix[i * 2] += y * left;
                        mix[i * 2 + 1] += y * right;
                    }
                }
                for (int i = 0; i < mix.length; i++) {
                    short v = clip(mix[i]);
                    raw[i * 2] = (byte) v;
                    raw[i * 2 + 1] = (byte) (v >> 8);
                }
                out.write(raw, 0, raw.length); // blocks, so this loop runs in real time
            }
        } catch (Exception e) {
            error = "No speakers: " + e.getMessage();
        }
    }

    private static short clip(double v) {
        return (short) Math.max(-32768, Math.min(32767, v));
    }
}
