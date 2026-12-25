package model.room;

import model.entities.Entity;
import model.entities.player.Player;
import model.entities.projectiles.Bullet;
import model.entities.enemies.Enemy;

import java.util.ArrayList;
import java.util.List;

public class Room {

    private final int width;
    private final int height;

    private final Player player;
    private final List<Enemy> enemies;
    private final List<Entity> staticEntities;
    private final List<Bullet> bullets;

    public Room(int width, int height, Player player, List<Enemy> enemies, List<Entity> staticEntities) {
        this.width = width;
        this.height = height;
        this.player = player;
        this.enemies = enemies;
        this.staticEntities = staticEntities;
        this.bullets = new ArrayList<>();
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public Player getPlayer() {
        return player;
    }

    public List<Enemy> getEnemies() {
        return enemies;
    }

    public List<Bullet> getBullets() {
        return bullets;
    }

    public List<Entity> getStaticEntities() {
        return staticEntities;
    }
}