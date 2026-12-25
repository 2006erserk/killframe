package model.entities;

import model.utils.Vector2D;

public interface Entity {

    Vector2D getPosition();
    void setPosition(Vector2D position);

    double getCollisionWidth();
    double getCollisionHeight();

    boolean intersects(Entity other);
    Vector2D getCenter();
}