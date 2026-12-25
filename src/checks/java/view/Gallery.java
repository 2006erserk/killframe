package view;

import audio.Sound;
import config.FeedbackConfig;
import config.Profile;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import java.util.prefs.Preferences;

import static view.Rehearsal.Take;

/** Interactive deterministic animator. Stepping advances the actual loop by one 120 Hz tick. */
public class Gallery {
    public static void main(String[] args) { Application.launch(Window.class,args); }

    public static final class Window extends Application {
        private final FeedbackConfig config = FeedbackConfig.load();
        private final Profile profile = new Profile(config, Preferences.userRoot().node("gallery"));
        private final Sound sound = new Sound(config.audio(), profile);
        private final GameRenderer renderer = new GameRenderer(profile);
        private final Canvas canvas = new Canvas(760,760);
        private final Take[] takes = Take.values();
        private int index;
        private Rehearsal run;
        private boolean slow, paused;
        private double accumulator;
        private Stage stage;

        private void restart() {
            run = new Rehearsal(takes[index], config, profile, sound);
            accumulator = 0;
            paused = false;
            title();
        }

        private void title() {
            stage.setTitle("Killframe  " + (index+1) + "/" + takes.length + "  " + takes[index]
                    + (paused ? "  || " + run.tick : slow ? "  0.25×" : "  1×")
                    + "    ← →   R повтор   S скорость   Пробел пауза   . шаг   M звук");
        }

        @Override public void start(Stage window) throws Exception {
            stage = window;
            if (getParameters().getRaw().contains("check")) {
                GalleryCheck.run(config, profile, sound, renderer);
                Platform.exit();
                return;
            }
            if (!getParameters().getRaw().isEmpty())
                index = Take.valueOf(getParameters().getRaw().getFirst().toUpperCase(java.util.Locale.ROOT)).ordinal();
            var root = new StackPane(canvas);
            canvas.widthProperty().bind(root.widthProperty());
            canvas.heightProperty().bind(root.heightProperty());
            Scene scene = new Scene(root,760,760);
            scene.setOnKeyPressed(e -> {
                switch (e.getCode()) {
                    case ESCAPE -> window.close();
                    case LEFT, RIGHT -> {
                        index = Math.floorMod(index + (e.getCode() == javafx.scene.input.KeyCode.LEFT ? -1 : 1), takes.length);
                        restart();
                    }
                    case R, ENTER -> restart();
                    case S -> slow = !slow;
                    case SPACE -> paused = !paused;
                    case PERIOD, N -> {
                        if (run.finished()) restart();
                        paused = true;
                        run.step();
                    }
                    case M -> { profile.mute(!profile.muted()); sound.refresh(); }
                    default -> { return; }
                }
                sound.pause(paused);
                title();
            });
            sound.start();
            restart();
            window.setScene(scene);
            window.show();
            new AnimationTimer() {
                long last;
                @Override public void handle(long now) {
                    if (!paused && last != 0) {
                        accumulator += Math.min(.1,(now-last)*1e-9) * (slow ? 30 : 120);
                        while (accumulator >= 1) {
                            if (run.finished()) { restart(); break; }
                            run.step();
                            accumulator--;
                        }
                    }
                    last = now;
                    run.render(renderer,canvas);
                }
            }.start();
        }

        @Override public void stop() { sound.close(); }
    }
}
