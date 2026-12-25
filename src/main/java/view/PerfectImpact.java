package view;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import model.entities.Entity;
import model.entities.obstacles.Spike;
import model.entities.player.Player;
import model.entities.projectiles.Bullet;
import model.room.Room;
import model.utils.Vector2D;

import java.util.Map;

import static view.RoomRenderer.orient;

/** The impact uses the same tile transform, bodies and hit positions as the colour pass. */
final class PerfectImpact {
    private final Image hero, spike, incoming, returned, caption;

    PerfectImpact(Map<String, Image> sprites) {
        hero = silhouette(sprites.get(Player.class.getName()), InkMode.FACE);
        spike = silhouette(sprites.get(Spike.class.getName()), InkMode.BLACK);
        incoming = silhouette(sprites.get(Bullet.class.getName()), InkMode.FACE);
        returned = silhouette(CombatArt.RETURNED.sheet(), InkMode.FACE);
        caption = silhouette(CombatArt.PERFECT.sheet(), InkMode.WHITE);
    }

    enum InkMode { BLACK, WHITE, FACE, PAPER, DECAL }

    // Remap the original sprite palette once. White ink keeps the face readable.
    static Image silhouette(Image sprite, InkMode mode) {
        int w = (int) sprite.getWidth(), h = (int) sprite.getHeight();
        var out = new WritableImage(w, h);
        var pixels = sprite.getPixelReader();
        var pen = out.getPixelWriter();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int pixel = pixels.getArgb(x, y);
                boolean blackInk = (pixel & 0x00ffffff) == 0;
                if (mode == InkMode.DECAL && !blackInk) continue;
                boolean white = mode == InkMode.WHITE || (mode == InkMode.FACE && blackInk)
                        || (mode == InkMode.PAPER && !blackInk);
                pen.setArgb(x, y, (pixel & 0xff000000) | (white ? 0x00ffffff : 0));
            }
        }
        return out;
    }

    void draw(GraphicsContext g, Room room, Feedback fx, Camera camera) {
        int w = room.getWidth(), h = room.getHeight();
        int pose = fx.phase() < .5 ? 0 : 1;
        g.setFill(Color.BLACK);
        g.fillRect(0, 0, w, h);
        g.setFill(Color.WHITE);
        g.fillRect(1, 1, w - 2, h - 2);
        CombatArt.EDGES.draw(g, 0, 1, 1, w - 2, h - 2);

        g.save();
        g.beginPath();
        g.rect(1, 1, w - 2, h - 2);
        g.clip();
        g.translate(camera.x(), camera.y());
        g.scale(camera.scale(), camera.scale());
        Player p = room.getPlayer();
        dash(g, fx.dashOrigin, fx.dashLanding == null ? p.getCenter() : fx.dashLanding);
        for (int i = 0; i < fx.killSites.size(); i++) {
            Vector2D at = fx.killSites.get(i);
            boolean last = i == fx.killSites.size() - 1;
            double size = last ? 2.96 : 1.12;
            CombatArt.PERFECT_HIT.centered(g, pose, at.getX(), at.getY(), size);
            fragments(g, at, size, fx.phase(), i);
        }

        // Fill adjoining walls as one path to avoid hairline seams at fractional zoom.
        g.beginPath();
        for (Entity e : room.getStaticEntities()) {
            double x = e.getPosition().getX(), y = e.getPosition().getY();
            double width = e.getCollisionWidth(), height = e.getCollisionHeight();
            if (e instanceof Spike) {
                g.setFill(Color.WHITE);
                g.fillRect(x, y, width, height);
                g.drawImage(spike, x, y, width, height);
            } else {
                g.rect(x, y, width, height);
            }
        }
        g.setFill(Color.BLACK);
        g.fill();
        for (Bullet b : room.getBullets()) {
            g.save();
            orient(g, b.getCenter(), b.getLookDirection());
            double bw = b.getCollisionWidth(), bh = b.getCollisionHeight();
            g.drawImage(b.isEnemyBullet() ? incoming : returned, -bw / 2, -bh / 2, bw, bh);
            g.restore();
        }

        orient(g, p.getCenter(), p.isDashing() ? fx.dashDirection : p.getLookDirection());
        double pw = p.getCollisionWidth(), ph = p.getCollisionHeight();
        g.setFill(Color.WHITE);
        g.fillRect(-pw / 2 - .025, -ph / 2 - .025, pw + .05, ph + .05);
        g.drawImage(hero, -pw / 2, -ph / 2, pw, ph);
        g.restore();

        double cw = caption.getWidth() / 2;
        g.drawImage(caption, 0, 0, cw, caption.getHeight(), w / 2.0 - 3.03, h - 1.26, 6.06, 1.23);
    }

    private void dash(GraphicsContext g, Vector2D start, Vector2D end) {
        if (start == null) return;
        double length = start.distanceTo(end);
        if (length <= .35) return;
        g.save();
        orient(g, end, end.subtract(start));
        g.rotate(90);
        CombatArt.PERFECT_DASH.draw(g, 0, -length, -.29, length - .26, .64);
        g.restore();
    }

    // Relative offsets and sizes of the pieces torn off each enemy during the hitstop.
    private record Chip(double x, double y, double side, double angle) {}
    private static final Chip[] CHIPS = {
            new Chip(-.46, -.09, .098, 19), new Chip(-.13, -.42, .084, -11),
            new Chip(.02, -.49, .10, -7), new Chip(.39, -.31, .068, 23),
            new Chip(.57, .075, .11, -18), new Chip(.18, .4, .061, 22),
            new Chip(-.41, .15, .073, -8)
    };

    private void fragments(GraphicsContext g, Vector2D at, double width, double age, int index) {
        g.save();
        g.translate(at.getX(), at.getY());
        g.rotate(39 * index);
        g.setFill(Color.BLACK);
        for (Chip chip : CHIPS) {
            double d = width * (.82 + age * .58);
            double s = width * chip.side;
            g.save();
            g.translate(chip.x * d, chip.y * d);
            g.rotate(chip.angle * (1 + age));
            g.fillRect(-s / 2, -s / 2, s, s);
            g.restore();
        }
        g.restore();
    }
}
