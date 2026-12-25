package view;

import config.FeedbackConfig;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.entities.obstacles.Wall;
import model.room.Room;
import model.utils.Vector2D;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

/** Fixed ring, oldest fragments yield to new impacts. Coordinates are in tiles. */
final class Particles {
    // Three little torn squares. Keep the same outline throughout each fragment's flight.
    private static final double[][] X = {
            {-.48, -.12, .43, .49, .43, .08, -.54, -.48},
            {-.55, .19, .47, .43, .51, -.18, -.43, -.40},
            {-.44, -.25, .52, .47, .34, -.22, -.56, -.49}
    };
    private static final double[][] Y = {
            {-.39, -.48, -.51, .01, .45, .41, .50, -.10},
            {-.46, -.39, -.47, .06, .53, .42, .39, .03},
            {-.48, -.51, -.38, .32, .48, .49, .42, -.14}
    };

    private static final class Piece {
        double x, y, vx, vy, size, angle, spin, life, remaining;
        Color ink;
        int shape;
        boolean canBounce;
    }

    private final Piece[] pool;
    private final FeedbackConfig.Particles config;
    private int next;
    private Room room;
    private Wall[] walls;

    Particles(FeedbackConfig.Particles config) {
        this.config = config;
        pool = new Piece[Math.clamp(config.limit(), 0, 2048)];
        Arrays.setAll(pool, i -> new Piece());
    }

    void burst(Room room, Vector2D at, Vector2D direction, Color color, int count, boolean parry) {
        if (this.room != room) {
            this.room = room;
            walls = room.getStaticEntities().stream().filter(Wall.class::isInstance).toArray(Wall[]::new);
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < Math.min(count, pool.length); i++) {
            Piece p = pool[next];
            next = (next + 1) % pool.length;
            // Break up the square across its whole face. Independent kicks avoid a hollow ring.
            double dx = rng.nextDouble(-1, 1), dy = rng.nextDouble(-1, 1);
            double speed = config.speed() * (parry ? .83 : 1);
            p.vx = (dx + direction.getX() * .64) * speed;
            p.vy = (dy + direction.getY() * .64) * speed;
            p.spin = i % 3 == 0 ? 0 : rng.nextDouble(-1, 1) * config.spin();
            p.angle = rng.nextDouble(-25, 25);
            p.life = p.remaining = config.life() * (i < 2 ? 1 : rng.nextDouble(.52, .78)) * (parry ? .72 : 1);
            p.size = config.size() * (i == 2 ? 1.53 : rng.nextDouble(.49, 1.06)) * (parry ? .67 : 1);
            p.ink = parry && i % 2 == 0 ? Color.WHITE : color;
            p.shape = rng.nextInt(X.length);
            p.canBounce = i < 2;
            double spread = rng.nextDouble(.26, .48);
            p.x = at.getX() + dx * spread;
            p.y = at.getY() + dy * spread;
            if (blocked(p.x, p.y, p.size)) {
                p.x = at.getX();
                p.y = at.getY();
            }
        }
    }

    private boolean blocked(double x, double y, double size) {
        double r = size * .76;
        for (Wall wall : walls) {
            double left = wall.getPosition().getX(), top = wall.getPosition().getY();
            if (x + r > left && x - r < left + wall.getCollisionWidth()
                    && y + r > top && y - r < top + wall.getCollisionHeight()) return true;
        }
        return false;
    }

    void advance(double dt) {
        double drag = Math.exp(-config.drag() * dt);
        for (Piece p : pool) {
            if (p.remaining <= 0) continue;
            p.remaining -= dt;
            double x = p.x + p.vx * dt, y = p.y + p.vy * dt;
            boolean hitX = blocked(x, p.y, p.size);
            if (!hitX) p.x = x;
            boolean hitY = blocked(p.x, y, p.size);
            if (!hitY) p.y = y;
            if (hitX || hitY) {
                double rebound = p.canBounce ? -.58 : 0;
                if (hitX) p.vx *= rebound;
                if (hitY) p.vy *= rebound;
                p.canBounce = false;
            }
            p.vx *= drag;
            p.vy *= drag;
            p.angle += p.spin * dt;
            p.spin *= drag;
        }
    }

    void draw(GraphicsContext g, WaveMask wave) {
        for (Piece p : pool) {
            if (p.remaining <= 0) continue;
            double f = p.remaining / p.life;
            double s = p.size * (f > .46 ? 1 : f > .20 ? .72 : .38);
            boolean slow = wave.contains(p.x, p.y);
            Color ink = p.ink;
            if (slow && ink == Color.RED) ink = Color.BLUE;
            if (slow && ink == Feedback.ORANGE) ink = Feedback.PURPLE;
            g.save();
            g.translate(p.x, p.y);
            g.rotate(Math.rint(p.angle / 12) * 12);
            g.setFill(ink);
            g.scale(s, s);
            g.fillPolygon(X[p.shape], Y[p.shape], X[p.shape].length);
            g.restore();
        }
    }

    void clear() {
        room = null;
        walls = null;
        for (Piece p : pool) p.remaining = 0;
    }

    int count() {
        int count = 0;
        for (Piece p : pool) if (p.remaining > 0) count++;
        return count;
    }
}
