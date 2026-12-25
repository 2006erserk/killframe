package view;

import javafx.scene.canvas.Canvas;
import model.room.Room;

public record ViewTransform(
        double tileSize,
        double offsetX,
        double offsetY ) {
    public static ViewTransform from(Canvas canvas, Room room) {
        double tileSize = Math.min(
                canvas.getWidth() / room.getWidth(),
                canvas.getHeight() / room.getHeight()
        );

        double renderWidth = room.getWidth() * tileSize;
        double renderHeight = room.getHeight() * tileSize;

        double offsetX = (canvas.getWidth() - renderWidth) / 2.0;
        double offsetY = (canvas.getHeight() - renderHeight) / 2.0;

        return new ViewTransform(tileSize, offsetX, offsetY);
    }

    public double worldToScreenX(double worldX) {
        return offsetX + worldX * tileSize;
    }

    public double worldToScreenY(double worldY) {
        return offsetY + worldY * tileSize;
    }

    public double worldToScreenSize(double worldSize) {
        return worldSize * tileSize;
    }
}