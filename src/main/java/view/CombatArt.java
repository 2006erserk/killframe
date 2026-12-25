package view;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;

import java.util.Objects;

/** PNGs are horizontal strips of equal cells. Only the renderer loads them. */
enum CombatArt {
    DASH("dash", 3), DOTS("dots", 3), POP("pop", 2), DEFLECT("deflect", 2), SMASH("smash", 2),
    RETURNED("returned", 1), SPEED("speed", 2), SHOT("shot", 1), EDGES("edges", 1),
    PERFECT_HIT("perfect-hit", 2), PERFECT_DASH("perfect-dash", 1),
    WAVE("wave", 1), PARRY("parry", 2), DOUBLE("double-kill", 2), TRIPLE("triple-kill", 2),
    MULTI("multi-kill", 2), PERFECT("perfect", 2);

    private final Image sheet;
    private final double cellWidth;

    CombatArt(String file, int frames) {
        String path = "/images/effects/" + file + ".png";
        sheet = new Image(Objects.requireNonNull(CombatArt.class.getResource(path), path).toExternalForm());
        if (sheet.isError() || sheet.getWidth() % frames != 0) {
            throw new IllegalStateException("Invalid frame sheet " + path, sheet.getException());
        }
        cellWidth = sheet.getWidth() / frames;
    }

    Image sheet() { return sheet; }

    void draw(GraphicsContext g, int frame, double x, double y, double width, double height) {
        g.drawImage(sheet, frame * cellWidth, 0, cellWidth, sheet.getHeight(), x, y, width, height);
    }

    void centered(GraphicsContext g, int frame, double x, double y, double width) {
        double height = width * sheet.getHeight() / cellWidth;
        draw(g, frame, x - width / 2, y - height / 2, width, height);
    }
}
