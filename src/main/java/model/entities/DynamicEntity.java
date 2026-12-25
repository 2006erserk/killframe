package model.entities;

import model.utils.Vector2D;

public abstract class DynamicEntity extends BaseEntity {

    private Vector2D lookDirection;

    protected DynamicEntity(
            Vector2D position,
            double collisionWidth,
            double collisionHeight
    ) {
        super(position, collisionWidth, collisionHeight);
        this.lookDirection = new Vector2D(1.0, 0.0);
    }

    public Vector2D getLookDirection() {
        return lookDirection;
    }

    public void setLookDirection(Vector2D lookDirection) {
        this.lookDirection = lookDirection;
    }

    public void setLookDirection(double x, double y) {
        double length = Math.sqrt(x * x + y * y);

        if (length == 0.0) {
            return;
        }

        this.lookDirection = new Vector2D(
                x / length,
                y / length
        );
    }

    public void moveBy(double dx, double dy) {
        setPosition(new Vector2D(
                getPosition().getX() + dx,
                getPosition().getY() + dy
        ));
    }

    public void moveTo(Vector2D position) {
        setPosition(position);
    }
}