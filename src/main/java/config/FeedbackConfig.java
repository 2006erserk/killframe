package config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;

public record FeedbackConfig(Impact kill, Impact parry, Impact reflect,
                             Impact doubleKill, Impact tripleKill, Impact perfect, Impact death,
                             Camera camera, Particles particles, Motion motion, Timing timing, Audio audio,
                             Cuts cuts, Palette palette) {
    public record Impact(double stop, double trauma, int pieces, double width) {}
    public record Camera(double strength, double decay, double offset, double frequency) {}
    public record Particles(int limit, double life, double speed, double drag, double size, double spin) {}
    public record Motion(double windup, double slowEffects) {}
    public record Timing(double flash, double banner, double deathScene, double stopBudget) {}
    public record Cuts(double interval, double danger, double lastChance, double lastCooldown,
                       double sender, double overkill, double multi, double perfectCaption,
                       double stickerHold, double drop, double split,
                       double local, double parryRepeat, double bossBeat, int chips) {}
    public record Palette(String yellow, String red, String violet, String mint) {}
    public record Audio(double volume, double effects, double ui, double slowIn, double slowOut,
                        int voices, double variation,
                        double streakPitch, double pitchLimit) {}

    public FeedbackConfig {
        if (cuts.interval < 0 || cuts.danger <= 0 || cuts.lastCooldown < 0 || cuts.lastChance <= 0
                || cuts.sender <= 0 || cuts.overkill <= 0 || cuts.multi <= 0 || cuts.perfectCaption < 0
                || cuts.stickerHold < 0 || cuts.drop <= 0 || cuts.local <= 0
                || cuts.split <= 0 || cuts.split >= 1 || cuts.parryRepeat < 0 || cuts.bossBeat <= 0
                || cuts.chips < 0 || perfect.stop <= 0 || death.stop <= 0) {
            throw new IllegalArgumentException("Invalid cut timing or fragment count");
        }
        if (motion.windup <= 0 || motion.slowEffects <= 0 || camera.decay <= 0 || camera.frequency <= 0
                || timing.flash <= 0 || timing.banner <= 0 || timing.deathScene <= 0 || timing.stopBudget < 0
                || audio.slowIn < 0 || audio.slowOut < 0 || audio.variation < 0 || audio.variation >= 1
                || audio.pitchLimit <= 0 || audio.streakPitch < 0) {
            throw new IllegalArgumentException("Invalid motion, camera, timing or audio settings");
        }
    }

    public static FeedbackConfig load() {
        try (var in = FeedbackConfig.class.getResourceAsStream("/config/feedback.json")) {
            return new ObjectMapper().enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
                    .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES)
                    .readValue(in, FeedbackConfig.class);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read feedback.json", e);
        }
    }
}
