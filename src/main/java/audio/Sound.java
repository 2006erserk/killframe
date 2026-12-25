package audio;

import config.FeedbackConfig;
import config.Profile;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

/** A single output line. Only the audio thread touches the blocking device API. */
public final class Sound implements AutoCloseable {
    private static final class Voice {
        Cue cue;
        double index;
        double rate;
        double gain;
        int delay;
    }

    // Two fixed-rate one-shots. Their attacks cannot steal a combat voice or be pitch-shifted.
    private static final class SlowVoice {
        private static final int RELEASE = (int) (.025 * Cue.RATE);
        private static final int ATTACK = (int) (.005 * Cue.RATE);
        private final float[] samples;
        private final double gain;
        private int index, fadeIn, fadeOut;

        SlowVoice(Cue cue, double gain) {
            samples = cue.samples;
            this.gain = gain;
            stop();
        }

        void start(double offset) {
            index = (int) Math.round(offset * Cue.RATE);
            fadeIn = index > 0 ? ATTACK : 0;
            fadeOut = 0;
        }

        void stop() { index = samples.length; }

        double next() {
            if (index >= samples.length) return 0;
            double value = samples[index++] * gain;
            if (fadeIn > 0) value *= 1 - (double) fadeIn-- / ATTACK;
            if (fadeOut > 0) {
                value *= (double) fadeOut-- / RELEASE;
                if (fadeOut == 0) stop();
            }
            return value;
        }
    }

    private final FeedbackConfig.Audio config;
    private final Profile profile;
    private final Voice[] voices;
    private final SlowVoice slowIn, slowOut;
    private volatile boolean running;
    private double master;
    private int duck;
    private Voice lead;
    private boolean paused;

    public Sound(FeedbackConfig.Audio config, Profile profile) {
        this.config = config;
        this.profile = profile;
        slowIn = new SlowVoice(Cue.SLOW_IN, config.effects() * config.slowIn());
        slowOut = new SlowVoice(Cue.SLOW_OUT, config.effects() * config.slowOut());
        voices = new Voice[Math.clamp(config.voices(), 1, 32)];
        Arrays.setAll(voices, i -> new Voice());
        refresh();
    }

    public void start() {
        running = true;
        Thread.ofPlatform().daemon().name("Killframe audio").start(this::output);
    }

    private void output() {
        var format = new AudioFormat(Cue.RATE, 16, 1, true, false);
        byte[] buffer = new byte[512];
        try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
            line.open(format, buffer.length * 4);
            line.start();
            while (running) {
                mix(buffer);
                line.write(buffer, 0, buffer.length);
            }
        } catch (LineUnavailableException | IllegalArgumentException | SecurityException e) {
            System.err.println("Sound unavailable: " + e.getMessage());
        }
    }

    public synchronized void refresh() {
        master = profile.muted() ? 0 : profile.volume() * profile.volume();
        if (master == 0) reset();
    }

    public synchronized void resetRun() {
        stopSlow();
        nextWave();
    }

    public synchronized void nextWave() {
        duck = 0;
        lead = null;
        paused = false;
        for (Voice v : voices) if (v.cue != Cue.SELECT) v.cue = null;
    }

    synchronized void reset() {
        stopSlow();
        duck = 0;
        lead = null;
        for (Voice v : voices) v.cue = null;
    }

    public void play(Cue cue) { play(cue, 1); }

    public synchronized void endSlow(boolean audible, double skip) {
        slowIn.fadeOut = SlowVoice.RELEASE;
        if (master > 0 && audible) slowOut.start(skip);
    }

    public synchronized void stopSlow() {
        slowIn.stop();
        slowOut.stop();
    }

    public synchronized void pause(boolean paused) { this.paused = paused; }

    // Sample-accurate gap before a cut. Shot warnings and menu actions stay audible.
    public synchronized void accent(Cue cue, double gap) {
        if (master == 0) return;
        if (lead != null && lead.delay > 0) lead.cue = null;
        lead = startVoice(cue, 1);
        lead.delay = (int) (Cue.RATE * gap);
        duck = lead.delay + Cue.RATE / 12;
    }

    public synchronized void play(Cue cue, int streak) {
        if (master == 0) return;
        if (cue == Cue.SLOW_IN) {
            slowOut.stop();
            slowIn.start(0);
            return;
        }
        if (cue == Cue.SLOW_OUT) {
            endSlow(true, 0);
            return;
        }
        for (Voice v : voices) if (v.cue == cue && v.index < Cue.RATE * .024) return;
        startVoice(cue, streak);
    }

    private Voice startVoice(Cue cue, int streak) {
        Voice target = voices[0];
        for (Voice v : voices) {
            if (v.cue == null || (target.cue != null
                    && v.index / v.cue.samples.length > target.index / target.cue.samples.length)) target = v;
        }
        var random = ThreadLocalRandom.current();
        target.cue = cue;
        target.index = 0;
        target.delay = 0;
        target.rate = Math.min(config.pitchLimit(), 1 + (streak - 1) * config.streakPitch())
                * (1 + config.variation() * random.nextDouble(-1, 1));
        double bus = cue == Cue.HOVER || cue == Cue.SELECT ? config.ui() : config.effects();
        target.gain = bus * random.nextDouble(.91, 1.05);
        return target;
    }

    synchronized void mix(byte[] pcm) {
        for (int i = 0; i < pcm.length; i += 2) {
            double sample = paused ? 0 : slowIn.next() + slowOut.next();
            for (Voice v : voices) {
                if (v.cue == null) continue;
                boolean ui = v.cue == Cue.HOVER || v.cue == Cue.SELECT;
                if (paused && !ui) continue;
                if (v.delay > 0) { v.delay--; continue; }
                float[] data = v.cue.samples;
                int j = (int) v.index;
                double gain = v.gain;
                if (duck > 0 && !ui && v != lead && v.cue != Cue.SHOT)
                    gain *= 1 - .92 * Math.min(1, duck / (Cue.RATE * .044));
                sample += gain * (data[j] + (v.index - j) * (data[j + 1] - data[j]));
                v.index += v.rate;
                if (v.index >= data.length - 1) v.cue = null;
            }
            if (!paused && duck > 0) duck--;
            int value = (int) (26800 * Math.tanh(sample * master));
            pcm[i] = (byte) value;
            pcm[i + 1] = (byte) (value >> 8);
        }
    }

    @Override public void close() { running = false; }
}
