package model.utils;

import model.entities.Entity;

public final class GeometryUtils {

    private GeometryUtils() {
    }

    /** First overlap along a ray against the target expanded by the moving hitbox. */
    public static double sweepDistance(Entity moving, Vector2D ray, Entity target) {
        double enter = 0, exit = Double.POSITIVE_INFINITY;
        var offset = target.getPosition().subtract(moving.getPosition());
        for (int axis = 0; axis < 2; axis++) {
            double v = axis == 0 ? ray.getX() : ray.getY();
            double lo = axis == 0 ? offset.getX() - moving.getCollisionWidth()
                                  : offset.getY() - moving.getCollisionHeight();
            double hi = axis == 0 ? offset.getX() + target.getCollisionWidth()
                                  : offset.getY() + target.getCollisionHeight();
            if (Math.abs(v) < 1e-12) {
                if (lo >= -1e-9 || hi <= 1e-9) return Double.POSITIVE_INFINITY;
            } else {
                enter = Math.max(enter, Math.min(lo / v, hi / v));
                exit = Math.min(exit, Math.max(lo / v, hi / v));
            }
        }
        return exit > enter + 1e-9 ? enter : Double.POSITIVE_INFINITY;
    }

    public static boolean pointInsideRectangle(
            double x,
            double y,
            double left,
            double top,
            double right,
            double bottom
    ) {
        return x >= left && x <= right && y >= top && y <= bottom;
    }

    public static boolean lineSegmentsIntersect(
            double x1,
            double y1,
            double x2,
            double y2,
            double x3,
            double y3,
            double x4,
            double y4
    ) {
        double denominator = (y4 - y3) * (x2 - x1) - (x4 - x3) * (y2 - y1);

        if (denominator == 0.0) {
            return false;
        }

        double ua = ((x4 - x3) * (y1 - y3) - (y4 - y3) * (x1 - x3)) / denominator;
        double ub = ((x2 - x1) * (y1 - y3) - (y2 - y1) * (x1 - x3)) / denominator;

        return ua >= 0.0 && ua <= 1.0 && ub >= 0.0 && ub <= 1.0;
    }

    public static boolean lineIntersectsRectangle(
            double x1,
            double y1,
            double x2,
            double y2,
            double left,
            double top,
            double right,
            double bottom
    ) {
        if (pointInsideRectangle(x1, y1, left, top, right, bottom)
                || pointInsideRectangle(x2, y2, left, top, right, bottom)) {
            return true;
        }

        return lineSegmentsIntersect(x1, y1, x2, y2, left, top, right, top)
                || lineSegmentsIntersect(x1, y1, x2, y2, right, top, right, bottom)
                || lineSegmentsIntersect(x1, y1, x2, y2, right, bottom, left, bottom)
                || lineSegmentsIntersect(x1, y1, x2, y2, left, bottom, left, top);
    }
}
