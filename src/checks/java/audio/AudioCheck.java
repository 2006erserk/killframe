package audio;

import app.GameLoop;
import config.FeedbackConfig;
import config.Profile;
import model.entities.enemies.ShooterEnemy;
import model.game.Game;
import model.utils.Vector2D;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.prefs.Preferences;

public final class AudioCheck {
    private final ByteArrayOutputStream session = new ByteArrayOutputStream();
    private final Sound sound;

    private AudioCheck(FeedbackConfig config, Profile profile) {
        sound = new Sound(config.audio(), profile);
    }

    public static void run(FeedbackConfig config, Preferences prefs) throws Exception {
        Profile profile = new Profile(config, prefs);
        AudioCheck test = new AudioCheck(config, profile);
        for (Cue cue : Cue.values()) {
            test.sound.reset();
            test.sound.play(cue);
            assert test.peak() > 0;
        }
        profile.mute(true);
        test.sound.refresh();
        test.sound.play(Cue.PARRY);
        assert test.peak() == 0;
        profile.mute(false);
        test.sound.refresh();
        test.sound.accent(Cue.PERFECT, .058);
        test.sound.pause(true);
        assert test.peak() == 0;
        test.sound.pause(false);
        assert test.peak() == 0 && test.peak() > 0;
        test.sound.accent(Cue.SENDER,.04);
        test.sound.resetRun();
        assert test.peak() == 0 && test.peak() == 0;
        test.sound.accent(Cue.SENDER,.09);
        test.sound.play(Cue.SHOT);
        assert test.peak() > 0;
        test.sound.reset();
        for (Cue cue : Cue.values()) test.sound.play(cue);
        assert test.peak() <= 26800;
        test.sound.reset();
        test.sound.play(Cue.PARRY);
        assert test.peak() > 0;
        test.sound.reset();
        test.slowMotion(config, profile);
        test.sound.reset();
        test.cues(550, Cue.SELECT);
        test.cues(230, Cue.SHOT);
        test.cues(540, Cue.SLOW_IN);
        test.cues(35, Cue.DASH);
        test.cues(56, Cue.HIT, Cue.KILL);
        test.cues(95, Cue.PARRY);
        test.cues(230, Cue.SLOW_OUT);
        test.sound.play(Cue.COMBO, 2);
        test.cues(765, Cue.REFLECT, Cue.KILL, Cue.PERFECT);
        test.cues(580, Cue.SHOT);
        test.cues(60, Cue.DASH);
        test.cues(620, Cue.LAND);
        test.cues(380, Cue.READY);
        test.cues(120, Cue.DASH, Cue.HIT, Cue.KILL);
        test.cues(750, Cue.CLEAR);
        test.cues(390, Cue.SHOT);
        test.cues(850, Cue.DEATH);
        Files.createDirectories(Path.of("build/checks"));
        Files.write(Path.of("build/checks/mix.pcm"), test.session.toByteArray());
    }

    private void slowMotion(FeedbackConfig config, Profile profile) throws java.io.IOException {
        System.out.printf("Slow audio in/out: %d / %d samples (WAV %b / %b)%n",
                Cue.SLOW_IN.samples.length, Cue.SLOW_OUT.samples.length, Cue.SLOW_IN.recorded, Cue.SLOW_OUT.recorded);
        sound.play(Cue.SLOW_IN);
        byte[] entry = samples(Cue.SLOW_IN.samples.length);
        assert level(entry) > 0 && peak() == 0;
        sound.play(Cue.SLOW_IN, 4);
        assert Arrays.equals(entry, samples(Cue.SLOW_IN.samples.length));
        sound.play(Cue.SLOW_OUT);
        byte[] exit = samples(Cue.SLOW_OUT.samples.length);
        assert level(exit) > 0 && peak() == 0;
        var game = new Game();
        var loop = new GameLoop(game, config, profile, sound);
        for (int ms : new int[]{60, 119, 120, 160, 200}) {
            game.startNewGame();
            // Keep unrelated enemy shots out of the silence measurement.
            var room = game.getCurrentSession().getCurrentRoom();
            room.getEnemies().clear();
            room.getPlayer().moveTo(new Vector2D(2, 2));
            room.getStaticEntities().clear();
            var guard = new ShooterEnemy(new Vector2D(8,8),.7,.7);
            guard.setShootingCooldownSeconds(10);
            room.getEnemies().add(guard);
            loop.slowButton(true);
            for (int i = 0; i < ms; i++) loop.advance(.001,0,0);
            int n = ms * Cue.RATE / 1000;
            assert Arrays.equals(samples(n), Arrays.copyOf(entry, 2*n));
            loop.slowButton(false);
            int fade = (int) (.025 * Cue.RATE);
            byte[] tail = samples(fade);
            assert level(tail) > 0;
            if (ms < 120) {
                for (int i = 0; i < 10; i++) {
                    loop.slowButton(true);
                    loop.slowButton(false);
                    loop.advance(.05,0,0);
                    assert peak() == 0 : "Sound during cooldown";
                }
            } else {
                int skip = (int) Math.round((.150 - .00075 * ms) * Cue.RATE);
                assert Arrays.equals(samples(4096), Arrays.copyOfRange(exit, 2*(skip+fade), 2*(skip+fade)+8192));
            }
        }
        // Energy runs out on the 13th simulation step, 108 ms into a 133 ms span.
        // Counting the entire last 30 Hz frame as held would play an extra low hit.
        game.startNewGame();
        game.getCurrentSession().getCurrentRoom().getPlayer().setStamina(13. / 120);
        for (int i = 0; i < 4; i++) loop.advance(1. / 30, 0, 0, true);
        assert !game.getCurrentSession().isSlowMotionRunning();
        samples((int) (.025 * Cue.RATE));
        assert peak() == 0 : "Short exhaustion played the exit hit";

        sound.reset();
        sound.play(Cue.SLOW_IN);
        sound.nextWave();
        assert peak() > 0;
        sound.play(Cue.PARRY);
        sound.stopSlow();
        assert peak() > 0;
        sound.reset();
        sound.play(Cue.SLOW_IN);
        profile.mute(true);
        sound.refresh();
        assert peak() == 0;
        profile.mute(false);
        sound.refresh();
        assert peak() == 0;
        sound.play(Cue.SLOW_IN);
        sound.play(Cue.DASH);
        sound.play(Cue.PARRY);
        byte[] busy = samples(Cue.RATE);
        assert level(busy) > 0 && level(busy) < 26800;
        Files.createDirectories(Path.of("build/checks"));
        Files.write(Path.of("build/checks/slow-parry.pcm"), busy);
    }

    private byte[] samples(int count) {
        byte[] pcm = new byte[2*count];
        sound.mix(pcm);
        return pcm;
    }

    private int peak() { return level(samples(2048)); }

    private static int level(byte[] buffer) {
        int peak = 0;
        for (int i = 0; i < buffer.length; i += 2) {
            peak = Math.max(peak, Math.abs((buffer[i] & 255) | buffer[i + 1] << 8));
        }
        return peak;
    }

    private void cues(int millis, Cue... cues) {
        for (Cue cue : cues) sound.play(cue);
        byte[] pcm = new byte[2 * (millis * Cue.RATE / 1000)];
        sound.mix(pcm);
        session.writeBytes(pcm);
    }
}
