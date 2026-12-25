package app;

import audio.Sound;
import config.FeedbackConfig;
import config.Profile;
import input.InputHandler;
import java.util.prefs.Preferences;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Screen;
import model.game.Game;
import view.GameRenderer;

public class GameApplication extends Application {

    private final Game game = new Game();
    private final FeedbackConfig config = FeedbackConfig.load();
    private final Profile profile = new Profile(config, Preferences.userRoot().node("killframe"));
    private final Sound sound = new Sound(config.audio(), profile);
    private final GameLoop loop = new GameLoop(game, config, profile, sound);
    private final GameRenderer gameRenderer = new GameRenderer(profile);
    private final InputHandler inputHandler = new InputHandler(game, gameRenderer, loop, profile, sound);

    private Canvas canvas;
    private long lastUpdateTimeNanos = -1L;

    @Override
    public void start(Stage stage) {
        Rectangle2D screenBounds = Screen.getPrimary().getVisualBounds();

        sound.start();
        double size = Math.min(screenBounds.getWidth(), screenBounds.getHeight()) / 1.1;

        double width = size;
        double height = size;

        canvas = new Canvas(width, height);

        StackPane root = new StackPane(canvas);
        root.setFocusTraversable(true);

        canvas.widthProperty().bind(root.widthProperty());
        canvas.heightProperty().bind(root.heightProperty());

        Scene scene = new Scene(root, width, height);

        inputHandler.attachTo(scene, root, canvas, stage);

        stage.setTitle("Killframe 0.2");
        stage.setScene(scene);
        stage.setResizable(true);
        stage.show();

        stage.setX(screenBounds.getMinX() + (screenBounds.getWidth() - stage.getWidth()) / 2.0);
        stage.setY(screenBounds.getMinY() + (screenBounds.getHeight() - stage.getHeight()) / 2.0);

        javafx.application.Platform.runLater(root::requestFocus);

        AnimationTimer timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastUpdateTimeNanos < 0L) {
                    lastUpdateTimeNanos = now;
                    GameApplication.this.render();
                    return;
                }

                double deltaTimeSeconds = (now - lastUpdateTimeNanos) / 1_000_000_000.0;
                lastUpdateTimeNanos = now;

                GameApplication.this.update(deltaTimeSeconds);
                GameApplication.this.render();
            }
        };

        timer.start();
    }

    private void update(double deltaTimeSeconds) {
        inputHandler.update(deltaTimeSeconds, canvas);
    }

    private void render() {
        GraphicsContext graphicsContext = canvas.getGraphicsContext2D();
        gameRenderer.render(graphicsContext, canvas, game, loop.feedback());
    }

    @Override public void stop() {
        sound.close();
    }
}