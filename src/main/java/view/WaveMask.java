package view;

import config.Profile;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import model.room.Room;
import model.utils.Vector2D;

/** A single uneven silhouette, traced forwards and backwards in room coordinates. */
final class WaveMask {
    // Broad bends in the outline, followed by short individual pen movements between them.
    private static final int[] BENDS = {
        1, 3, 0,-1, 4, 2, 1,-2, -3, 2, 3, 0,-1, 2, 1,-2,
        2, 0,-2, 1, 0, 3,-1,-3,  1, 4, 1, 0,-2, 2,-1,-2
    };
    private static final int[] NICKS = {
        2, 1, 3,-4,-1, 0,-3, 4, 0, 2, -1, 2,-3, 1, 1, 0,
        2,-2,-1, 0, 5,-3, 1,-2, 3, 0, -2, 0, 1,-5, 2, 1, 0
    };
    private static final int COUNT = BENDS.length * 7;
    private static final Color ICE = Color.web("#9ad9ff"), CHALK = Color.web("#e4faff");
    private final double[] dx = new double[COUNT], dy = new double[COUNT];
    private final double[] x = new double[COUNT], y = new double[COUNT];
    private double cx, cy, radius, progress;

    WaveMask() {
        for (int i = 0; i < COUNT; i++) {
            double angle = 2 * Math.PI * i / COUNT;
            double bend = BENDS[i/7] + (BENDS[(i/7 + 1) % BENDS.length] - BENDS[i/7]) * (i%7 / 7.);
            double length = 1 + .01 * bend + .0026 * NICKS[i % NICKS.length];
            dx[i] = Math.cos(angle) * length;
            dy[i] = Math.sin(angle) * length;
        }
    }

    void position(Room room, double coverage) {
        progress = coverage;
        if (coverage == 0 || coverage == 1) return;
        var player = room.getPlayer();
        var at = player.getCenter();
        cx = at.getX();
        cy = at.getY();
        double far = Math.hypot(Math.max(cx, room.getWidth() - cx), Math.max(cy, room.getHeight() - cy));
        double start = player.getCollisionWidth() / 2;
        radius = start + (far * 1.06 - start) * coverage;
        for (int i = 0; i < COUNT; i++) {
            x[i] = cx + radius * dx[i];
            y[i] = cy + radius * dy[i];
        }
    }

    boolean contains(Vector2D point) { return contains(point.getX(), point.getY()); }

    // Switch each moving sprite as a whole at its centre so the edge cannot split a face.
    boolean contains(double px, double py) {
        if (progress == 0 || progress == 1) return progress == 1;
        double angle = Math.atan2(py - cy, px - cx);
        int i = Math.floorMod((int) Math.floor(angle * COUNT / (2 * Math.PI)), COUNT);
        int j = (i + 1) % COUNT;
        return (x[j] - x[i]) * (py - y[i]) >= (y[j] - y[i]) * (px - x[i]);
    }

    void draw(GraphicsContext g, ImagePattern blue, Profile profile) {
        g.save();
        g.setFill(blue);
        g.fillPolygon(x, y, COUNT);
        if (profile.closeUps() && profile.shake() > 0) refract(g, profile.shake());
        if (profile.flashes()) ink(g);
        g.restore();
    }

    // Displace a narrow strip of wall behind the front, leaving physics and aim untouched.
    private void refract(GraphicsContext g, double strength) {
        g.save();
        double scale = 1 + strength * Math.min(.13, .18 / radius);
        g.translate(cx,cy);
        g.scale(scale,scale);
        g.translate(-cx,-cy);
        g.beginPath();
        double outer = radius / scale;
        g.moveTo(cx + outer * dx[0], cy + outer * dy[0]);
        for (int i = 1; i < COUNT; i++) g.lineTo(cx + outer * dx[i], cy + outer * dy[i]);
        g.closePath();
        for (int i = COUNT - 1; i >= 0; i--) {
            double r = outer - Math.min(outer * .21, .19 + .025 * NICKS[i % NICKS.length]);
            if (i == COUNT - 1) g.moveTo(cx + r * dx[i], cy + r * dy[i]);
            else g.lineTo(cx + r * dx[i], cy + r * dy[i]);
        }
        g.closePath();
        g.fill();
        g.restore();
    }

    private void ink(GraphicsContext g) {
        g.setLineCap(StrokeLineCap.SQUARE);
        g.setLineJoin(StrokeLineJoin.BEVEL);
        // Broken strokes, 2–4 pixels wide on an 800 px board. Never a continuous halo.
        for (int i = 0; i < COUNT; i += 7) {
            int nib = NICKS[i % NICKS.length];
            int end = i + (nib < -1 ? 3 : nib == 0 ? 6 : 7);
            g.setLineWidth(nib > 1 ? .049 : nib < 0 ? .026 : .036);
            g.setStroke(nib < 0 ? ICE : CHALK);
            g.beginPath();
            g.moveTo(x[i], y[i]);
            for (int j = i + 1; j <= end; j++) g.lineTo(x[j % COUNT], y[j % COUNT]);
            g.stroke();
        }
    }
}
