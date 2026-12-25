package model.entities;

import model.utils.Vector2D;

public abstract class BaseEntity implements Entity {

    private Vector2D position;

    private double collisionWidth;
    private double collisionHeight;

    protected BaseEntity(
            Vector2D position,
            double collisionWidth,
            double collisionHeight
    ) {
        this.position = position;
        this.collisionWidth = collisionWidth;
        this.collisionHeight = collisionHeight;
    }

    @Override
    public Vector2D getPosition() {
        return position;
    }

    @Override
    public void setPosition(Vector2D position) {
        this.position = position;
    }

    @Override
    public double getCollisionWidth() {
        return collisionWidth;
    }

    public void setCollisionWidth(double collisionWidth) {
        this.collisionWidth = collisionWidth;
    }

    @Override
    public double getCollisionHeight() {
        return collisionHeight;
    }

    public void setCollisionHeight(double collisionHeight) {
        this.collisionHeight = collisionHeight;
    }

    @Override
    public boolean intersects(Entity other) {
        return intersectsAt(position, other);
    }

    public boolean intersectsAt(Vector2D position, Entity other) {
        double thisLeft = position.getX();
        double thisRight = position.getX() + collisionWidth;
        double thisTop = position.getY();
        double thisBottom = position.getY() + collisionHeight;

        double otherLeft = other.getPosition().getX();
        double otherRight = other.getPosition().getX() + other.getCollisionWidth();
        double otherTop = other.getPosition().getY();
        double otherBottom = other.getPosition().getY() + other.getCollisionHeight();

        return thisLeft < otherRight
                && thisRight > otherLeft
                && thisTop < otherBottom
                && thisBottom > otherTop;
    }

    @Override
    public Vector2D getCenter() {
        return new Vector2D(
                getPosition().getX() + getCollisionWidth() / 2.0,
                getPosition().getY() + getCollisionHeight() / 2.0
        );
    }
}