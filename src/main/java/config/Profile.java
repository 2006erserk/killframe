package config;

import java.util.prefs.Preferences;

public final class Profile {
    private final Preferences preferences;
    private int best;
    private double volume;
    private double shake;
    private boolean muted;
    private boolean flashes;
    private boolean closeUps;

    public Profile(FeedbackConfig defaults, Preferences preferences) {
        this.preferences = preferences;
        best = preferences.getInt("best", 0);
        volume = preferences.getDouble("volume", defaults.audio().volume());
        shake = preferences.getDouble("shake", defaults.camera().strength());
        muted = preferences.getBoolean("muted", false);
        flashes = preferences.getBoolean("flashes", true);
        closeUps = preferences.getBoolean("closeUps", true);
    }

    public int best() { return best; }
    public double volume() { return volume; }
    public double shake() { return shake; }
    public boolean muted() { return muted; }
    public boolean flashes() { return flashes; }
    public boolean closeUps() { return closeUps; }
    public void toggleCloseUps() {
        closeUps = !closeUps;
        preferences.putBoolean("closeUps", closeUps);
    }

    public void record(int score) {
        if (score > best) {
            best = score;
            preferences.putInt("best", best);
        }
    }

    public void volume(double value) {
        volume = Math.clamp(Math.round(value * 100) / 100.0, 0, 1);
        preferences.putDouble("volume", volume);
        mute(false);
    }

    public void mute(boolean value) {
        muted = value;
        preferences.putBoolean("muted", muted);
    }

    public void shake(double value) {
        shake = Math.clamp(Math.round(value * 100) / 100.0, 0, 1);
        preferences.putDouble("shake", shake);
    }

    public void toggleFlashes() {
        flashes = !flashes;
        preferences.putBoolean("flashes", flashes);
    }
}
