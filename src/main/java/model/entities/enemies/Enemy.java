package model.entities.enemies;

import model.entities.DynamicEntity;
import model.utils.Vector2D;

public abstract class Enemy extends DynamicEntity {

    private boolean alive;

    public Enemy(
            Vector2D position,
            double collisionWidth,
            double collisionHeight
        ) {
        super(position, collisionWidth, collisionHeight);
        this.alive = true;
    }

    public boolean isAlive() {
        return alive;
    }

    public void setAlive(boolean alive) {
        this.alive = alive;
    }
}