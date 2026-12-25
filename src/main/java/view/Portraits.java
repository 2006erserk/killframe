package view;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import model.entities.enemies.MeleeEnemy;
import model.entities.enemies.ShooterEnemy;
import model.entities.obstacles.Spike;
import model.entities.player.Player;
import model.entities.projectiles.Bullet;
import model.utils.Vector2D;

import java.util.Map;

import static javafx.scene.paint.Color.*;
import static view.Brush.*;

/** Close-ups use a 1000-unit square. Keep the two faces on their actual sides of the collision. */
final class Portraits {
    private final Image hero, bullet, red, orange, spikes;
    Portraits(Map<String, Image> sprites) {
        hero = sprites.get(Player.class.getName());
        bullet = sprites.get(Bullet.class.getName());
        red = sprites.get(MeleeEnemy.class.getName());
        orange = sprites.get(ShooterEnemy.class.getName());
        spikes = sprites.get(Spike.class.getName());
    }

    void draw(GraphicsContext g, Feedback fx, double size) {
        g.save();
        g.scale(size / 1000, size / 1000);
        g.setImageSmoothing(false);
        g.setFill(BLACK);
        g.fillRect(0, 0, 1000, 1000);
        g.save();
        switch (fx.active()) {
            case LAST -> duel(g, fx);
            case SENDER -> sender(g, fx);
            case DEATH -> death(g, fx);
            default -> throw new IllegalStateException("Missing close-up");
        }
        g.restore();
        if (fx.active() == Feedback.Beat.SENDER) {
            g.setFill(BLACK);
            g.fillRect(0,882,1000,118);
        }
        g.restore();
        if (fx.active() == Feedback.Beat.SENDER) Hud.caption(g, fx, size, size);
    }

    private static void flip(GraphicsContext g, boolean reverse) {
        if (reverse) {
            g.translate(1000, 0);
            g.scale(-1, 1);
        }
    }

    // Cut straight from the gap to contact. Keep the point of impact pinned to the frame.
    private static boolean contact(GraphicsContext g, Feedback fx, double x, double y) {
        if (fx.phase() < fx.config.cuts().split()) return false;
        double zoom = 1 + .18 * fx.profile.shake();
        g.translate(x, y);
        g.scale(zoom, zoom);
        g.translate(-x, -y);
        return true;
    }

    private static void strike(GraphicsContext g, Feedback fx, double x, double y) {
        g.save();
        g.translate(x,y);
        // One oversized drawing on the downbeat, then leave the two faces alone.
        boolean burst = fx.phase() < fx.config.cuts().split() + .22;
        double reach = burst ? 1 : .68;
        g.scale(reach,reach);
        shape(g,WHITE, -8,-41, -38,-222, -12,-173, -20,-302, 16,-112, -11,-140);
        shape(g,WHITE, 7,35, -20,210, -30,169, -73,285, -36,105, -25,143);
        if (burst) {
            shape(g,WHITE, -41,-71, -126,-151, -96,-144);
            shape(g,WHITE, 24,77, 104,162, 85,124);
        }
        // Keep the left point clear of the incoming projectile's eye.
        g.translate(13,0);
        g.scale(.74,1);
        spark(g,0,0,111,BLACK);
        spark(g,0,0,96,WHITE);
        g.restore();
    }

    private void duel(GraphicsContext g, Feedback fx) {
        flip(g, fx.danger.incoming().getX() > 0);
        boolean hit = contact(g, fx, 487, 502);
        rays(g, fx.mint);
        shape(g, Feedback.ORANGE, 780,0,849,0,720,192);
        g.save();
        g.translate(241, 476);
        g.rotate(8);
        g.drawImage(hero, -255,-255,510,510);
        g.restore();
        g.drawImage(bullet, 481, 222, 556, 556);
        sweat(g, 884, 394, .97);
        shape(g, WHITE, 550,0, 504,211, 597,141, 487,504, 550,201, 467,253, 523,0);
        shape(g, WHITE, 488,502, 443,811, 505,772, 413,1000, 394,1000, 457,838, 417,866);
        spark(g, 487, 502, hit ? 84 : 38, WHITE);
        shape(g, WHITE, 0,85,198,231,0,128);
        shape(g, WHITE, 1000,751,849,692,1000,788);
    }

    private static void sweat(GraphicsContext g, double x, double y, double s) {
        g.save();
        g.translate(x, y);
        g.scale(s,s);
        shape(g, WHITE, 5,-44,8,-39,8,-22,3,7,5,14,9,16,16,7,19,-8,24,-3,26,12,
                22,27,17,35,7,39,-2,38,-11,32,-14,22,-14,7,-10,-6,0,-28);
        g.restore();
    }

    private void sender(GraphicsContext g, Feedback fx) {
        flip(g, fx.sender.direction().getX() < 0);
        boolean hit = contact(g, fx, 350, 516);
        rays(g, Feedback.ORANGE);
        shape(g, WHITE, 0,426,149,466,102,431,241,480,228,551,0,615,78,564,0,573);
        g.save();
        g.translate(667,387);
        g.rotate(6);
        g.drawImage(orange,-303,-303,606,606);
        g.restore();
        CombatArt.RETURNED.centered(g,0,hit ? 246 : 177,516,238);
        if (hit) strike(g,fx,350,516);
        shape(g, WHITE, 1000,689,870,614,1000,742);
        shape(g, WHITE, 1000,109,731,228,1000,68);
    }

    private void death(GraphicsContext g, Feedback fx) {
        var d = fx.death;
        Vector2D offset = d.source().subtract(d.at());
        flip(g, offset.getX() > 0);
        double y = 554 + Math.clamp(offset.getY() * 185, -115, 115);
        double half = 355, cx = 645, cy = 421, tilt = 8;
        // Intersection with the tilted left edge at the attacker's actual height.
        double angle = Math.toRadians(tilt);
        double edge = cx - (half + (y - cy) * Math.sin(angle)) / Math.cos(angle);
        boolean hit = contact(g, fx, edge, y);
        rays(g, WHITE);
        g.save();
        g.translate(cx,cy);
        g.rotate(tilt);
        g.drawImage(hero,-half,-half,2*half,2*half);
        g.restore();
        Image culprit = switch (d.cause()) {
            case BULLET -> bullet;
            case SHOOTER -> orange;
            case MELEE -> red;
            case SPIKES -> spikes;
        };
        g.save();
        g.translate(edge - (hit ? 94 : 144), y);
        g.rotate(-9);
        if (culprit == spikes)
            shape(g,BLACK,-105,-101,-8,-108,104,-102,108,48,100,106,-108,103);
        g.drawImage(culprit,-104,-104,208,208);
        g.restore();
        if (hit) strike(g,fx,edge,y);
        else {
            pen(g, WHITE, 12, 63,y-148,30,y-182);
            pen(g, WHITE, 12, 97,y-158,67,y-213);
        }
        shape(g, WHITE, 1000,819,833,753,1000,861);
    }

    // Gallery only. No boss entity or special room in the game.
    void boss(GraphicsContext g, int pose, double shake) {
        g.save();
        g.setImageSmoothing(false);
        g.setFill(Color.web("#669999"));
        g.fillRect(0,0,1000,1000);
        double size = pose == 0 ? 82 : pose == 1 ? 164 : 913;
        g.translate(588 + (pose == 2 ? 18 * shake : 0),pose == 2 ? 327-27*shake : 389);
        g.rotate(pose == 2 ? 12 : 5);
        if (pose < 2) g.drawImage(red,-size/2,-size/2,size,size);
        else {
            g.setFill(Color.RED);
            g.fillRect(-size/2,-size/2,size,size);
            g.drawImage(red,28,102,154,108,-456,-189,913,640);
        }
        g.restore();
        if (pose == 2) rays(g, WHITE);
        g.setFill(BLACK);
        g.fillRect(60,796,113,113);
        g.drawImage(hero,66,802,101,101);
    }
}
