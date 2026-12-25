package view;

import app.GameLoop;
import audio.Sound;
import config.FeedbackConfig;
import config.Profile;
import input.InputHandler;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import model.entities.enemies.MeleeEnemy;
import model.entities.enemies.ShooterEnemy;
import model.entities.obstacles.Spike;
import model.entities.obstacles.Wall;
import model.entities.projectiles.Bullet;
import model.game.Game;
import model.game.GameState;
import model.utils.Vector2D;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.prefs.Preferences;

public final class VisualCheck {
    public static void main(String[] args) {
        Application.launch(Scenes.class);
    }

    public static final class Scenes extends Application {
        private final Game game = new Game();
        private final FeedbackConfig config = FeedbackConfig.load();
        private final Preferences preferences = Preferences.userRoot().node("visual-check");
        private Profile profile;
        private GameRenderer renderer;
        private GameLoop loop;
        private InputHandler input;
        private Canvas canvas;
        private Scene scene;

        @Override public void start(Stage stage) throws Exception {
            preferences.clear();
            profile = new Profile(config, preferences);
            Sound sound = new Sound(config.audio(), profile);
            renderer = new GameRenderer(profile);
            loop = new GameLoop(game, config, profile, sound);
            input = new InputHandler(game, renderer, loop, profile, sound);
            canvas = new Canvas(800, 800);
            var root = new StackPane(canvas);
            scene = new Scene(root);
            stage.setScene(scene);
            input.attachTo(scene, root, canvas, stage);
            checkOriginalTitle(shot("menu"), "menu", 72);
            canvas.setWidth(1080);
            canvas.setHeight(1080);
            checkOriginalTitle(shot("menu-1080"), "menu", 72);
            canvas.setWidth(800);
            canvas.setHeight(800);
            key(KeyCode.DOWN);
            key(KeyCode.ENTER);
            assert game.getState() == GameState.HELP;
            shot("help");
            key(KeyCode.LEFT);
            assert profile.volume() == .7;
            key(KeyCode.DOWN);
            key(KeyCode.DOWN);
            key(KeyCode.DOWN);
            key(KeyCode.ENTER);
            assert !profile.closeUps() && new Profile(config,preferences).flashes();
            assert !new Profile(config,preferences).closeUps();
            key(KeyCode.ENTER);
            key(KeyCode.DOWN);
            assert "BACK".equals(renderer.screens().focused(GameState.HELP).getCommand());
            shot("back");
            mouse(MouseButton.PRIMARY, true, 400, 735);
            assert game.getState() == GameState.MENU;
            key(KeyCode.UP);
            key(KeyCode.ENTER);
            assert game.getState() == GameState.PLAYING;
            tick(1);
            shot("room");
            key(KeyCode.ESCAPE);
            checkOriginalTitle(shot("pause"), "pause", 72);
            // The outer edges of the new full-size HELP must also be clickable.
            mouse(MouseButton.PRIMARY, true, 210, 405);
            assert game.getState() == GameState.HELP;
            key(KeyCode.ESCAPE);
            assert game.getState() == GameState.PAUSED;
            key(KeyCode.ESCAPE);
            assert game.getState() == GameState.PLAYING;
            var session = game.getCurrentSession();
            var room = session.getCurrentRoom();
            room.getStaticEntities().removeIf(e -> !(e instanceof Wall) || (e.getPosition().getX() > 0
                    && e.getPosition().getX() < 9 && e.getPosition().getY() > 0 && e.getPosition().getY() < 9));
            room.getEnemies().clear();
            var p = room.getPlayer();
            p.setPosition(new Vector2D(2, 4));
            room.getEnemies().add(new MeleeEnemy(new Vector2D(3.12, 4), .7, .7));
            var shooter = new ShooterEnemy(new Vector2D(6.6, 4), .7, .7);
            shooter.setShootingCooldownSeconds(1);
            room.getEnemies().add(shooter);
            Bullet b = new Bullet(new Vector2D(4.5, 4.1), .5, .5);
            b.setLookDirection(-1, 0);
            room.getBullets().add(b);
            mouse(MouseButton.SECONDARY, true, 600, 348);
            assert session.isSlowMotionRunning();
            tick(1);
            var slowIn = shot("slow-in");
            assert slowIn.getPixelReader().getArgb(120, 160) == 0xff669999;
            tick(5);
            var wave = shot("slow-wave");
            assert wave.getPixelReader().getArgb(630, 160) == 0xff669999;
            assert wave.getPixelReader().getArgb(120, 330) == 0xff3366cc;
            tick(53);
            assert shot("plan").getPixelReader().getArgb(120, 160) == 0xff3366cc;
            canvas.setWidth(480);
            canvas.setHeight(480);
            shot("plan-small");
            canvas.setWidth(800);
            canvas.setHeight(800);
            mouse(MouseButton.PRIMARY, true, 650, 348);
            tick(2);
            assert session.score() == 1;
            var contact = shot("hit");
            // With a horizontal dash, both sides of the original 0.7-tile square stay intact.
            int cx = (int) Math.round((p.getCenter().getX() + loop.feedback().shakeX()) * 80);
            int cy = (int) Math.round((p.getCenter().getY() + loop.feedback().shakeY()) * 80);
            assert contact.getPixelReader().getArgb(cx, cy - 25) == 0xff66cc99;
            assert contact.getPixelReader().getArgb(cx, cy + 25) == 0xff66cc99;
            for (int i = 0; i < 30 && b.isEnemyBullet(); i++) tick(1);
            assert !b.isEnemyBullet();
            shot("parry");
            mouse(MouseButton.SECONDARY, false, 650, 348);
            assert !session.isSlowMotionRunning();
            tick(11);
            shot("slow-out");
            tick(8);
            var dash = shot("dash");
            assert dash.getPixelReader().getArgb(120, 160) == 0xff669999;
            for (int i = 0; i < 100 && !session.isCleared(); i++) tick(1);
            assert session.isCleared() && loop.feedback().banner.equals("PERFECT");
            assert loop.feedback().killSites.size() == 2;
            var impact = shot("perfect-reflect");
            checkMonochrome(impact);
            tick(5);
            checkMonochrome(shot("perfect-reflect-zoom"));
            int holdTicks = (int) Math.ceil(config.perfect().stop() * 120);
            tick(holdTicks - 6);
            assert loop.feedback().monochrome();
            tick(1);
            assert !loop.feedback().monochrome();
            double captionLeft = config.perfect().stop() + config.cuts().perfectCaption() - holdTicks / 120.;
            assert Math.abs(loop.feedback().bannerTime - captionLeft) < 1e-8;
            tick(4);
            shot("perfect");
            for (int[] size : new int[][]{{1280,720}, {2560,1080}, {1080,2340}}) {
                canvas.setWidth(size[0]);
                canvas.setHeight(size[1]);
                shot("hud-" + size[0]);
            }
            canvas.setWidth(800);
            canvas.setHeight(800);
            for (int i = 0; i < 60 && session.getCurrentWave() == 1; i++) tick(1);
            assert session.getCurrentWave() == 2;
            var next = session.getCurrentRoom();
            var pos = next.getPlayer().getPosition();
            next.getBullets().add(new Bullet(pos, .5, .5));
            tick(38);
            assert game.getState() == GameState.GAME_OVER;
            tick(20);
            shot("death");
            tick((int) Math.ceil(120 * (config.timing().deathScene() - loop.feedback().deathAge)));
            assert !loop.feedback().showingDeath();
            checkOriginalTitle(shot("results"), "gameover", 96);
            key(KeyCode.R);
            tick(1);
            assert game.getState() == GameState.PLAYING && loop.feedback().death == null;
            game.getCurrentSession().getCurrentRoom().getBullets().add(
                    new Bullet(game.getCurrentSession().getCurrentRoom().getPlayer().getPosition(), .5, .5));
            tick(60);
            assert loop.feedback().showingDeath();
            key(KeyCode.R);
            tick(1);
            assert game.getState() == GameState.PLAYING && !loop.feedback().frozen();
            directPerfect();
            checkDigits();
            slowControls();
            System.out.println("JavaFX input, navigation, restart and snapshots passed");
            Platform.exit();
        }

        private void slowControls() throws Exception {
            key(KeyCode.R);
            var session = game.getCurrentSession();
            var room = session.getCurrentRoom();
            room.getStaticEntities().removeIf(e -> !(e instanceof Wall) || (e.getPosition().getX() > 0
                    && e.getPosition().getX() < 9 && e.getPosition().getY() > 0 && e.getPosition().getY() < 9));
            room.getEnemies().clear();
            var guard = new ShooterEnemy(new Vector2D(8,8), .7,.7);
            guard.setShootingCooldownSeconds(10);
            room.getEnemies().add(guard);
            room.getPlayer().moveTo(new Vector2D(3,3));
            tick(62);
            mouse(MouseButton.SECONDARY, true, 0, 0);
            mouse(MouseButton.SECONDARY, false, 0, 0);
            mouse(MouseButton.SECONDARY, true, 0, 0);
            tick(80);
            assert !session.isSlowMotionRunning() && loop.feedback().slowWave.coverage() == 0;
            mouse(MouseButton.SECONDARY, false, 0, 0);
            mouse(MouseButton.SECONDARY, true, 0, 0);
            mouse(MouseButton.PRIMARY, true, 0, 0);
            tick(9);
            var fx = loop.feedback();
            var centre = room.getPlayer().getCenter();
            assert centre.getX() < 1.65 && centre.getY() < 1.65;
            assert fx.slowWave.coverage() > .36 && fx.slowWave.coverage() < .39;
            var image = shot("slow-corner");
            assert image.getPixelReader().getArgb(160,285) == 0xff3366cc;
            assert image.getPixelReader().getArgb(620,520) == 0xff669999;
            profile.toggleFlashes();
            var reduced = shot("slow-reduced");
            profile.toggleFlashes();
            int bright = 0;
            // Sample the lower arc away from the white dash trail and HUD.
            for (int y=320; y<650; y++) {
                for (int x=90; x<650; x++) {
                    if ((image.getPixelReader().getArgb(x,y) & 255) > 230) bright++;
                    assert (reduced.getPixelReader().getArgb(x,y) & 255) <= 230;
                }
            }
            assert bright > 100;
            tick(15);
            assert fx.slowWave.coverage() == 1;
            assert shot("slow-full").getPixelReader().getArgb(790,790) == 0xff330033;
            key(KeyCode.M);
            assert profile.muted() && session.isSlowMotionRunning();
            key(KeyCode.M);
            key(KeyCode.ESCAPE);
            assert !session.isSlowMotionRunning() && fx.slowWave.coverage() == 0;
            mouse(MouseButton.SECONDARY, true, 0, 0);
            tick(150);
            key(KeyCode.ESCAPE);
            tick(80);
            assert !session.isSlowMotionRunning();
            mouse(MouseButton.SECONDARY, false, 0, 0);
            mouse(MouseButton.SECONDARY, true, 0, 0);
            tick(5);
            assert session.isSlowMotionRunning();
            key(KeyCode.R);
            assert !session.isSlowMotionRunning() && fx.slowWave.coverage() == 0;
            assert loop.feedback().slowWave.coverage() == 0;
            tick(1);
            mouse(MouseButton.SECONDARY, true, 0, 0);
            assert game.getCurrentSession().isSlowMotionRunning();
            var fresh = game.getCurrentSession().getCurrentRoom();
            fresh.getBullets().add(new Bullet(fresh.getPlayer().getPosition(),.5,.5));
            tick(66);
            assert game.getState() == GameState.GAME_OVER;
            assert !game.getCurrentSession().isSlowMotionRunning() && loop.feedback().slowWave.coverage() == 0;
        }

        private void directPerfect() throws Exception {
            var session = game.getCurrentSession();
            var room = session.getCurrentRoom();
            room.getStaticEntities().removeIf(e -> !(e instanceof Wall) || (e.getPosition().getX() > 0
                    && e.getPosition().getX() < 9 && e.getPosition().getY() > 0 && e.getPosition().getY() < 9));
            for (int x = 0; x < 2; x++) {
                for (int y = 0; y < 2; y++) {
                    room.getStaticEntities().add(new Wall(new Vector2D(2 + x, 2 + y), 1, 1));
                    room.getStaticEntities().add(new Wall(new Vector2D(5 + x, 6 + y), 1, 1));
                }
            }
            room.getStaticEntities().add(new Spike(new Vector2D(2, 7), 1, 1));
            room.getEnemies().clear();
            var target = new ShooterEnemy(new Vector2D(5.65, 3.45), .7, .7);
            target.setShootingCooldownSeconds(1);
            room.getEnemies().add(target);
            room.getPlayer().moveTo(new Vector2D(3.4, 5.7));
            tick(58);
            game.dashAttack(new Vector2D(1, -1));
            for (int i = 0; i < 12 && !room.getEnemies().isEmpty(); i++) tick(1);
            assert room.getEnemies().isEmpty() && room.getPlayer().isDashing();
            var impact = shot("perfect-impact");
            checkMonochrome(impact);
            var pixels = impact.getPixelReader();
            assert pixels.getArgb(230, 230) == 0xff000000;
            assert pixels.getArgb(464, 570) == 0xff000000;
            assert pixels.getArgb(440, 150) == 0xffffffff;
            var hero = room.getPlayer().getCenter();
            assert pixels.getArgb((int) (80 * hero.getX()), (int) (80 * hero.getY())) == 0xff000000;
            assert loop.feedback().killSites.getLast().distanceTo(target.getCenter()) == 0;
            tick(8);
            var camera = Camera.forFrame(room, loop.feedback());
            assert camera.scale() > 1.25 && camera.scale() < 1.4;
            int x = (int) (80 * (hero.getX() * camera.scale() + camera.x()));
            int y = (int) (80 * (hero.getY() * camera.scale() + camera.y()));
            var scatter = shot("perfect-scatter");
            checkMonochrome(scatter);
            assert scatter.getPixelReader().getArgb(x, y) == 0xff000000;
            var right = renderer.aim(canvas, game, x + 120, y);
            assert right.getX() > .99 && Math.abs(right.getY()) < .01;
            profile.shake(0);
            assert Camera.forFrame(room, loop.feedback()).equals(Camera.STILL);
            profile.shake(.7);
            tick((int) Math.ceil(config.perfect().stop() * 120) - 8);
            var restored = shot("perfect-return");
            assert restored.getPixelReader().getArgb(440, 150) == 0xff669999;
            assert Camera.forFrame(room, loop.feedback()).scale() == 1;
        }

        private void checkDigits() throws Exception {
            var sample = new Canvas(800, 300);
            var g = sample.getGraphicsContext2D();
            g.setFill(Color.web("#333333"));
            g.fillRect(0, 0, 800, 100);
            g.setFill(Color.web("#ff9933"));
            g.fillRect(0, 100, 800, 100);
            for (int i = 0; i < 10; i++) {
                Ink.number(g, i, 40 + i * 80, 50, 56, 76, Color.WHITE);
            }
            Ink.number(g, 100, 126, 150, 48, 155, Color.BLACK);
            Ink.number(g, 2869, 400, 150, 67, 355, Color.BLACK);
            Ink.number(g, 573, 674, 150, 56, 210, Color.BLACK);
            var config = game.getCurrentSession().getGameConfig();
            g.setFill(Color.web("#333333"));
            g.fillRect(0, 200, 800, 100);
            g.translate(0, 210);
            g.scale(80, 80);
            Hud.counters(g, config, 10, "123456", 78);
            var pixels = save(sample, "digits").getPixelReader();
            for (int i = 0; i < 10; i++) {
                int ink = 0;
                for (int y = 0; y < 100; y++) {
                    for (int x = i * 80; x < (i + 1) * 80; x++) {
                        if (pixels.getArgb(x, y) == 0xffffffff) ink++;
                    }
                }
                assert ink > 450 : "Missing or thin numeral " + i;
            }
            var small = new Canvas(480, 48);
            g = small.getGraphicsContext2D();
            g.setFill(Color.web("#333333"));
            g.fillRect(0, 0, 480, 48);
            g.scale(48, 48);
            Hud.counters(g, config, 10, Integer.toString(Integer.MAX_VALUE), 1234);
            var row = save(small, "digits-small").getPixelReader();
            for (int y = 0; y < 48; y++) {
                // Both gaps up to WAVE and the stamina bar must stay empty.
                for (int x : new int[]{0, 184, 192, 356}) {
                    assert row.getArgb(x, y) == 0xff333333;
                }
            }
        }

        private static void checkOriginalTitle(WritableImage frame, String name, int rows) throws Exception {
            var source = ImageIO.read(VisualCheck.class.getResource("/images/" + name + "/main.png"));
            var pixels = frame.getPixelReader();
            int background = source.getRGB(0, 0);
            for (int y = 0; y < rows; y++) {
                for (int x = 0; x < source.getWidth(); x++) {
                    int sx = (int) ((x + .5) * frame.getWidth() / source.getWidth());
                    int sy = (int) ((y + .5) * frame.getHeight() / source.getHeight());
                    assert pixels.getArgb(sx, sy) == source.getRGB(x, y);
                }
            }
            for (int y = 0; y < rows * frame.getHeight() / source.getHeight(); y++) {
                for (int x = 0; x < frame.getWidth(); x++) {
                    int argb = pixels.getArgb(x, y);
                    assert argb == background || argb == 0xff000000;
                }
            }
        }

        private static void checkMonochrome(WritableImage image) {
            var reader = image.getPixelReader();
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int rgb = reader.getArgb(x, y);
                    assert (rgb & 0xffff) == ((rgb >>> 8) & 0xffff);
                }
            }
        }

        private void tick(int frames) {
            for (int i = 0; i < frames; i++) input.update(1.0 / 120, canvas);
        }

        private void key(KeyCode code) {
            Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
            Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_RELEASED, "", "", code, false, false, false, false));
        }

        private void mouse(MouseButton button, boolean press, double x, double y) {
            Event.fireEvent(scene, new MouseEvent(press ? MouseEvent.MOUSE_PRESSED : MouseEvent.MOUSE_RELEASED,
                    x,y,x,y,button,1,false,false,false,false,false,false,false,false,false,false,null));
        }

        private WritableImage shot(String name) throws Exception {
            renderer.render(canvas.getGraphicsContext2D(), canvas, game, loop.feedback());
            return save(canvas, name);
        }

        static WritableImage save(Canvas canvas, String name) throws Exception {
            var image = canvas.snapshot(null, null);
            int w = (int) image.getWidth(), h = (int) image.getHeight();
            int[] pixels = new int[w * h];
            image.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), pixels, 0, w);
            var out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            out.setRGB(0, 0, w, h, pixels, 0, w);
            var file = new File("build/checks/" + name + ".png");
            file.getParentFile().mkdirs();
            ImageIO.write(out, "png", file);
            return image;
        }
    }
}
