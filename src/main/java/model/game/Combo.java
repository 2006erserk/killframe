package model.game;

import config.GameConfig;

/** The timed streak and the one-dash room challenge have independent lifetimes. */
public final class Combo {
    private final GameConfig config;
    private double remaining;
    private int streak;
    private int dash;
    private boolean singleDash = true;
    private boolean killed;

    Combo(GameConfig config) {
        this.config = config;
    }

    void resetRoom() {
        streak = dash = 0;
        remaining = 0;
        singleDash = true;
        killed = false;
    }

    void startDash() {
        dash++;
    }

    void advance(double seconds) {
        remaining = Math.max(0, remaining - seconds);
        if (remaining == 0) streak = 0;
    }

    int kill(double basePoints, int sourceDash) {
        killed = true;
        singleDash &= sourceDash == 1;
        remaining = config.getComboWindowSeconds();
        streak++;
        return (int) Math.round(basePoints * multiplier());
    }

    boolean perfect() { return dash == 1 && singleDash && killed; }
    int dashId() { return dash; }
    public int streak() { return streak; }
    public double fraction() { return remaining / config.getComboWindowSeconds(); }
    public int multiplier() {
        return Math.min(config.getComboMaxMultiplier(), 1 + Math.max(0, streak - 1) * config.getComboStep());
    }
}
