package model.entities.player;

import model.entities.DynamicEntity;
import model.utils.Vector2D;

public class Player extends DynamicEntity {

    private boolean alive;
    private double stamina;
    private boolean dashing;

    public Player(
            Vector2D position,
            double collisionWidth,
            double collisionHeight
    ) {
        super(position, collisionWidth, collisionHeight);
        this.alive = true;
        this.stamina = 0;
        this.dashing = false;
    }

    public boolean isAlive() {
        return alive;
    }

    public double getStamina() {
        return stamina;
    }

    public void setStamina(double stamina) {
        this.stamina = stamina;
    }

    public void setAlive(boolean alive) {
        this.alive = alive;
    }

    public boolean isDashing() {
        return dashing;
    }

    public void setDashing(boolean dashing) {
        this.dashing = dashing;
    }
}