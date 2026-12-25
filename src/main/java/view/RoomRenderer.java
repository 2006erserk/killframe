package view;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import model.entities.Entity;
import model.entities.DynamicEntity;
import model.entities.enemies.Enemy;
import model.entities.enemies.ShooterEnemy;
import model.entities.obstacles.Wall;
import model.entities.player.Player;
import model.entities.projectiles.Bullet;
import model.game.GameSession;
import model.room.Room;
import model.utils.Vector2D;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import static view.Feedback.*;

public class RoomRenderer {

    private static final String NORMAL_SPRITES_PROPERTIES_PATH = "/paths/sprites.properties";
    private static final String FREEZE_SPRITES_PROPERTIES_PATH = "/paths/freezed-sprites.properties";
    private static final String FLOOR_KEY = "floor";

    private final PerfectImpact perfect;
    private final Portraits portraits;
    private final StrikeFrames strikes;
    private final Image face;
    private final Hud hud = new Hud();
    private final WaveMask wave = new WaveMask();
    private final Canvas blueLayer = new Canvas(800, 800);
    private final WritableImage blueImage = new WritableImage(800, 800);
    private ImagePattern blueTerrain;
    private Room cachedRoom;
    private final Map<String, Image> normalSpriteCache;
    private final Map<String, Image> freezeSpriteCache;

    public RoomRenderer() {
        this.normalSpriteCache = loadSprites(NORMAL_SPRITES_PROPERTIES_PATH);
        this.freezeSpriteCache = loadSprites(FREEZE_SPRITES_PROPERTIES_PATH);
        this.perfect = new PerfectImpact(normalSpriteCache);
        this.portraits = new Portraits(normalSpriteCache);
        this.strikes = new StrikeFrames(normalSpriteCache);
        this.face = PerfectImpact.silhouette(normalSpriteCache.get(Player.class.getName()), PerfectImpact.InkMode.DECAL);
    }

    void boss(GraphicsContext g, int pose, double shake) { portraits.boss(g, pose, shake); }

    private Map<String, Image> loadSprites(String propertiesPath) {
        Properties properties = new Properties();

        try (InputStream inputStream = getClass().getResourceAsStream(propertiesPath)) {
            if (inputStream == null) {
                throw new IllegalStateException(propertiesPath + " not found");
            }

            properties.load(inputStream);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load " + propertiesPath, e);
        }

        Map<String, Image> loadedSprites = new HashMap<>();

        for (String key : properties.stringPropertyNames()) {
            String resourcePath = properties.getProperty(key);

            loadedSprites.put(key, loadImage(resourcePath));
        }

        return loadedSprites;
    }

    private Image loadImage(String resourcePath) {
        try (InputStream inputStream = getClass().getResourceAsStream(resourcePath)) {
            if (inputStream == null) {
                throw new IllegalStateException("Image not found: " + resourcePath);
            }

            return new Image(inputStream);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load image: " + resourcePath, e);
        }
    }

    void render(GraphicsContext g, Room room, ViewTransform view, GameSession session, Feedback fx, Camera camera) {
        g.save();
        clipFrame(g, view, room, 0);
        g.translate(view.offsetX(), view.offsetY());
        g.scale(view.tileSize(), view.tileSize());
        if (fx.active() != Beat.NONE) {
            switch (fx.active()) {
                case PERFECT -> perfect.draw(g, room, fx, camera);
                case DOUBLE, TRIPLE, MULTI, OVERKILL -> strikes.draw(g, room, fx, camera);
                default -> portraits.draw(g, fx, room.getWidth());
            }
            g.restore();
            return;
        }
        g.save();
        g.translate(camera.x(), camera.y());

        double progress = fx.slowWave.coverage();
        wave.position(room, progress);
        terrain(g, room, progress == 1 ? freezeSpriteCache : normalSpriteCache);
        if (progress > 0 && progress < 1) {
            wave.draw(g, blueTerrain(room), fx.profile);
        }
        Player player = room.getPlayer();
        g.save();
        clipFrame(g, view, room, .95);
        dashTrail(g, player, session, fx);
        if (session.isSlowMotionRunning() && session.isDashReady()) guide(g, player, session);
        for (Bullet bullet : room.getBullets()) {
            if (!bullet.isEnemyBullet() || wave.contains(bullet.getCenter())) speedMarks(g, bullet, fx);
        }
        if (!fx.frozen() || fx.death != null || fx.flashes.isEmpty()
                || fx.flashes.getLast().drawing() != Drawing.POP) fx.pieces.draw(g, wave);
        impacts(g, fx);
        StrikeFrames.local(g, fx, fx.sender != null ? palette(fx.sender.at()) : normalSpriteCache);
        g.restore();
        for (Enemy enemy : room.getEnemies()) {
            if (fx.death == null || enemy.getCenter().distanceTo(fx.death.at()) > .9)
                enemy(g, enemy, palette(enemy.getCenter()), fx);
        }
        for (Bullet b : room.getBullets()) {
            if (b.isEnemyBullet() && (fx.death == null || b.getCenter().distanceTo(fx.death.at()) > .8))
                bullet(g, b, palette(b.getCenter()));
        }
        if (player.isAlive()) player(g, player, fx);
        else sticker(g, fx);
        for (Bullet b : room.getBullets()) if (!b.isEnemyBullet()) bullet(g, b, normalSpriteCache);
        g.restore();
        hud.draw(g, session, fx);
        g.restore();
    }

    private Map<String, Image> palette(Vector2D at) {
        return wave.contains(at) ? freezeSpriteCache : normalSpriteCache;
    }

    // Cache only the static layer. An arbitrary Canvas clip per sprite is costly in software Prism.
    private ImagePattern blueTerrain(Room room) {
        if (cachedRoom != room) {
            var layer = blueLayer.getGraphicsContext2D();
            layer.setTransform(800. / room.getWidth(), 0, 0, 800. / room.getHeight(), 0, 0);
            terrain(layer, room, freezeSpriteCache);
            blueLayer.snapshot(null, blueImage);
            blueTerrain = new ImagePattern(blueImage, 0, 0, room.getWidth(), room.getHeight(), false);
            cachedRoom = room;
        }
        return blueTerrain;
    }

    // Integer, stationary clip edges keep JavaFX on the rectangular clip path.
    // Fractional clips during shake would create a full-canvas alpha mask per draw.
    private void clipFrame(GraphicsContext g, ViewTransform view, Room room, double inset) {
        var world = g.getTransform();
        g.setTransform(1, 0, 0, 1, 0, 0);
        g.beginPath();
        g.rect(Math.rint(view.offsetX()), Math.rint(view.worldToScreenY(inset)),
                Math.rint(room.getWidth() * view.tileSize()), Math.rint((room.getHeight() - 2 * inset) * view.tileSize()));
        g.clip();
        g.setTransform(world);
    }

    private void terrain(GraphicsContext g, Room room, Map<String, Image> sprites) {
        double w = room.getWidth(), h = room.getHeight();
        // The solid perimeter strips avoid seams at fractional tile sizes.
        Image border = sprites.get(Wall.class.getName());
        g.drawImage(border, -.3, -.3, w + .6, 1.3);
        g.drawImage(border, -.3, h - 1, w + .6, 1.3);
        g.drawImage(border, -.3, 1, 1.3, h - 2);
        g.drawImage(border, w - 1, 1, 1.3, h - 2);
        g.drawImage(sprites.get(FLOOR_KEY), 1, 1, w - 2, h - 2);
        for (Entity e : room.getStaticEntities()) {
            double x = e.getPosition().getX(), y = e.getPosition().getY();
            if (e instanceof Wall && (x == 0 || y == 0 || x == w - 1 || y == h - 1)) continue;
            g.drawImage(sprites.get(e.getClass().getName()), x, y, e.getCollisionWidth(), e.getCollisionHeight());
        }
    }

    static void orient(GraphicsContext g, Vector2D at, Vector2D direction) {
        g.translate(at.getX(), at.getY());
        g.rotate(Math.toDegrees(Math.atan2(direction.getY(), direction.getX())) - 90);
    }

    private void sprite(GraphicsContext g, DynamicEntity e, Map<String, Image> sprites) {
        double w = e.getCollisionWidth(), h = e.getCollisionHeight();
        g.drawImage(sprites.get(e.getClass().getName()), -w / 2, -h / 2, w, h);
    }

    private void guide(GraphicsContext g, Player player, GameSession session) {
        Vector2D direction = player.getLookDirection();
        double length = player.getPosition().distanceTo(session.dashEndpoint(direction));
        if (length < .6) return;
        g.save();
        orient(g, player.getCenter(), direction);
        CombatArt.DOTS.centered(g, 2, 0, length, .125);
        g.restore();
    }

    private void dashTrail(GraphicsContext g, Player player, GameSession session, Feedback fx) {
        if (fx.dashStart == null) return;
        Vector2D end = fx.dashEnd == null ? player.getCenter() : fx.dashEnd;
        double length = fx.dashStart.distanceTo(end);
        if (length < .32) return;
        double width = session.getGameConfig().getPlayerDashTrailWidth();
        double duration = session.getGameConfig().getPlayerDashTrailDurationSeconds();
        int frame = fx.dashEnd == null ? 0 : fx.trailLife > duration / 2 ? 1 : 2;
        g.save();
        orient(g, end, fx.dashDirection);
        g.rotate(90);
        if (frame == 2) CombatArt.DASH.draw(g, frame, -length, -width / 2, length, width);
        else {
            g.translate(-length,0);
            g.scale(length,width * (frame == 0 ? 1 : .64));
            Brush.shape(g,Color.WHITE,0,.06,.55,-.16,.41,-.3,1,-.38,.9,-.08,
                    1,.12,.58,.35,.67,.19,.28,.33,.46,.12);
        }
        g.restore();
    }

    private void speedMarks(GraphicsContext g, Bullet b, Feedback fx) {
        double travel = b.getTrailOrigin().distanceTo(b.getCenter());
        if (travel < .4) return;
        double length = Math.min(.69, travel - .2);
        g.save();
        orient(g, b.getCenter(), b.getLookDirection());
        g.rotate(90);
        CombatArt.SPEED.draw(g, (int) (fx.realTime * 12) % 2, -.2 - length, -.18, length, .36);
        g.restore();
    }

    private void bullet(GraphicsContext g, Bullet b, Map<String, Image> sprites) {
        g.save();
        orient(g, b.getCenter(), b.getLookDirection());
        if (b.isEnemyBullet()) {
            sprite(g, b, sprites);
        } else {
            g.setImageSmoothing(false);
            CombatArt.RETURNED.centered(g, 0, 0, 0, b.getCollisionWidth());
        }
        g.restore();
    }

    private void enemy(GraphicsContext g, Enemy e, Map<String, Image> sprites, Feedback fx) {
        g.save();
        orient(g, e.getCenter(), e.getLookDirection());
        if (e instanceof ShooterEnemy shooter && shooter.hasTarget()
                && shooter.getShootingCooldownSeconds() < fx.config.motion().windup()) {
            CombatArt.SHOT.centered(g, 0, 0, .49, .30);
        }
        sprite(g, e, sprites);
        g.restore();
    }

    private void player(GraphicsContext g, Player p, Feedback fx) {
        g.save();
        orient(g, p.getCenter(), p.isDashing() ? fx.dashDirection : p.getLookDirection());
        sprite(g, p, normalSpriteCache);
        g.restore();
    }

    private void sticker(GraphicsContext g, Feedback fx) {
        double t = (fx.deathAge - fx.config.death().stop() - fx.config.cuts().stickerHold())
                / fx.config.cuts().drop();
        if (t >= 1) return;
        var pos = fx.death.at();
        g.save();
        g.translate(pos.getX(), pos.getY() + (t > 0 ? t * t * (10.4 - pos.getY()) : 0));
        g.rotate(t > 0 ? t * 43 : -4);
        // Keep the original eyebrows, dots and mouth together as the body disintegrates.
        g.setImageSmoothing(false);
        g.drawImage(face, 0,135,210,75, -.77,-.27,1.54,.55);
        g.restore();
    }

    private void impacts(GraphicsContext g, Feedback fx) {
        if (!fx.profile.flashes()) return;
        for (Flash flash : fx.flashes) {
            int frame = fx.realTime - flash.start() < fx.config.timing().flash() * .45 ? 0 : 1;
            g.save();
            orient(g, flash.at(), flash.direction());
            g.rotate(90);
            if (flash.drawing() == Drawing.DEFLECT) {
                Brush.spark(g, -.19, -.19, frame == 0 ? .43 : .28, Color.BLACK);
                Brush.spark(g, -.19, -.19, frame == 0 ? .39 : .24, Color.WHITE);
            } else if (flash.drawing() == Drawing.POP) {
                double size = flash.width() * (frame == 0 ? .55 : .44);
                g.scale(size, size);
                Brush.shape(g, Color.WHITE, -1.12,-.16,-.35,-.32,-.24,-.56,.04,-.36,.71,-.92,
                        .5,-.15,.66,.08,.36,.25,.16,.99,-.21,.38,-.55,.29,-.46,.08);
            } else CombatArt.SMASH.centered(g, frame, 0, 0, flash.width());
            g.restore();
        }
    }
}
