package app;

import audio.Sound;
import config.FeedbackConfig;
import config.Profile;
import model.game.Game;
import model.game.GameSession;
import model.game.GameState;
import view.Feedback;

public final class GameLoop {
    private final Game game;
    private final FeedbackConfig config;
    private final Profile profile;
    private final Sound sound;
    private GameSession session;
    private Feedback feedback;
    private GameState state;
    private boolean slowDown;

    public GameLoop(Game game, FeedbackConfig config, Profile profile, Sound sound) {
        this.game = game;
        this.config = config;
        this.profile = profile;
        this.sound = sound;
    }

    public Feedback feedback() { return feedback; }

    /** Also called between pulses so a quick pause/resume or restart cannot leak a held button. */
    public void syncState() {
        if (state == game.getState() && session == game.getCurrentSession()) return;
        state = game.getState();
        if (session != game.getCurrentSession()) {
            slowDown = false;
            if (feedback != null) feedback.cancelSlowMotion();
            session = game.getCurrentSession();
            sound.resetRun();
            feedback = session == null ? null : new Feedback(session, config, profile, sound);
        }
        boolean paused = state == GameState.PAUSED || state == GameState.HELP;
        sound.pause(paused);
        if (state != GameState.PLAYING) slowDown = false;
        if (paused && feedback != null) {
            feedback.cancelSlowMotion();
            feedback.resolveStep();
        }
    }

    public void slowButton(boolean down) {
        syncState();
        if (slowDown == down) return;
        slowDown = down;
        // Consume a press during hitstop, but always honour release, even between two ticks.
        if (state != GameState.PLAYING || (down && feedback.frozen())) return;
        session.setSlowMotionActive(down);
        feedback.resolveStep();
    }

    // Sampled controls used by the gallery and deterministic replays.
    public void advance(double realSeconds, double moveX, double moveY, boolean slow) {
        slowButton(slow);
        advance(realSeconds, moveX, moveY);
    }

    public void advance(double realSeconds, double moveX, double moveY) {
        syncState();
        if (session == null || state == GameState.PAUSED || state == GameState.HELP) return;

        double available = feedback.advanceReal(realSeconds);
        if (game.getState() == GameState.GAME_OVER) {
            if (feedback.showingDeath()) feedback.advanceScene(available);
            return;
        }
        // Never catch up through an impact or simulate a long desktop stall in one jump.
        double remaining = Math.min(available, .1);
        advanceWithoutSimulation(realSeconds - remaining);
        while (remaining > 1e-9 && !feedback.frozen() && game.getState() == GameState.PLAYING) {
            double step = Math.min(remaining, 1.0 / 120);
            feedback.advanceScene(step);
            game.update(moveX, moveY, step);
            feedback.resolveStep();
            remaining -= step;
        }
        advanceWithoutSimulation(remaining);
        syncState();
    }

    // Both clocks keep ticking through hitstop, but neither advances on pause.
    private void advanceWithoutSimulation(double seconds) {
        if (seconds <= 0) return;
        session.advanceSlowCooldown(seconds);
        feedback.advanceSlowWave(seconds);
    }
}
