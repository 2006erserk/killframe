package model.entities.obstacles;

import model.entities.BaseEntity;
import model.utils.Vector2D;

public class Spike extends BaseEntity {

    public Spike(
            Vector2D position,
            double collisionWidth,
            double collisionHeight
    ) {
        super(position, collisionWidth, collisionHeight);
    }
}