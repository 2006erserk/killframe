package model.game;

import model.entities.Entity;
import model.entities.enemies.Enemy;
import model.entities.enemies.MeleeEnemy;
import model.entities.enemies.ShooterEnemy;
import model.entities.obstacles.Spike;
import model.entities.obstacles.Wall;
import model.entities.player.Player;
import model.entities.projectiles.Bullet;
import model.room.Room;
import model.room.RoomFactory;
import model.utils.GeometryUtils;
import model.utils.Vector2D;
import config.GameConfig;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.function.Consumer;

public class GameSession {

    private final RoomFactory roomFactory = RoomFactory.getInstance();
    private final GameConfig gameConfig = new GameConfig();
    private final Queue<GameEvent> events = new ArrayDeque<>();
    private final Combo combo = new Combo(gameConfig);
    private int currentWave;
    private Room currentRoom;
    private double waveStartDelaySeconds;
    private boolean cleared;
    private Vector2D dashStartPosition;
    private Vector2D dashTargetPosition;
    private Vector2D dashDirection;
    private double dashElapsedSeconds;
    private double dashCooldownSeconds;
    private Vector2D bufferedDirection;
    private double bufferRemaining;
    private boolean slowMotionActive;
    private boolean slowArmed;
    private double slowCooldown;
    private int score;
    private int reflections;
    private Vector2D dashOrigin;

    public void startNewGame() {
        currentWave = 1;
        score = 0;
        events.clear();
        slowMotionActive = false;
        slowArmed = true;
        slowCooldown = 0;
        enterRoom(gameConfig.getPlayerMaxStamina(), gameConfig.getWaveStartDelaySeconds());
    }

    private void enterRoom(double stamina, double delay) {
        currentRoom = roomFactory.createRoom(currentWave);
        currentRoom.getPlayer().setStamina(stamina);
        waveStartDelaySeconds = delay;
        cleared = false;
        combo.resetRoom();
        dashOrigin = null;
        reflections = 0;
        resetDashMotionState();
        clearInput();
        dashCooldownSeconds = 0;
        updateEnemiesLookDirection();
    }

    public void startNextWave() {
        if (currentRoom == null || !currentRoom.getPlayer().isAlive()) {
            throw new IllegalStateException("Cannot advance an inactive game");
        }
        currentWave++;
        enterRoom(currentRoom.getPlayer().getStamina(),
                gameConfig.getWaveStartDelaySeconds() - gameConfig.getClearHoldSeconds());
        events.add(new GameEvent.NextWave());
    }

    public void drainEvents(Consumer<GameEvent> receiver) {
        while (!events.isEmpty()) receiver.accept(events.remove());
    }

    public void update(double moveX, double moveY, double seconds) {
        if (currentRoom == null || isGameOver()) return;

        Player player = currentRoom.getPlayer();
        advanceSlowCooldown(seconds);
        updateStamina(seconds);

        waveStartDelaySeconds = Math.max(0, waveStartDelaySeconds - seconds);
        if (waveStartDelaySeconds > 0) return;
        if (cleared) {
            startNextWave();
            return;
        }

        combo.advance(seconds);
        boolean cooling = dashCooldownSeconds > 0;
        dashCooldownSeconds = Math.max(0, dashCooldownSeconds - seconds);
        if (bufferedDirection != null && isDashReady()) {
            startDash(bufferedDirection);
            clearInput();
        } else if (cooling && dashCooldownSeconds == 0) {
            events.add(new GameEvent.Ready(player.getCenter()));
        }
        if (bufferedDirection != null) {
            bufferRemaining -= seconds;
            if (bufferRemaining <= 0) clearInput();
        }

        double worldSeconds = getWorldDeltaSeconds(seconds);
        Vector2D previous = player.getPosition();
        if (player.isDashing()) {
            dashElapsedSeconds += seconds;
            double progress = Math.min(1, dashElapsedSeconds / gameConfig.getPlayerDashDurationSeconds());
            player.setPosition(dashStartPosition.lerp(dashTargetPosition, progress));
        }
        updateBullets(worldSeconds, previous);
        if (isGameOver()) return;

        if (player.isDashing()) {
            resolveDash(previous);
            if (player.isDashing()) return;
        } else {
            updatePlayer(moveX, moveY, seconds);
            updateEnemiesLookDirection();
            updateMeleeEnemies(worldSeconds);
            updateShooterEnemies(worldSeconds);
        }

        Spike spike = spikeAt(player.getPosition());
        if (spike != null) {
            die(spike, GameEvent.Cause.SPIKES);
            return;
        }
        for (Enemy enemy : currentRoom.getEnemies()) {
            if (player.intersects(enemy)) {
                die(enemy, enemy instanceof ShooterEnemy ? GameEvent.Cause.SHOOTER : GameEvent.Cause.MELEE);
                return;
            }
        }

        if (currentRoom.getEnemies().isEmpty()) {
            cleared = true;
            clearInput();
            score = (int) (score * gameConfig.getWaveMultiplier());
            waveStartDelaySeconds = gameConfig.getClearHoldSeconds();
            events.add(new GameEvent.Cleared(combo.perfect()));
        }
    }

    private void updatePlayer(double moveX, double moveY, double deltaTimeSeconds) {
        Vector2D direction = new Vector2D(moveX, moveY);
        if (!direction.isZero()) {
            moveEntity(currentRoom.getPlayer(), direction, gameConfig.getPlayerSpeed(), deltaTimeSeconds);
        }
    }

    public boolean isDashReady() {
        return currentRoom != null && !cleared && !isGameOver() && dashCooldownSeconds == 0 && !currentRoom.getPlayer().isDashing();
    }

    public double dashCharge() {
        return dashCooldownSeconds == 0 ? 1 : 1 - dashCooldownSeconds / gameConfig.getPlayerDashCooldownSeconds();
    }

    public boolean isCleared() { return cleared; }
    public Combo getCombo() { return combo; }
    public int score() { return score; }
    public String getScore() { return Integer.toString(score); }

    public void dashAttack() {
        if (currentRoom != null) dashAttack(currentRoom.getPlayer().getLookDirection());
    }

    /** Snapshot aim on the press. The buffer only ages during actionable simulation time. */
    public void dashAttack(Vector2D direction) {
        if (currentRoom == null || isGameOver() || cleared || direction.isZero()) return;
        bufferedDirection = direction.normalize();
        bufferRemaining = gameConfig.getDashBufferSeconds();
    }

    public void clearInput() {
        bufferedDirection = null;
        bufferRemaining = 0;
    }

    /** Same stepped wall test for the guide and the actual dash, without moving the player. */
    public Vector2D dashEndpoint(Vector2D direction) {
        Player player = currentRoom.getPlayer();
        Vector2D start = player.getPosition();
        Vector2D last = start;
        double length = gameConfig.getPlayerDashLength();
        double step = gameConfig.getPlayerDashStep();
        for (int i = 1; i <= Math.ceil(length / step); i++) {
            Vector2D candidate = start.add(direction.multiply(Math.min(length, i * step)));
            for (Entity entity : currentRoom.getStaticEntities()) {
                if (entity instanceof Wall && player.intersectsAt(candidate, entity)) return last;
            }
            last = candidate;
        }
        return last;
    }

    private void startDash(Vector2D direction) {
        Player player = currentRoom.getPlayer();
        dashOrigin = player.getCenter();
        reflections = 0;
        // Snapshot the stationary player's danger at execution, even for buffered dashes.
        for (Bullet bullet : currentRoom.getBullets()) {
            if (bullet.isEnemyBullet()) bullet.predictContact(timeToPlayer(bullet, player));
        }
        dashStartPosition = player.getPosition();
        dashDirection = direction;
        dashTargetPosition = dashEndpoint(direction);
        dashElapsedSeconds = 0;
        dashCooldownSeconds = gameConfig.getPlayerDashCooldownSeconds();
        player.setDashing(true);
        combo.startDash();
        events.add(new GameEvent.Dash(dashOrigin, direction));
    }

    private double timeToPlayer(Bullet bullet, Player player) {
        var toPlayer = player.getCenter().subtract(bullet.getCenter());
        var direction = bullet.getLookDirection();
        if (toPlayer.getX() * direction.getX() + toPlayer.getY() * direction.getY() <= 0)
            return Double.POSITIVE_INFINITY;
        double distance = GeometryUtils.sweepDistance(bullet, direction, player);
        if (!Double.isFinite(distance)) return distance;
        for (Entity e : currentRoom.getStaticEntities()) {
            if (e instanceof Wall && GeometryUtils.sweepDistance(bullet, direction, e) <= distance)
                return Double.POSITIVE_INFINITY;
        }
        double time = distance / gameConfig.getBulletSpeed();
        if (!isSlowMotionRunning()) return time;
        double slow = Math.min(player.getStamina(), time / gameConfig.getPlayerSlowMotionFactor());
        return time + slow * (1 - gameConfig.getPlayerSlowMotionFactor());
    }

    public int getCurrentWave() {
        return currentWave;
    }

    public Room getCurrentRoom() {
        return currentRoom;
    }

    public boolean hasStarted() {
        return currentRoom != null;
    }

    public GameConfig getGameConfig() {
        return gameConfig;
    }

    public void setSlowMotionActive(boolean pressed) {
        if (!pressed) {
            slowArmed = true;
            changeSlowMotion(false);
        } else if (slowArmed) {
            // Even a rejected press consumes this edge. Only release can arm the next one.
            slowArmed = false;
            if (currentRoom != null && !isGameOver() && slowCooldown == 0
                    && currentRoom.getPlayer().getStamina() > 0) changeSlowMotion(true);
        }
    }

    private void changeSlowMotion(boolean active) {
        if (active == slowMotionActive) return;
        slowMotionActive = active;
        if (!active) slowCooldown = gameConfig.getSlowCooldownSeconds();
        events.add(new GameEvent.Slow(active));
    }

    /** Unscaled time in play, including time held by an impact. */
    public void advanceSlowCooldown(double seconds) {
        slowCooldown = slowCooldown <= seconds + 1e-9 ? 0 : slowCooldown - seconds;
    }

    public boolean isSlowMotionRunning() {
        return slowMotionActive;
    }

    public boolean isGameOver() {
        return currentRoom != null && !currentRoom.getPlayer().isAlive();
    }

    private void resolveDash(Vector2D previous) {
        Player player = currentRoom.getPlayer();
        var enemies = currentRoom.getEnemies().iterator();
        while (enemies.hasNext()) {
            Enemy enemy = enemies.next();
            if (crossed(player, previous, enemy)) {
                enemies.remove();
                kill(enemy, dashDirection, combo.dashId(), null);
            }
        }
        if (dashElapsedSeconds >= gameConfig.getPlayerDashDurationSeconds()) {
            events.add(new GameEvent.Land(player.getCenter(), dashDirection));
            resetDashMotionState();
            updateEnemiesLookDirection();
        }
    }

    // Sweep the top-left corner against the target expanded by the moving hitbox.
    private boolean crossed(Entity moving, Vector2D previous, Entity target) {
        double x = target.getPosition().getX();
        double y = target.getPosition().getY();
        double inset = 1e-9; // Edge contact alone is not an overlap, as in BaseEntity.
        return GeometryUtils.lineIntersectsRectangle(previous.getX(), previous.getY(),
                moving.getPosition().getX(), moving.getPosition().getY(),
                x - moving.getCollisionWidth() + inset, y - moving.getCollisionHeight() + inset,
                x + target.getCollisionWidth() - inset, y + target.getCollisionHeight() - inset);
    }

    private void tryToMove(Entity entity, Vector2D delta) {
        Vector2D oldPosition = entity.getPosition();
        Vector2D newPosition = oldPosition.add(delta);

        entity.setPosition(newPosition);

        if (collidesWithWall(entity)) {
            entity.setPosition(oldPosition);
        }
    }

    private void moveEntity(Entity entity, Vector2D direction, double speed, double deltaTimeSeconds) {
        Vector2D movementDelta = direction.normalize().multiply(speed * deltaTimeSeconds);

        tryToMove(entity, new Vector2D(movementDelta.getX(), 0.0));
        tryToMove(entity, new Vector2D(0.0, movementDelta.getY()));
    }

    private void updateEnemiesLookDirection() {
        Player player = currentRoom.getPlayer();
        Vector2D playerCenter = player.getCenter();

        for (Enemy enemy : currentRoom.getEnemies()) {
            Vector2D enemyCenter = enemy.getCenter();

            boolean visible = hasLineOfSight(enemyCenter, playerCenter);
            if (enemy instanceof ShooterEnemy shooter) shooter.setHasTarget(visible);
            if (visible) enemy.setLookDirection(playerCenter.subtract(enemyCenter));
        }
    }

    private void updateMeleeEnemies(double deltaTimeSeconds) {
        Player player = currentRoom.getPlayer();
        Vector2D playerCenter = player.getCenter();
        double meleeSpeed = gameConfig.getEnemyMeleeSpeed();

        for (Enemy enemy : currentRoom.getEnemies()) {
            if (!(enemy instanceof MeleeEnemy meleeEnemy)) {
                continue;
            }

            Vector2D enemyCenter = meleeEnemy.getCenter();

            if (!hasLineOfSight(enemyCenter, playerCenter)) {
                continue;
            }

            Vector2D movementDirection = playerCenter.subtract(enemyCenter);

            if (movementDirection.isZero()) {
                continue;
            }

            moveEntity(meleeEnemy, movementDirection, meleeSpeed, deltaTimeSeconds);
        }
    }

    private void updateShooterEnemies(double deltaTimeSeconds) {
        Player player = currentRoom.getPlayer();
        Vector2D playerCenter = player.getCenter();
        double shooterSpeed = gameConfig.getEnemyShooterSpeed();
        double shootingCooldown = gameConfig.getEnemyShooterShootingCooldownSeconds();

        for (Enemy enemy : currentRoom.getEnemies()) {
            if (!(enemy instanceof ShooterEnemy shooterEnemy)) {
                continue;
            }

            shooterEnemy.decreaseShootingCooldown(deltaTimeSeconds);

            Vector2D enemyCenter = shooterEnemy.getCenter();

            if (!shooterEnemy.hasTarget()) continue;
            Vector2D movementDirection = playerCenter.subtract(enemyCenter).multiply(-1.0);

            if (!movementDirection.isZero()) {
                moveEntity(shooterEnemy, movementDirection, shooterSpeed, deltaTimeSeconds);
            }

            if (shooterEnemy.getShootingCooldownSeconds() > 0.0) {
                continue;
            }

            shootAtPlayer(shooterEnemy, playerCenter);
            shooterEnemy.setShootingCooldownSeconds(shootingCooldown);
        }
    }

    private void shootAtPlayer(ShooterEnemy shooterEnemy, Vector2D playerCenter) {
        Vector2D enemyCenter = shooterEnemy.getCenter();
        Vector2D shootingDirection = playerCenter.subtract(enemyCenter);

        if (shootingDirection.isZero()) {
            return;
        }

        shootingDirection = shootingDirection.normalize();

        double bulletCollisionWidth = gameConfig.getBulletCollisionWidth();
        double bulletCollisionHeight = gameConfig.getBulletCollisionHeight();

        double shooterRadius = Math.max(
                shooterEnemy.getCollisionWidth(),
                shooterEnemy.getCollisionHeight()
        ) / 2.0;

        double bulletRadius = Math.max(
                bulletCollisionWidth,
                bulletCollisionHeight
        ) / 2.0;

        double spawnDistance = shooterRadius + bulletRadius;

        Vector2D bulletCenter = enemyCenter.add(shootingDirection.multiply(spawnDistance));

        Vector2D bulletPosition = new Vector2D(
                bulletCenter.getX() - bulletCollisionWidth / 2.0,
                bulletCenter.getY() - bulletCollisionHeight / 2.0
        );

        Bullet bullet = new Bullet(
                bulletPosition,
                bulletCollisionWidth,
                bulletCollisionHeight, shooterEnemy
        );

        bullet.setLookDirection(shootingDirection);
        currentRoom.getBullets().add(bullet);
        events.add(new GameEvent.Shot(bulletCenter, shootingDirection));
    }

    private void updateBullets(double seconds, Vector2D previousPlayer) {
        Player player = currentRoom.getPlayer();
        var bullets = currentRoom.getBullets().iterator();
        while (bullets.hasNext()) {
            Bullet bullet = bullets.next();
            Vector2D previous = bullet.getPosition();
            Vector2D delta = bullet.getLookDirection().multiply(gameConfig.getBulletSpeed() * seconds);
            bullet.setPosition(previous.add(delta));
            if (collidesWithWall(bullet)) {
                bullets.remove();
                continue;
            }

            if (bullet.isEnemyBullet()) {
                // In the bullet's moving frame the player travels from previous + delta.
                if (!crossed(player, previousPlayer.add(delta), bullet)) continue;
                if (!player.isDashing()) {
                    die(bullet, GameEvent.Cause.BULLET);
                    return;
                }
                events.add(new GameEvent.Parry(bullet.getCenter(), dashDirection, bullet.getLookDirection(),
                        bullet.getTrailOrigin(), bullet.timeToPlayer(), combo.dashId(), ++reflections));
                bullet.reflect(combo.dashId(), dashDirection);
                continue;
            }

            var enemies = currentRoom.getEnemies().iterator();
            while (enemies.hasNext()) {
                Enemy enemy = enemies.next();
                if (crossed(bullet, previous, enemy)) {
                    bullets.remove();
                    enemies.remove();
                    kill(enemy, bullet.getLookDirection(), bullet.getSourceDash(), bullet);
                    break;
                }
            }
        }
    }

    private void kill(Enemy enemy, Vector2D direction, int sourceDash, Bullet bullet) {
        boolean reflected = bullet != null;
        enemy.setAlive(false);
        boolean shooter = enemy instanceof ShooterEnemy;
        double base = reflected ? gameConfig.getReflectKillPoints()
                : shooter ? gameConfig.getShooterKillPoints() : gameConfig.getMeleeKillPoints();
        int points = combo.kill(base, sourceDash);
        score = (int) Math.min(Integer.MAX_VALUE, (long) score + points);
        events.add(new GameEvent.Kill(enemy.getCenter(), direction, shooter, reflected, combo.streak(), points,
                sourceDash, reflected ? bullet.getTrailOrigin() : dashOrigin,
                reflected ? bullet.getCenter() : currentRoom.getPlayer().getCenter(),
                reflected && bullet.sender() == enemy, enemy.getLookDirection()));
        // A dash can finish the fight several ticks before landing. Signal the contact now,
        // but still resolve landing hazards, scoring and the next wave at their usual time.
        if (currentRoom.getEnemies().isEmpty() && combo.perfect() && currentRoom.getPlayer().isDashing()
                && spikeAt(dashTargetPosition) == null) {
            events.add(new GameEvent.PerfectHit());
        }
    }

    private Spike spikeAt(Vector2D position) {
        for (Entity entity : currentRoom.getStaticEntities()) {
            if (entity instanceof Spike spike && currentRoom.getPlayer().intersectsAt(position, spike)) return spike;
        }
        return null;
    }

    private void die(Entity source, GameEvent.Cause cause) {
        Player player = currentRoom.getPlayer();
        setSlowMotionActive(false);
        player.setAlive(false);
        clearInput();
        events.add(new GameEvent.Death(player.getCenter(), source.getCenter(), cause));
    }

    private boolean hasLineOfSight(Vector2D from, Vector2D to) {
        for (Entity staticEntity : currentRoom.getStaticEntities()) {
            if (!(staticEntity instanceof Wall wall)) {
                continue;
            }

            double left = wall.getPosition().getX();
            double top = wall.getPosition().getY();
            double right = left + wall.getCollisionWidth();
            double bottom = top + wall.getCollisionHeight();

            if (GeometryUtils.lineIntersectsRectangle(
                    from.getX(),
                    from.getY(),
                    to.getX(),
                    to.getY(),
                    left,
                    top,
                    right,
                    bottom
            )) {
                return false;
            }
        }

        return true;
    }

    private boolean collidesWithWall(Entity entity) {
        for (Entity staticEntity : currentRoom.getStaticEntities()) {
            if (!(staticEntity instanceof Wall)) {
                continue;
            }

            if (entity.intersects(staticEntity)) {
                return true;
            }
        }

        return false;
    }

    private void resetDashMotionState() {
        currentRoom.getPlayer().setDashing(false);
        dashStartPosition = null;
        dashTargetPosition = null;
        dashElapsedSeconds = 0.0;
        dashDirection = null;
    }

    private double getWorldDeltaSeconds(double deltaTimeSeconds) {
        if (!isSlowMotionRunning()) {
            return deltaTimeSeconds;
        }

        return deltaTimeSeconds * gameConfig.getPlayerSlowMotionFactor();
    }

    private void updateStamina(double deltaTimeSeconds) {
        Player player = currentRoom.getPlayer();
        double maxStamina = gameConfig.getPlayerMaxStamina();

        if (isSlowMotionRunning()) {
            double left = player.getStamina() - deltaTimeSeconds;
            player.setStamina(left > 1e-9 ? left : 0);
            if (left <= 1e-9) changeSlowMotion(false);
        } else {
            player.setStamina(Math.min(maxStamina, player.getStamina() + deltaTimeSeconds));
        }
    }

}
