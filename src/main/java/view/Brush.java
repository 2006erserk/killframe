package view;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/** Short hand-plotted strokes in the local coordinates of a drawing. */
final class Brush {
    private Brush() {}

    static void shape(GraphicsContext g, Color color, double... p) {
        g.setFill(color);
        g.beginPath();
        g.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) g.lineTo(p[i], p[i + 1]);
        g.closePath();
        g.fill();
    }

    static void pen(GraphicsContext g, Color color, double width, double... p) {
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);
        g.setStroke(color);
        g.setLineWidth(width);
        g.beginPath();
        g.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) g.lineTo(p[i], p[i + 1]);
        g.stroke();
    }

    static void spark(GraphicsContext g, double x, double y, double radius, Color color) {
        g.save();
        g.translate(x, y);
        g.scale(radius, radius);
        shape(g, color, -.87,0, -.26,-.1, -.12,-.23, .03,-1, .14,-.27, .23,-.14,
                .94,-.02, .25,.1, .09,.27, -.04,1, -.13,.3, -.25,.12);
        g.restore();
    }

    static void rays(GraphicsContext g, Color accent) {
        shape(g, Color.WHITE, 28,0, 94,0, 223,201);
        shape(g, accent, 182,0, 252,0, 337,138);
        shape(g, Color.WHITE, 421,0, 460,0, 446,134);
        shape(g, accent, 810,0, 903,0, 707,186);
        shape(g, Color.WHITE, 1000,24, 1000,132, 829,197);
        shape(g, Color.WHITE, 0,892, 172,782, 64,946);
        shape(g, accent, 112,1000, 279,809, 205,1000);
        shape(g, Color.WHITE, 448,1000, 487,836, 494,1000);
        shape(g, Color.WHITE, 806,1000, 738,847, 869,1000);
        shape(g, accent, 1000,880, 851,775, 1000,833);
    }
}
