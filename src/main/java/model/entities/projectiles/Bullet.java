package model.entities.projectiles;

import model.entities.DynamicEntity;
import model.entities.enemies.ShooterEnemy;
import model.utils.Vector2D;

public class Bullet extends DynamicEntity {
    private int sourceDash;
    private Vector2D trailOrigin;
    private final ShooterEnemy sender;
    private double timeToPlayer = Double.POSITIVE_INFINITY;

    public Bullet(Vector2D position, double collisionWidth, double collisionHeight) {
        this(position, collisionWidth, collisionHeight, null);
    }

    public Bullet(Vector2D position, double collisionWidth, double collisionHeight, ShooterEnemy sender) {
        super(position, collisionWidth, collisionHeight);
        this.sender = sender;
        trailOrigin = getCenter();
    }

    public boolean isEnemyBullet() { return sourceDash == 0; }
    public int getSourceDash() { return sourceDash; }
    public Vector2D getTrailOrigin() { return trailOrigin; }
    public ShooterEnemy sender() { return sender; }
    public double timeToPlayer() { return timeToPlayer; }
    public void predictContact(double seconds) { timeToPlayer = seconds; }

    public void reflect(int dashId, Vector2D direction) {
        sourceDash = dashId;
        trailOrigin = getCenter();
        setLookDirection(direction);
    }
}
