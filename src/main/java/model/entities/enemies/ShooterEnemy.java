package model.entities.enemies;

import model.utils.Vector2D;

public class ShooterEnemy extends Enemy {

    private double shootingCooldownSeconds;
    private boolean hasTarget;

    public boolean hasTarget() { return hasTarget; }
    public void setHasTarget(boolean value) { hasTarget = value; }

    public ShooterEnemy(
            Vector2D position,
            double collisionWidth,
            double collisionHeight
    ) {
        super(position, collisionWidth, collisionHeight);
        shootingCooldownSeconds = 0.0;
    }

    public double getShootingCooldownSeconds() {
        return shootingCooldownSeconds;
    }

    public void setShootingCooldownSeconds(double shootingCooldownSeconds) {
        this.shootingCooldownSeconds = shootingCooldownSeconds;
    }

    public void decreaseShootingCooldown(double deltaSeconds) {
        shootingCooldownSeconds = Math.max(0.0, shootingCooldownSeconds - deltaSeconds);
    }
}