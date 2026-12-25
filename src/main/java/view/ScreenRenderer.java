package view;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.geometry.Rectangle2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import model.game.GameState;
import model.game.Game;
import config.Profile;
import javafx.scene.paint.Color;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ScreenRenderer {

    private static final String SCREENS_CONFIG_PATH = "/config/screens.json";

    private final Map<GameState, Screen> screensByState = new HashMap<>();
    private final Map<String, Image> imageCache = new HashMap<>();
    private final Map<Image, Image> screenPixels = new HashMap<>();
    private int rasterSize;

    private final Profile profile;
    private final Image pauseHelp;
    private final Image helpTitle;
    private final Image back;
    private final Map<GameState, Integer> focus = new HashMap<>();

    public ScreenRenderer(Profile profile) {
        this.profile = profile;
        loadScreens();
        for (Screen screen : screensByState.values()) {
            screen.getButtons().sort(java.util.Comparator.comparingDouble(Button::getY));
        }
        Button help = screensByState.get(GameState.MENU).getButtons().stream()
                .filter(b -> "HELP".equals(b.getCommand())).findFirst().orElseThrow();
        Image template = loadImage(help.getImage());
        pauseHelp = Doodles.button(template, false);
        helpTitle = new WritableImage(pauseHelp.getPixelReader(), 50, 25, 145, 43);
        back = Doodles.button(template, true);
        focus.put(GameState.PAUSED, 1);
    }

    public Button focused(GameState state) {
        var screen = screensByState.get(state);
        if (screen == null) return null;
        return screen.getButtons().get(focus.getOrDefault(state, 0));
    }

    public void move(GameState state, int step) {
        int count = screensByState.get(state).getButtons().size();
        focus.put(state, Math.floorMod(focus.getOrDefault(state, 0) + step, count));
    }

    public void focus(GameState state, Button button) {
        focus.put(state, screensByState.get(state).getButtons().indexOf(button));
    }

    public void render(GraphicsContext g, Canvas canvas, Game game, Feedback fx) {
        GameState state = game.getState();
        Screen screen = screensByState.get(state);
        double size = Math.min(canvas.getWidth(), canvas.getHeight());
        if (rasterSize != Math.round(size)) {
            rasterSize = (int) Math.round(size);
            screenPixels.clear();
        }
        g.save();
        g.translate((canvas.getWidth() - size) / 2, (canvas.getHeight() - size) / 2);
        g.scale(size / 1000, size / 1000);
        // Preserve the original two-colour pixel boundaries when enlarging the menu PNGs.
        g.setImageSmoothing(false);
        if (state == GameState.HELP) {
            help(g);
        } else {
            original(g, loadImage(screen.getBackgroundImage()), 0, 0, 1000, 1000);
        }
        if (state == GameState.GAME_OVER) results(g, game, fx);
        for (Button b : screen.getButtons()) {
            double w = 1000 * b.getWidth(), h = 1000 * b.getHeight();
            double x = 1000 * b.getX(), y = 1000 * b.getY();
            g.save();
            g.translate(x + w / 2, y + h / 2);
            if (b == focused(state)) {
                g.drawImage(Doodles.SELECT, -w / 2 - 73, -27, 42, 55);
            }
            if (b.getImage() != null) {
                original(g, loadImage(b.getImage()), -w / 2, -h / 2, w, h);
            } else if ("HELP".equals(b.getCommand()) || "BACK".equals(b.getCommand())) {
                original(g, "HELP".equals(b.getCommand()) ? pauseHelp : back, -w / 2, -h / 2, w, h);
            } else {
                control(g, b.getCommand());
            }
            g.restore();
        }
        g.restore();
    }

    // At fractional magnification JavaFX can still mix samples on pixel boundaries.
    // Blit the original ink 1:1 at integral screen coordinates, once rasterized for this window.
    private void original(GraphicsContext g, Image source, double x, double y, double w, double h) {
        var transform = g.getTransform();
        var image = screenPixels.computeIfAbsent(source, src -> Doodles.enlarge(src,
                Math.max(1, (int) Math.round(w * rasterSize / 1000)),
                Math.max(1, (int) Math.round(h * rasterSize / 1000))));
        g.setTransform(1, 0, 0, 1, 0, 0);
        g.drawImage(image, Math.rint(transform.getTx() + x * transform.getMxx()),
                Math.rint(transform.getTy() + y * transform.getMyy()));
        g.setTransform(transform);
    }

    private void help(GraphicsContext g) {
        g.setFill(Color.web("#9999ff"));
        g.fillRect(0, 0, 1000, 1000);
        // Only the lettering inside the original menu button.
        original(g, helpTitle, 288, 29, 424, 126);
        g.drawImage(loadImage("/images/game/player.png"), 119, 52, 94, 94);
        g.drawImage(loadImage("/images/game/enemy-bullet.png"), 792, 60, 82, 82);
        String[][] rows = {
                {"WASD", "MOVE / MOUSE TO AIM"},
                {"LMB", "DASH THROUGH ENEMIES"},
                {"RMB", "HOLD TO SLOW AND PLAN"},
                {"PARRY", "DASH TO RETURN A BULLET"},
                {"PERFECT", "CLEAR THE ROOM IN ONE DASH"},
                {"R / ESC", "RETRY / PAUSE"}
        };
        for (int i = 0; i < rows.length; i++) {
            Ink.text(g, rows[i][0], 176, 207 + i * 57, 34, 214);
            Ink.text(g, rows[i][1], 633, 207 + i * 57, 29, 620);
        }
        g.drawImage(Doodles.DIVIDER, 95, 522, 811, 21);
        Ink.text(g, "M TO MUTE", 500, 837, 24, 302);
    }

    private void control(GraphicsContext g, String name) {
        Ink.text(g, name, -201, 0, 37, 270);
        if ("FLASHES".equals(name) || "CLOSE UPS".equals(name)) {
            boolean on = "FLASHES".equals(name) ? profile.flashes() : profile.closeUps();
            Ink.text(g, on ? "ON" : "OFF", 171, 0, 38, 184);
        } else {
            boolean volume = "VOLUME".equals(name);
            double value = volume ? profile.volume() : profile.shake();
            Ink.text(g, "-", 21, 0, 39, 45);
            Ink.text(g, "+", 315, 0, 39, 45);
            if (volume && profile.muted()) {
                Ink.text(g, "MUTE", 171, 0, 40, 155);
            } else {
                Ink.number(g, (int) Math.round(value * 100), 171, 0, 48, 155, Color.BLACK);
            }
        }
    }

    private void results(GraphicsContext g, Game game, Feedback fx) {
        var session = game.getCurrentSession();
        var config = session.getGameConfig();
        double y = config.getHudGameOverScoreY() * 1000;
        double size = config.getHudGameOverScoreFontSize() * 1000;
        double center = config.getHudGameOverScoreX() * 1000;
        Ink.text(g, "SCORE", center - 203, y - 54, 36, 245);
        Ink.text(g, fx.newBest ? "NEW BEST" : "BEST", center + 203, y - 54, 36, 305);
        Ink.number(g, session.score(), center - 203, y, size * .84, 355, Color.BLACK);
        Ink.number(g, profile.best(), center + 203, y, size * .84, 355, Color.BLACK);
        Ink.text(g, fx.death.cause().name() + "   /   R TO RETRY", center, 599, 31, 654);
    }

    public Button getButtonAt(Canvas canvas, GameState state, double mouseX, double mouseY) {
        Screen screen = screensByState.get(state);

        if (screen == null || screen.getButtons() == null) {
            return null;
        }

        double size = Math.min(canvas.getWidth(), canvas.getHeight());
        double left = (canvas.getWidth() - size) / 2.0;
        double top = (canvas.getHeight() - size) / 2.0;

        for (Button button : screen.getButtons()) {
            double buttonLeft = left + button.getX() * size;
            double buttonTop = top + button.getY() * size;
            double buttonWidth = button.getWidth() * size;
            double buttonHeight = button.getHeight() * size;

            Rectangle2D rect = new Rectangle2D(
                    buttonLeft,
                    buttonTop,
                    buttonWidth,
                    buttonHeight
            );

            if (rect.contains(mouseX, mouseY)) {
                return button;
            }
        }

        return null;
    }

    private void loadScreens() {
        ObjectMapper objectMapper = new ObjectMapper();

        try (InputStream inputStream = getClass().getResourceAsStream(SCREENS_CONFIG_PATH)) {
            if (inputStream == null) {
                throw new IllegalStateException("Config not found: " + SCREENS_CONFIG_PATH);
            }

            List<Screen> screens = objectMapper.readValue(
                    inputStream,
                    new TypeReference<List<Screen>>() {}
            );

            for (Screen screen : screens) {
                screensByState.put(screen.getState(), screen);
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to load screens config", e);
        }
    }

    private Image loadImage(String path) {
        Image cachedImage = imageCache.get(path);

        if (cachedImage != null) {
            return cachedImage;
        }

        try (InputStream inputStream = getClass().getResourceAsStream(path)) {
            if (inputStream == null) {
                throw new IllegalStateException("Image not found: " + path);
            }

            Image image = new Image(inputStream);
            imageCache.put(path, image);
            return image;
        } catch (IOException e) {
            throw new RuntimeException("Failed to load image: " + path, e);
        }
    }
}
