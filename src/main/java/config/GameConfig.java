package config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class GameConfig {

    private final double playerDashLength;
    private final double playerDashStep;
    private final double playerDashDurationSeconds;
    private final double playerDashTrailDurationSeconds;
    private final double playerDashCooldownSeconds;
    private final double playerSpeed;
    private final double playerSlowMotionFactor;
    private final double slowCooldownSeconds;
    private final double playerMaxStamina;
    private final double playerDashTrailWidth;

    private final double enemyMeleeSpeed;
    private final double enemyShooterSpeed;
    private final double enemyShooterShootingCooldownSeconds;

    private final double waveStartDelaySeconds;

    private final double bulletSpeed;
    private final double bulletCollisionWidth;
    private final double bulletCollisionHeight;

    private final double meleeKillPoints;
    private final double shooterKillPoints;
    private final double waveMultiplier;
    private final double reflectKillPoints;

    private final double hudScoreX;
    private final double hudScoreY;
    private final double hudScoreFontSize;

    private final double hudStaminaX;
    private final double hudStaminaY;
    private final double hudStaminaWidth;
    private final double hudStaminaHeight;

    private final double hudGameOverScoreX;
    private final double hudGameOverScoreY;
    private final double hudGameOverScoreFontSize;

    private final double comboWindowSeconds;
    private final int comboMaxMultiplier;
    private final int comboStep;
    private final double dashBufferSeconds;
    private final double clearHoldSeconds;

    public GameConfig() {
        Properties properties = new Properties();

        try (InputStream inputStream = getClass().getResourceAsStream("/config/game.properties")) {
            if (inputStream == null) {
                throw new IllegalStateException("game.properties not found");
            }

            properties.load(inputStream);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load gameplay.properties", e);
        }

        this.comboWindowSeconds = parseDouble(properties, "combo.windowSeconds");
        this.comboMaxMultiplier = (int) parseDouble(properties, "combo.maxMultiplier");
        this.comboStep = (int) parseDouble(properties, "combo.step");
        this.dashBufferSeconds = parseDouble(properties, "input.dashBufferSeconds");
        this.clearHoldSeconds = parseDouble(properties, "wave.clearHoldSeconds");
        this.playerDashLength = parseDouble(properties, "player.dashLength");
        this.playerDashStep = parseDouble(properties, "player.dashStep");
        this.playerDashDurationSeconds = parseDouble(properties, "player.dashDurationSeconds");
        this.playerDashTrailDurationSeconds = parseDouble(properties, "player.dashTrailDurationSeconds");
        this.playerDashCooldownSeconds = parseDouble(properties, "player.dashCooldownSeconds");
        this.playerSpeed = parseDouble(properties, "player.speed");
        this.playerSlowMotionFactor = parseDouble(properties, "player.slowMotionFactor");
        this.slowCooldownSeconds = parseDouble(properties, "slow.cooldownMs") / 1000.0;
        if (!Double.isFinite(slowCooldownSeconds) || slowCooldownSeconds < 0)
            throw new IllegalStateException("Invalid slow.cooldownMs");
        this.playerMaxStamina = parseDouble(properties, "player.maxStamina");
        this.playerDashTrailWidth = parseDouble(properties, "player.dashTrailWidth");

        this.enemyMeleeSpeed = parseDouble(properties, "enemy.melee.speed");
        this.enemyShooterSpeed = parseDouble(properties, "enemy.shooter.speed");
        this.enemyShooterShootingCooldownSeconds = parseDouble(properties, "enemy.shooter.shootingCooldownSeconds");

        this.waveStartDelaySeconds = parseDouble(properties, "wave.startDelaySeconds");

        this.bulletSpeed = parseDouble(properties, "bullet.speed");
        this.bulletCollisionWidth = parseDouble(properties, "bullet.collisionWidth");
        this.bulletCollisionHeight = parseDouble(properties, "bullet.collisionHeight");

        this.meleeKillPoints = parseDouble(properties, "score.meleeKillPoints");
        this.shooterKillPoints = parseDouble(properties, "score.shooterKillPoints");
        this.waveMultiplier = parseDouble(properties, "score.waveMultiplier");
        this.reflectKillPoints = parseDouble(properties, "score.reflectKillPoints");

        if (playerDashStep <= 0 || playerDashDurationSeconds <= 0 || comboWindowSeconds <= 0
                || comboStep < 0 || comboMaxMultiplier < 1 || dashBufferSeconds < 0
                || clearHoldSeconds < 0 || clearHoldSeconds > waveStartDelaySeconds) {
            throw new IllegalStateException("Invalid dash, combo or wave parameters");
        }

        this.hudScoreX = parseDouble(properties, "hud.score.x");
        this.hudScoreY = parseDouble(properties, "hud.score.y");
        this.hudScoreFontSize = parseDouble(properties, "hud.score.fontSize");

        this.hudStaminaX = parseDouble(properties, "hud.stamina.x");
        this.hudStaminaY = parseDouble(properties, "hud.stamina.y");
        this.hudStaminaWidth = parseDouble(properties, "hud.stamina.width");
        this.hudStaminaHeight = parseDouble(properties, "hud.stamina.height");

        this.hudGameOverScoreX = parseDouble(properties, "hud.gameOverScore.x");
        this.hudGameOverScoreY = parseDouble(properties, "hud.gameOverScore.y");
        this.hudGameOverScoreFontSize = parseDouble(properties, "hud.gameOverScore.fontSize");
    }

    public double getComboWindowSeconds() { return comboWindowSeconds; }
    public int getComboMaxMultiplier() { return comboMaxMultiplier; }
    public int getComboStep() { return comboStep; }
    public double getDashBufferSeconds() { return dashBufferSeconds; }
    public double getClearHoldSeconds() { return clearHoldSeconds; }
    public double getPlayerDashLength() {
        return playerDashLength;
    }

    public double getEnemyMeleeSpeed() {
        return enemyMeleeSpeed;
    }

    public double getPlayerDashStep() {
        return playerDashStep;
    }

    public double getPlayerDashDurationSeconds() {
        return playerDashDurationSeconds;
    }

    public double getPlayerDashTrailDurationSeconds() {
        return playerDashTrailDurationSeconds;
    }

    public double getPlayerDashCooldownSeconds() {
        return playerDashCooldownSeconds;
    }

    public double getPlayerSpeed() {
        return playerSpeed;
    }

    public double getWaveStartDelaySeconds() {
        return waveStartDelaySeconds;
    }

    public double getBulletSpeed() {
        return bulletSpeed;
    }

    public double getEnemyShooterSpeed() {
        return enemyShooterSpeed;
    }

    public double getEnemyShooterShootingCooldownSeconds() {
        return enemyShooterShootingCooldownSeconds;
    }

    public double getBulletCollisionWidth() {
        return bulletCollisionWidth;
    }

    public double getBulletCollisionHeight() {
        return bulletCollisionHeight;
    }

    public double getPlayerSlowMotionFactor() {
        return playerSlowMotionFactor;
    }

    public double getSlowCooldownSeconds() { return slowCooldownSeconds; }

    public double getPlayerMaxStamina() {
        return playerMaxStamina;
    }

    public double getPlayerDashTrailWidth() {
        return playerDashTrailWidth;
    }

    public double getMeleeKillPoints() {
        return meleeKillPoints;
    }

    public double getShooterKillPoints() {
        return shooterKillPoints;
    }

    public double getWaveMultiplier() {
        return waveMultiplier;
    }

    public double getReflectKillPoints() {
        return reflectKillPoints;
    }

    public double getHudScoreX() {
        return hudScoreX;
    }

    public double getHudScoreY() {
        return hudScoreY;
    }

    public double getHudScoreFontSize() {
        return hudScoreFontSize;
    }

    public double getHudStaminaX() {
        return hudStaminaX;
    }

    public double getHudStaminaY() {
        return hudStaminaY;
    }

    public double getHudStaminaWidth() {
        return hudStaminaWidth;
    }

    public double getHudStaminaHeight() {
        return hudStaminaHeight;
    }

    public double getHudGameOverScoreX() {
        return hudGameOverScoreX;
    }

    public double getHudGameOverScoreY() {
        return hudGameOverScoreY;
    }

    public double getHudGameOverScoreFontSize() {
        return hudGameOverScoreFontSize;
    }

    private double parseDouble(Properties properties, String key) {
        String value = properties.getProperty(key);

        if (value == null) {
            throw new IllegalStateException("Missing property: " + key);
        }

        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Invalid double for property: " + key + " = " + value, e);
        }
    }
}
