package model.entities.enemies;

import model.utils.Vector2D;

public class MeleeEnemy extends Enemy {

    public MeleeEnemy(
            Vector2D position,
            double collisionWidth,
            double collisionHeight
    ) {
        super(position, collisionWidth, collisionHeight);
    }
}