package view;

import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

/** Killframe numerals and hand-drawn caption lettering. */
final class Ink {
    private static final Map<Character, Image> LETTERS = new HashMap<>();
    private static final Map<Character, Image> WHITE = new HashMap<>();
    private static final Font DIGITS;

    static {
        try (var letters = Ink.class.getResourceAsStream("/fonts/letters.properties")) {
            Properties paths = new Properties();
            paths.load(letters);
            paths.forEach((k, v) -> {
                char c = k.toString().charAt(0);
                LETTERS.put(c, Doodles.letter(v.toString(), Color.BLACK));
                WHITE.put(c, Doodles.letter(v.toString(), Color.WHITE));
            });
            var font = Objects.requireNonNull(Ink.class.getResource("/fonts/Killframe.ttf"));
            // JavaFX 21 reads file URLs literally, including escaped spaces in the install path.
            String url = font.toExternalForm();
            if (font.getProtocol().equals("file")) url = "file:" + URI.create(url).getPath();
            DIGITS = Objects.requireNonNull(Font.loadFont(url, 100), "Invalid Killframe.ttf");
        } catch (IOException e) {
            throw new IllegalStateException("Killframe lettering unavailable", e);
        }
    }

    private Ink() {}

    static void number(GraphicsContext g, int value, double x, double y, double size,
                       double maxWidth, Color ink) {
        number(g, Integer.toString(value), x, y, size, maxWidth, ink);
    }

    static void number(GraphicsContext g, String digits, double x, double y, double size,
                       double maxWidth, Color ink) {
        double scale = size / DIGITS.getSize();
        g.save();
        g.translate(x, y);
        g.scale(scale, scale);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFont(DIGITS);
        g.setFill(ink);
        g.fillText(digits, 0, 0, maxWidth / scale);
        g.restore();
    }

    // Fixed pen positions, so repeated letters differ without crawling between frames.
    private record Pose(int tilt, int lift, double height) {}
    private static final Pose[] POSES = {
            new Pose(-9, -2, 1.08), new Pose(6, 1, .95), new Pose(-4, 3, 1.01),
            new Pose(12, -2, 1.06), new Pose(-7, 0, .91), new Pose(-3, -3, 1.02),
            new Pose(5, 2, 1.10), new Pose(-12, 1, .94), new Pose(3, -2, 1.04),
            new Pose(9, -1, .97), new Pose(-5, 3, 1.05), new Pose(1, 0, .92),
            new Pose(-10, -2, 1.04), new Pose(7, 3, .98), new Pose(2, 1, 1.08)
    };

    private static double advance(char c) {
        return c == ' ' ? 14 : LETTERS.get(c).getWidth() + 3;
    }

    /** Keep the menu pen's uneven edge on labels. */
    static void text(GraphicsContext g, String text, double x, double y, double height, double maxWidth) {
        lettering(g, text, x, y, height, maxWidth, LETTERS);
    }

    static void caption(GraphicsContext g, String text, double x, double y, double height, double maxWidth) {
        lettering(g, text, x, y, height, maxWidth, WHITE);
    }

    private static void lettering(GraphicsContext g, String text, double x, double y, double height,
                                  double maxWidth, Map<Character, Image> alphabet) {
        double width = -3;
        for (int i = 0; i < text.length(); i++) width += advance(text.charAt(i));
        double scale = height / 32;
        g.save();
        g.setImageSmoothing(height < 42);
        g.translate(x, y);
        g.scale(Math.min(scale * 1.10, maxWidth / width), scale);
        double cursor = -width / 2;
        int first = text.charAt(0) % POSES.length;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != ' ') {
                Image glyph = alphabet.get(c);
                Pose pose = POSES[(first + i) % POSES.length];
                double half = glyph.getWidth() / 2;
                g.save();
                g.translate(cursor + half, pose.lift());
                g.rotate(pose.tilt());
                g.scale(1, pose.height());
                g.drawImage(glyph, -half, -16);
                g.restore();
            }
            cursor += advance(c);
        }
        g.restore();
    }

    static void line(GraphicsContext g, Color color, double width, double x, double y, double endX, double endY) {
        g.setStroke(color);
        g.setLineWidth(width);
        g.setLineCap(StrokeLineCap.ROUND);
        g.strokeLine(x, y, endX, endY);
    }
}
