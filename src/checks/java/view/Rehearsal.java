package view;

import app.GameLoop;
import audio.Cue;
import audio.Sound;
import config.FeedbackConfig;
import config.Profile;
import javafx.scene.canvas.Canvas;
import model.entities.enemies.MeleeEnemy;
import model.entities.enemies.ShooterEnemy;
import model.entities.obstacles.Spike;
import model.entities.obstacles.Wall;
import model.entities.projectiles.Bullet;
import model.game.Game;
import model.game.GameState;
import model.room.Room;
import model.utils.Vector2D;

/** Test-only blocking and input marks. Never inject a reward or an impact into the renderer. */
final class Rehearsal {
    enum Take {
        DASH, SLOW, KILL, PARRY, LAST, DOUBLE, TRIPLE, MULTI, PERFECT, REFLECT, SENDER, OVERKILL,
        BULLET, MELEE, SPIKES, BOSS, NORMAL
    }

    private static final Vector2D RIGHT = new Vector2D(1,0);
    private static final Vector2D UP_RIGHT = new Vector2D(1,-1).normalize();
    private final FeedbackConfig config;
    private final Profile profile;
    private final Sound sound;
    final Game game = new Game();
    final GameLoop loop;
    final Take take;
    private final Room room;
    private Vector2D aim;
    int tick;
    private int bossPose;

    Rehearsal(Take take, FeedbackConfig config, Profile profile, Sound sound) {
        this.config = config;
        this.profile = profile;
        this.sound = sound;
        this.take = take;
        loop = new GameLoop(game, config, profile, sound);
        game.startNewGame();
        loop.advance(0,0,0,false);
        room = game.getCurrentSession().getCurrentRoom();
        if (take == Take.NORMAL || take == Take.BOSS) return;
        setRoom();
        sound.resetRun();
    }

    private void setRoom() {
        room.getStaticEntities().removeIf(e -> !(e instanceof Wall) || (e.getPosition().getX() > 0
                && e.getPosition().getX() < 9 && e.getPosition().getY() > 0 && e.getPosition().getY() < 9));
        room.getEnemies().clear();
        room.getBullets().clear();
        var hero = room.getPlayer();
        hero.moveTo(new Vector2D(1.6,4.6));
        aim = RIGHT;
        switch (take) {
            case DASH, KILL, DOUBLE, TRIPLE, MULTI -> {
                aim = take == Take.TRIPLE ? new Vector2D(1,1).normalize() : UP_RIGHT;
                hero.moveTo(new Vector2D(3.13, take == Take.TRIPLE ? 3.04 : 6.26));
                int victims = switch (take) {
                    case KILL -> 1;
                    case DOUBLE -> 2;
                    case TRIPLE -> 3;
                    case MULTI -> 4;
                    default -> 0;
                };
                for (int i=0; i<victims; i++) {
                    double t = victims == 1 ? 2.26 : (victims == 4 ? .87 : 1.01) + (victims == 4 ? 2.16 : 2.34)*i/(victims-1);
                    if (victims == 3 && i == 1) t = 1.81;
                    double lateral = victims == 4 ? (i%2 == 0 ? -.38 : .38) : 0;
                    var at = hero.getPosition().add(aim.multiply(t)).add(new Vector2D(-aim.getY(),aim.getX()).multiply(lateral));
                    room.getEnemies().add(new MeleeEnemy(at,.7,.7));
                }
                block(6, take == Take.TRIPLE ? 2 : 6);
                block(1, take == Take.TRIPLE ? 6 : 2);
                gun(7.5,4.25,8);
            }
            case PERFECT -> {
                aim = UP_RIGHT;
                hero.moveTo(new Vector2D(3.4,5.7));
                block(2,2);
                block(5,6);
                gun(5.65,3.45,8);
            }
            case SENDER, LAST, PARRY, SLOW -> {
                block(2,2);
                block(5,6);
                gun(8.29,4.6,0);
                gun(2.4,1.1,10);
                if (take == Take.SLOW) {
                    hero.moveTo(new Vector2D(4.25,4.6));
                    shot(6.85,4.7);
                    aim = UP_RIGHT;
                }
            }
            case REFLECT -> {
                block(3,2);
                block(5,6);
                gun(1.4,1.5,10);
                room.getEnemies().add(new MeleeEnemy(new Vector2D(8.1,4.6),.7,.7));
                shot(5.45,4.7);
            }
            case OVERKILL -> {
                block(1,1);
                block(6,6);
                gun(7.9,1.4,10);
                shot(3.06,2.85).setLookDirection(0,1);
                shot(3.42,6.6).setLookDirection(0,-1);
                shot(6.48,4.52);
            }
            case BULLET, SPIKES, MELEE -> {
                hero.moveTo(new Vector2D(4.6,4.6));
                gun(7.7,1.3,8);
                aim = RIGHT.multiply(-1);
                if (take == Take.BULLET) {
                    var b = shot(2.3,4.7);
                    b.setLookDirection(1,0);
                } else if (take == Take.MELEE) {
                    room.getEnemies().add(new MeleeEnemy(new Vector2D(2.95,4.6),.7,.7));
                } else room.getStaticEntities().add(new Spike(new Vector2D(3,4.5),1,1));
            }
            default -> throw new IllegalStateException();
        }
        hero.setLookDirection(aim);
        for (var enemy : room.getEnemies())
            enemy.setLookDirection(hero.getCenter().subtract(enemy.getCenter()).normalize());
    }

    private void block(int x, int y) {
        for (int i=0; i<2; i++) for (int j=0; j<2; j++)
            room.getStaticEntities().add(new Wall(new Vector2D(x+i,y+j),1,1));
    }

    private void gun(double x, double y, double cooldown) {
        var gun = new ShooterEnemy(new Vector2D(x,y),.7,.7);
        gun.setShootingCooldownSeconds(cooldown);
        room.getEnemies().add(gun);
    }

    private Bullet shot(double x, double y) {
        var b = new Bullet(new Vector2D(x,y),.5,.5);
        b.setLookDirection(-1,0);
        room.getBullets().add(b);
        return b;
    }

    void step() {
        tick++;
        if (take == Take.BOSS) {
            int pose = Math.min(2,(int)(tick / (120*config.cuts().bossBeat())));
            if (pose == 2 && bossPose == 1) sound.accent(Cue.ROAR,0);
            bossPose = pose;
        } else if (take == Take.NORMAL) play();
        else if (take == Take.SLOW) {
            // Sidestep the shot, then let it fly past at normal speed. The second press is a tap.
            boolean dodge = tick > 60 && tick <= 124;
            boolean back = tick > 202 && tick <= 248;
            boolean slow = (tick > 66 && tick <= 198) || (tick > 288 && tick <= 298);
            loop.advance(1./120, dodge ? -1 : back ? 1 : 0, dodge ? 1 : 0, slow);
        } else {
            int action = switch (take) {
                case SENDER -> 95;
                case PARRY -> 108;
                case LAST -> 123;
                case OVERKILL -> 74;
                case BULLET, MELEE, SPIKES -> -1;
                default -> 59;
            };
            if (tick == action) game.dashAttack(aim);
            loop.advance(1./120, take == Take.SPIKES ? -1 : 0,0,take == Take.PARRY && tick >= 103);
        }
    }

    // Only ordinary controls, no edits to generated rooms or their actors.
    private void play() {
        var session = game.getCurrentSession();
        var r = session.getCurrentRoom();
        var player = r.getPlayer();
        var at = player.getCenter();
        double nearest = Double.POSITIVE_INFINITY;
        Vector2D direction = RIGHT;
        for (var e : r.getEnemies()) {
            double d = at.distanceTo(e.getCenter());
            if (d < nearest) {
                nearest = d;
                direction = e.getCenter().subtract(at).normalize();
            }
        }
        for (var b : r.getBullets()) {
            if (b.isEnemyBullet() && at.distanceTo(b.getCenter()) < Math.min(nearest,1.6)) {
                nearest = at.distanceTo(b.getCenter());
                direction = b.getLookDirection().multiply(-1);
            }
        }
        if (!loop.feedback().frozen() && game.getState() == GameState.PLAYING) {
            player.setLookDirection(direction);
            if (nearest < 2.94 && session.isDashReady()) game.dashAttack(direction);
        }
        double speed = nearest > 3 ? 1 : -.85;
        loop.advance(1./120,direction.getX()*speed,direction.getY()*speed, !session.isDashReady());
    }

    boolean finished() {
        if (take == Take.NORMAL && game.getState() == GameState.GAME_OVER
                && loop.feedback().deathAge > config.timing().deathScene() + .75) return true;
        return tick >= switch (take) {
            case NORMAL -> 1440;
            case LAST, SENDER -> 236;
            case PARRY -> 192;
            case SLOW -> 344;
            case BOSS -> (int) Math.ceil(480 * config.cuts().bossBeat());
            case BULLET, SPIKES, MELEE -> 112 + (int) Math.ceil(120 * config.timing().deathScene());
            default -> 146;
        };
    }

    void render(GameRenderer renderer, Canvas canvas) {
        if (take == Take.BOSS) renderer.boss(canvas, bossPose, profile.shake());
        else renderer.render(canvas.getGraphicsContext2D(),canvas,game,loop.feedback());
    }
}
