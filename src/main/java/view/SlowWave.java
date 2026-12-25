package view;

import audio.Cue;
import audio.Sound;

/** A reversible presentation clock. The model alone changes the speed of the world. */
final class SlowWave {
    private static final double EXPAND = .200, COLLAPSE = .150, MIN_EXIT_SOUND = .120;
    private final Sound sound;
    private double held, coverage;
    private boolean active;

    SlowWave(Sound sound) {
        this.sound = sound;
    }

    void change(boolean running) {
        if (active == running) return;
        active = running;
        if (running) {
            held = 0;
            sound.play(Cue.SLOW_IN);
        } else {
            // The low hit is 150 ms into the recording. Land it when the last blue pixel goes.
            sound.endSlow(held + 1e-9 >= MIN_EXIT_SOUND, COLLAPSE * (1 - coverage));
        }
    }

    void advance(double dt) {
        if (active) {
            held += dt;
            coverage = held + 1e-9 >= EXPAND ? 1 : held / EXPAND;
        } else if (coverage > 0) {
            coverage = coverage <= dt / COLLAPSE + 1e-9 ? 0 : coverage - dt / COLLAPSE;
        }
    }

    double coverage() { return coverage; }

    void cancel() {
        active = false;
        held = coverage = 0;
        sound.stopSlow();
    }
}
