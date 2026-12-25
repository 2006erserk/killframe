package view;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import model.entities.enemies.ShooterEnemy;
import model.entities.obstacles.Wall;
import model.entities.player.Player;
import model.entities.projectiles.Bullet;
import model.game.GameEvent;
import model.room.Room;
import model.utils.Vector2D;

import java.util.Map;

import static javafx.scene.paint.Color.*;
import static view.Brush.*;
import static view.RoomRenderer.orient;

/** Colour plates are a second pass over the real room. All distances are in room tiles. */
final class StrikeFrames {
    private final Map<String, Image> sprites;
    private final Image whiteHero;
    private static final Color SHADOW = Color.web("#164a3e");

    StrikeFrames(Map<String, Image> sprites) {
        this.sprites = sprites;
        whiteHero = PerfectImpact.silhouette(sprites.get(Player.class.getName()), PerfectImpact.InkMode.PAPER);
    }

    void draw(GraphicsContext g, Room room, Feedback fx, Camera camera) {
        int w = room.getWidth(), h = room.getHeight();
        var beat = fx.active();
        boolean volley = beat == Feedback.Beat.OVERKILL;
        boolean split = fx.phase() >= fx.config.cuts().split();
        g.setFill(BLACK);
        g.fillRect(0,0,w,h);
        g.setFill(switch (beat) {
            case DOUBLE -> fx.yellow;
            case TRIPLE -> fx.red;
            case MULTI -> fx.violet;
            default -> BLACK;
        });
        g.fillRect(1,1,w-2,h-2);
        g.save();
        g.beginPath();
        g.rect(1,1,w-2,h-2);
        g.clip();
        g.translate(camera.x(),camera.y());
        g.scale(camera.scale(),camera.scale());
        if (volley) {
            for (var p : fx.returns) slash(g,p.origin(),p.at(),.067,fx.mint);
            for (Bullet b : room.getBullets()) {
                if (!b.isEnemyBullet() && b.getSourceDash() == fx.returns.getFirst().dash())
                    slash(g,b.getTrailOrigin(),b.getCenter(),.11,WHITE);
            }
        } else {
            int drawnDash = -1;
            for (var c : fx.contacts) {
                var k = c.hit();
                if (k.reflected()) slash(g,k.origin(),k.contact(),.125,WHITE);
                else if (beat != Feedback.Beat.MULTI && k.dash() != drawnDash) {
                    drawnDash = k.dash();
                    var end = fx.dashLanding != null && k.origin().distanceTo(fx.dashOrigin) < 1e-8
                            ? fx.dashLanding : k.contact();
                    slash(g,k.origin(),end,.22,WHITE);
                }
            }
            for (int i = 0; i < fx.contacts.size(); i++) {
                split(g, fx.contacts.get(i).hit(), i, split || (beat == Feedback.Beat.DOUBLE && i == 0),
                        fx.config.cuts().chips());
            }
        }
        // Occlude cuts and fragments with actual solid tiles.
        g.setFill(volley ? SHADOW : BLACK);
        g.beginPath();
        for (var e : room.getStaticEntities()) {
            double x = e.getPosition().getX(), y = e.getPosition().getY();
            if (e instanceof Wall) {
                if (!volley || x > 0 && x < w-1 && y > 0 && y < h-1)
                    g.rect(x,y,e.getCollisionWidth(),e.getCollisionHeight());
            } else g.drawImage(sprites.get(e.getClass().getName()),x,y,1,1);
        }
        g.fill();
        if (!volley) {
            for (var e : room.getEnemies()) {
                g.save();
                orient(g,e.getCenter(),e.getLookDirection());
                double s = e.getCollisionWidth();
                g.setFill(WHITE);
                g.fillRect(-s/2-.025,-s/2-.025,s+.05,s+.05);
                g.drawImage(sprites.get(e.getClass().getName()),-s/2,-s/2,s,s);
                g.restore();
            }
        }
        var p = room.getPlayer();
        g.save();
        orient(g,p.getCenter(),fx.dashDirection == null ? p.getLookDirection() : fx.dashDirection);
        double size = p.getCollisionWidth();
        g.setFill(BLACK);
        g.fillRect(-size/2-.03,-size/2-.03,size+.06,size+.06);
        g.drawImage(volley ? sprites.get(Player.class.getName()) : whiteHero,-size/2,-size/2,size,size);
        g.restore();
        for (var b : room.getBullets()) {
            if (volley && b.isEnemyBullet()) continue;
            g.save();
            orient(g,b.getCenter(),b.getLookDirection());
            if (b.isEnemyBullet()) g.drawImage(sprites.get(Bullet.class.getName()),-.25,-.25,.5,.5);
            else CombatArt.RETURNED.centered(g,0,0,0,.53);
            g.restore();
        }
        g.restore();
        if (volley) {
            g.save();
            g.scale(w/1000.,(h-1)/1000.);
            rays(g,fx.mint);
            g.restore();
        } else {
            shape(g,BLACK,1,1,2.24,1,3.54,2.78);
            shape(g,BLACK,w-1,h-2,w-1,h-3.1,w-2.27,h-3.9);
            shape(g,BLACK,1,h-2.31,1,h-1.6,2.71,h-2.19);
            shape(g,WHITE,w-1.35,1,w-2.03,1,w-2.32,2.76);
        }
        Hud.caption(g,fx,w,h);
    }

    private static void split(GraphicsContext g, GameEvent.Kill k, int index, boolean apart, int chips) {
        g.save();
        orient(g,k.at(),k.direction());
        g.rotate(90);
        double side = .67 + index * .034;
        g.scale(side,side);
        chips(g,apart,chips,index);
        double gap = apart ? .12 : 0;
        double angle = Math.toDegrees(Math.atan2(k.facing().getY(),k.facing().getX())
                - Math.atan2(k.direction().getY(),k.direction().getX()));
        double lean = Math.sin(Math.toRadians(2 * angle)) * .14 + (index%2 == 0 ? -.09 : .10);
        g.save();
        g.translate(0,-gap);
        if (apart) g.rotate(-7);
        shape(g,BLACK,-.49,0,-.52,-.47+lean,.48,-.5-lean,.52,.02);
        g.restore();
        g.save();
        g.translate(0,gap);
        if (apart) g.rotate(7);
        shape(g,BLACK,-.49,-.02,.52,-.02,.48,.48-lean,-.45,.52+lean);
        g.restore();
        if (index%2 == 0) {
            shape(g,WHITE,-1.47,.05,-.72,-.08,-1.09,-.18,-.21,-.08,-.13,-.29,
                    .04,-.11,.26,-.46,.17,-.09,1.15,-.04,.1,.07,-.2,.37,-.13,.09,-.81,.16);
        } else {
            shape(g,WHITE,-1.21,.03,-.27,-.11,-.39,-.32,-.05,-.14,.04,-.43,.15,-.1,
                    .55,-.31,.32,-.07,1.26,.02,.22,.11,.39,.39,.02,.18,-.2,.41,-.14,.1);
        }
        g.restore();
    }

    private static final double[][] DEBRIS = {
            {-.54,-.74,17,.19},{.33,.75,-19,.23},{.7,-.43,12,.14},{-.8,.29,-8,.16},
            {-.34,.89,31,.1},{.12,-.86,-13,.17},{.76,.46,36,.12},{-.93,-.33,9,.12}
    };

    private static void chips(GraphicsContext g, boolean apart, int count, int index) {
        double d = apart ? 1.23 : .95;
        g.setFill(BLACK);
        for (int i = 0; i < Math.min(count,DEBRIS.length); i++) {
            double[] p = DEBRIS[(i+index)%DEBRIS.length];
            g.save();
            g.translate(p[0]*d, p[1]*d * (index%2 == 0 ? -1 : 1));
            g.rotate(p[2]);
            g.fillRect(-p[3]/2,-p[3]/2,p[3],p[3]);
            g.restore();
        }
    }

    private static void slash(GraphicsContext g, Vector2D start, Vector2D end, double thickness, Color ink) {
        var dir = end.subtract(start);
        if (dir.length() < .05) return;
        g.save();
        orient(g,start,dir);
        g.rotate(90);
        g.scale(dir.length(),thickness);
        shape(g,ink,0,0,.48,-.26,.36,-.55,.91,-.36,1,0,.82,.67,.5,.35,.58,.64);
        g.restore();
    }

    static void local(GraphicsContext g, Feedback fx, Map<String, Image> sprites) {
        if (fx.death != null || fx.contacts.isEmpty()) return;
        var last = fx.contacts.getLast();
        if (fx.realTime - last.time() > fx.config.cuts().local()) return;
        var hit = last.hit();
        if (hit.returned() && fx.frozen()) {
            g.save();
            orient(g,hit.at(),hit.facing());
            g.drawImage(sprites.get(ShooterEnemy.class.getName()),-.35,-.35,.70,.70);
            g.restore();
        }
        Color ink = switch (hit.streak()) {
            case 2 -> fx.yellow;
            case 3 -> fx.red;
            case 4 -> fx.violet;
            default -> null;
        };
        if (ink == null) return;
        for (var contact : fx.contacts) {
            var k = contact.hit();
            g.save();
            orient(g,k.at(),k.direction());
            g.rotate(90);
            shape(g,ink,-.73,.02,-.16,-.075,-.29,-.16,.65,-.04,.31,.06,.42,.13);
            g.restore();
        }
    }
}
