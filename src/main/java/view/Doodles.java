package view;

import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import static view.Feedback.MINT;

/** Small, fixed-resolution pen marks. Rasterize once so an animated mark keeps its silhouette. */
final class Doodles {
    static final Image SELECT = pointer(Color.BLACK);
    static final Image DIVIDER = new Doodles(298, 10)
            .stroke(Color.BLACK, 1, 2,7, 14,6, 48,6, 58,5, 69,6, 76,5, 114,5, 130,4, 177,5,
                    192,4, 203,4, 216,3, 230,4, 286,3, 295,2).image;
    static final Image CHARGE = charge(MINT);
    static final Image TRACK = charge(Color.BLACK);

    private final WritableImage image;

    private Doodles(int width, int height) {
        image = new WritableImage(width, height);
    }

    static Image enlarge(Image original, int width, int height) {
        int sw = (int) original.getWidth(), sh = (int) original.getHeight();
        var source = original.getPixelReader();
        var out = new WritableImage(width, height);
        var writer = out.getPixelWriter();
        int[] line = new int[width];
        int previous = -1;
        for (int y = 0; y < height; y++) {
            int sy = (2 * y + 1) * sh / (2 * height);
            if (previous != sy) {
                for (int x = 0; x < width; x++) line[x] = source.getArgb((2 * x + 1) * sw / (2 * width), sy);
                previous = sy;
            }
            writer.setPixels(0, y, width, 1, PixelFormat.getIntArgbInstance(), line, 0, width);
        }
        return out;
    }

    static Image letter(String path, Color ink) {
        String[] parts = path.split(" / ");
        int[][] strokes = new int[parts.length][];
        int right = 0;
        for (int i = 0; i < parts.length; i++) {
            strokes[i] = java.util.Arrays.stream(parts[i].split("[ ,]")).mapToInt(Integer::parseInt).toArray();
            for (int j = 0; j < strokes[i].length; j += 2) right = Math.max(right, strokes[i][j]);
        }
        var pen = new Doodles(right + 5, 32);
        for (int[] stroke : strokes) pen.stroke(ink, 3, stroke);
        return pen.image;
    }

    private static Image pointer(Color color) {
        return new Doodles(20, 26)
                .stroke(color, 3, 4,3, 6,4, 9,7, 15,10, 16,12, 13,14, 9,16, 5,20, 3,21)
                .stroke(color, 2, 5,22, 8,19, 13,16).image;
    }

    private static Image charge(Color color) {
        return new Doodles(96, 10)
                .stroke(color, 3, 3,6, 9,5, 22,5, 29,4, 42,5, 54,4, 65,5, 79,4, 88,4, 92,3).image;
    }

    /** Keep the menu's black ink, letting the current screen supply its background. */
    static Image button(Image help, boolean back) {
        var pen = new Doodles((int) help.getWidth(), (int) help.getHeight());
        var pixels = help.getPixelReader();
        var out = pen.image.getPixelWriter();
        for (int y = 0; y < help.getHeight(); y++) {
            for (int x = 0; x < help.getWidth(); x++) {
                // In the original 238x86 drawing, the lettering ends just above the bottom stroke.
                if (back && x >= 50 && x < 195 && y >= 25 && y < 68) continue;
                if (pixels.getArgb(x, y) == 0xff000000) out.setArgb(x, y, 0xff000000);
            }
        }
        if (back) {
            pen.stroke(Color.BLACK, 4, 51,34, 52,46, 55,60, 53,47, 49,35, 57,32, 65,32, 72,36,
                    71,40, 65,44, 54,46, 65,45, 74,49, 77,54, 72,58, 65,60, 55,60);
            pen.stroke(Color.BLACK, 4, 89,60, 88,52, 89,33, 95,37, 104,46, 115,58);
            pen.stroke(Color.BLACK, 4, 89,52, 100,51, 106,50);
            pen.stroke(Color.BLACK, 4, 144,34, 137,33, 129,35, 122,42, 123,48, 129,56, 136,59, 146,58);
            pen.stroke(Color.BLACK, 4, 157,32, 158,42, 161,54, 161,61);
            pen.stroke(Color.BLACK, 4, 180,32, 172,38, 158,47, 170,51, 182,60);
        }
        return pen.image;
    }

    // Stamp a round nib at integer positions along each hand-plotted segment.
    private Doodles stroke(Color ink, int radius, int... path) {
        var out = image.getPixelWriter();
        for (int i = 2; i < path.length; i += 2) {
            int x = path[i - 2], y = path[i - 1];
            int dx = path[i] - x, dy = path[i + 1] - y;
            int steps = Math.max(Math.abs(dx), Math.abs(dy));
            for (int j = 0; j <= steps; j++) {
                int px = x + Math.round((float) dx * j / steps);
                int py = y + Math.round((float) dy * j / steps);
                for (int a = -radius; a <= radius; a++) {
                    for (int b = -radius; b <= radius; b++) {
                        if (a * a + b * b <= radius * radius + 1) out.setColor(px + a, py + b, ink);
                    }
                }
            }
        }
        return this;
    }
}
