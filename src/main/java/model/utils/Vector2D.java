package model.utils;

public final class Vector2D {

    private final double x;
    private final double y;

    public Vector2D(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public Vector2D add(Vector2D other) {
        return new Vector2D(this.x + other.x, this.y + other.y);
    }

    public Vector2D subtract(Vector2D other) {
        return new Vector2D(this.x - other.x, this.y - other.y);
    }

    public Vector2D multiply(double scalar) {
        return new Vector2D(this.x * scalar, this.y * scalar);
    }

    public double length() {
        return Math.sqrt(x * x + y * y);
    }

    public Vector2D normalize() {
        double length = length();

        if (length == 0.0) {
            return new Vector2D(0.0, 0.0);
        }

        return new Vector2D(x / length, y / length);
    }

    public double distanceTo(Vector2D other) {
        double dx = this.x - other.x;
        double dy = this.y - other.y;

        return Math.sqrt(dx * dx + dy * dy);
    }

    public boolean isZero() {
        return x == 0.0 && y == 0.0;
    }

    public Vector2D lerp(Vector2D target, double t) {
        return new Vector2D(
                this.x + (target.x - this.x) * t,
                this.y + (target.y - this.y) * t
        );
    }
}