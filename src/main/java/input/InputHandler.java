package input;

import app.GameLoop;
import audio.Cue;
import audio.Sound;
import config.Profile;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import model.game.Game;
import model.game.GameState;
import view.Button;
import view.GameRenderer;
import view.ScreenRenderer;

import java.util.EnumSet;

public final class InputHandler {
    private final Game game;
    private final GameRenderer renderer;
    private final ScreenRenderer screens;
    private final GameLoop loop;
    private final Profile profile;
    private final Sound sound;
    private final EnumSet<KeyCode> held = EnumSet.noneOf(KeyCode.class);
    private double mouseX, mouseY;

    public InputHandler(Game game, GameRenderer renderer, GameLoop loop, Profile profile, Sound sound) {
        this.game = game;
        this.renderer = renderer;
        this.screens = renderer.screens();
        this.loop = loop;
        this.profile = profile;
        this.sound = sound;
    }

    public void attachTo(Scene scene, StackPane root, Canvas canvas, Stage stage) {
        scene.setOnKeyPressed(e -> {
            if (held.add(e.getCode())) press(e.getCode(), stage);
        });
        scene.setOnKeyReleased(e -> held.remove(e.getCode()));
        scene.setOnMouseMoved(e -> pointer(e, canvas));
        scene.setOnMouseDragged(e -> pointer(e, canvas));
        scene.setOnMousePressed(e -> {
            pointer(e, canvas);
            if (game.getState() == GameState.PLAYING) {
                if (e.getButton() == MouseButton.SECONDARY) loop.slowButton(true);
                if (e.getButton() == MouseButton.PRIMARY) {
                    game.dashAttack(renderer.aim(canvas, game, mouseX, mouseY));
                }
            } else if (e.getButton() == MouseButton.PRIMARY && !dying()) {
                Button b = screens.getButtonAt(canvas, game.getState(), mouseX, mouseY);
                if (b == null) return;
                double size = Math.min(canvas.getWidth(), canvas.getHeight());
                double x = (mouseX - (canvas.getWidth() - size) / 2) / size;
                int change = x < .60 ? -1 : x > .74 ? 1 : 0;
                activate(b, change, stage);
            }
        });
        scene.setOnMouseReleased(e -> {
            if (e.getButton() == MouseButton.SECONDARY) loop.slowButton(false);
        });
        stage.focusedProperty().addListener((o, old, focused) -> {
            if (!focused) focusLost();
        });
        root.setOnMouseClicked(e -> root.requestFocus());
    }

    private void focusLost() {
        held.clear();
        game.pause();
        loop.syncState();
    }

    private boolean dying() {
        return game.getState() == GameState.GAME_OVER && loop.feedback() != null && loop.feedback().showingDeath();
    }

    private void pointer(MouseEvent e, Canvas canvas) {
        mouseX = e.getX();
        mouseY = e.getY();
        if (game.getState() == GameState.PLAYING || dying()) return;
        Button b = screens.getButtonAt(canvas, game.getState(), mouseX, mouseY);
        if (b != null && b != screens.focused(game.getState())) {
            screens.focus(game.getState(), b);
            sound.play(Cue.HOVER);
        }
    }

    private void press(KeyCode key, Stage stage) {
        GameState state = game.getState();
        if (key == KeyCode.M) {
            profile.mute(!profile.muted());
            sound.refresh();
            sound.play(Cue.SELECT);
        } else if (key == KeyCode.R && game.hasActiveSession() && state != GameState.HELP) {
            game.startNewGame();
            loop.syncState();
        } else if (key == KeyCode.ESCAPE) {
            switch (state) {
                case PLAYING -> game.pause();
                case PAUSED -> game.resume();
                case HELP -> game.closeHelp();
                case GAME_OVER -> game.returnToMenu();
                default -> { return; }
            }
            loop.syncState();
            sound.play(Cue.SELECT);
        } else if (state != GameState.PLAYING && !dying()) {
            switch (key) {
                case UP, W, DOWN, S, TAB -> {
                    screens.move(state, key == KeyCode.UP || key == KeyCode.W ? -1 : 1);
                    sound.play(Cue.HOVER);
                }
                case ENTER, SPACE -> activate(screens.focused(state), 0, stage);
                case LEFT, RIGHT -> {
                    Button b = screens.focused(state);
                    if ("VOLUME".equals(b.getCommand()) || "SHAKE".equals(b.getCommand())) {
                        activate(b, key == KeyCode.LEFT ? -1 : 1, stage);
                    }
                }
                default -> { }
            }
        }
    }

    private void activate(Button b, int change, Stage stage) {
        if (b.getCommand() != null) {
            switch (b.getCommand()) {
                case "EXIT" -> stage.close();
                case "HELP" -> game.help();
                case "BACK" -> game.closeHelp();
                case "VOLUME" -> {
                    if (change == 0) profile.mute(!profile.muted());
                    else profile.volume(profile.volume() + change * .1);
                    sound.refresh();
                }
                case "SHAKE" -> profile.shake(change == 0 ? (profile.shake() > 0 ? 0 : 1)
                        : profile.shake() + change * .1);
                case "FLASHES" -> profile.toggleFlashes();
                case "CLOSE UPS" -> profile.toggleCloseUps();
            }
        } else if (b.getTargetState() == GameState.PLAYING) {
            if (game.getState() == GameState.PAUSED) game.resume();
            else game.startNewGame();
        } else if (b.getTargetState() == GameState.MENU) {
            game.returnToMenu();
        }
        loop.syncState();
        sound.play(Cue.SELECT);
    }

    private int axis(KeyCode positive, KeyCode alternate, KeyCode negative, KeyCode other) {
        return (held.contains(positive) || held.contains(alternate) ? 1 : 0)
                - (held.contains(negative) || held.contains(other) ? 1 : 0);
    }

    public void update(double dt, Canvas canvas) {
        loop.advance(dt, axis(KeyCode.D, KeyCode.RIGHT, KeyCode.A, KeyCode.LEFT),
                axis(KeyCode.S, KeyCode.DOWN, KeyCode.W, KeyCode.UP));
        if (game.getState() == GameState.PLAYING && !loop.feedback().frozen()) {
            var fx = loop.feedback();
            var player = game.getCurrentSession().getCurrentRoom().getPlayer();
            player.setLookDirection(renderer.aim(canvas, game, mouseX, mouseY, fx));
        }
    }
}
