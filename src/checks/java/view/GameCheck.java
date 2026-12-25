package view;

import app.GameLoop;
import audio.AudioCheck;
import audio.Sound;
import config.FeedbackConfig;
import config.Profile;
import model.entities.enemies.MeleeEnemy;
import model.entities.enemies.ShooterEnemy;
import model.entities.obstacles.Spike;
import model.entities.obstacles.Wall;
import model.entities.projectiles.Bullet;
import model.game.Game;
import model.game.GameEvent;
import model.game.GameSession;
import model.game.GameState;
import model.room.Room;
import model.utils.Vector2D;

import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

public final class GameCheck {
    private static final Vector2D RIGHT = new Vector2D(1, 0);
    private final FeedbackConfig config = FeedbackConfig.load();
    private final Preferences prefs = Preferences.userRoot().node("game-check");
    private final Game game = new Game();
    private final List<GameEvent> events = new ArrayList<>();
    private GameSession s;
    private Room room;

    public static void main(String[] args) throws Exception {
        GameCheck check = new GameCheck();
        check.prefs.clear();
        check.preview();
        check.parry();
        check.streak();
        check.buffer();
        check.timing();
        check.impactDrawings();
        check.perfectTiming();
        check.perfectCamera();
        check.multiHit();
        check.exhaustion();
        check.slowInputs();
        check.slowClocks();
        check.death();
        check.projectileFacts();
        check.latePerfect();
        check.priority();
        check.frameRates();
        AudioCheck.run(check.config, check.prefs);
        System.out.println("Game model, clocks, feedback, controls and mixer checks passed");
    }

    private void start() {
        game.startNewGame();
        s = game.getCurrentSession();
        room = s.getCurrentRoom();
        room.getStaticEntities().clear();
        room.getEnemies().clear();
        room.getPlayer().setPosition(new Vector2D(2, 4));
        events.clear();
        s.update(0, 0, .49);
    }

    private void tick(int frames) {
        for (int i = 0; i < frames; i++) {
            game.update(0, 0, .01);
            s.drainEvents(events::add);
        }
    }

    private ShooterEnemy shooter(double x, double y) {
        var e = new ShooterEnemy(new Vector2D(x, y), .7, .7);
        e.setShootingCooldownSeconds(20);
        room.getEnemies().add(e);
        return e;
    }

    private Bullet incoming(double x) {
        var b = new Bullet(new Vector2D(x, 4.1), .5, .5);
        b.setLookDirection(-1, 0);
        room.getBullets().add(b);
        return b;
    }

    private void preview() {
        for (int i = 0; i < 24; i++) {
            start();
            shooter(7, 7);
            room.getStaticEntities().add(new Wall(new Vector2D(4, 4), 1, 1));
            var p = room.getPlayer();
            p.setLookDirection(Math.cos(i * Math.PI / 12), Math.sin(i * Math.PI / 12));
            Vector2D start = p.getPosition();
            Vector2D end = s.dashEndpoint(p.getLookDirection());
            assert p.getPosition() == start;
            if (i == 0) assert Math.abs(end.getX() - 3.3) < 1e-6;
            game.dashAttack();
            tick(8);
            assert p.getPosition().distanceTo(end) < 1e-7;
            assert p.getCollisionWidth() == .7 && p.getCollisionHeight() == .7;
        }
    }

    private void parry() {
        start();
        room.getEnemies().add(new MeleeEnemy(new Vector2D(3, 4), .7, .7));
        shooter(6.6, 4);
        Bullet b = incoming(4.5);
        s.setSlowMotionActive(true);
        game.dashAttack();
        tick(8);
        assert !b.isEnemyBullet() && b.getLookDirection().distanceTo(RIGHT) < 1e-8;
        assert !room.getPlayer().isDashing() && s.score() == 1;
        s.setSlowMotionActive(false);
        for (int i = 0; i < 100 && !s.isCleared(); i++) tick(1);
        assert events.stream().filter(GameEvent.Parry.class::isInstance).count() == 1;
        assert events.contains(new GameEvent.Cleared(true));
        assert events.stream().anyMatch(e -> e instanceof GameEvent.Kill k && k.reflected() && k.points() == 6);
        assert s.score() == 8 && s.getCombo().multiplier() == 2;
        tick(22);
        assert s.getCurrentWave() == 2 && s.getCombo().streak() == 0 && s.isDashReady();

        start();
        shooter(3.1, 4);
        Bullet close = incoming(2.83);
        game.dashAttack();
        tick(9);
        assert !close.isEnemyBullet();
        assert events.stream().filter(GameEvent.Kill.class::isInstance).count() == 1;
    }

    private void streak() {
        start();
        for (int i = 0; i < 4; i++) shooter(3 + .55 * i, 4);
        shooter(7, 7);
        game.dashAttack();
        tick(9);
        assert s.getCombo().streak() == 4 && s.score() == 20;
        tick(160);
        assert s.getCombo().multiplier() == 1 && s.getCombo().streak() == 0;
        room.getEnemies().getFirst().setPosition(new Vector2D(6, 4));
        game.dashAttack();
        tick(8);
        assert events.contains(new GameEvent.Cleared(false));
    }

    private void buffer() {
        for (int delay : new int[]{40, 93, 95}) {
            start();
            shooter(7, 7);
            game.dashAttack();
            tick(delay);
            game.dashAttack();
            room.getPlayer().setLookDirection(-1, 0);
            if (delay == 95) {
                game.pause();
                game.resume();
            }
            tick(140);
            assert events.stream().filter(GameEvent.Dash.class::isInstance).count() == (delay == 93 ? 2 : 1);
            assert room.getPlayer().getPosition().getX() == (delay == 93 ? 7 : 4.5);
        }
    }

    private void timing() {
        start();
        shooter(8, 8);
        Profile profile = new Profile(config, prefs);
        Sound sound = new Sound(config.audio(), profile);
        GameLoop loop = new GameLoop(game, config, profile, sound);
        loop.advance(.02, 0, 0, true);
        Feedback fx = loop.feedback();
        var at = room.getPlayer().getCenter();
        fx.accept(new GameEvent.Parry(at, RIGHT));
        double stamina = room.getPlayer().getStamina();
        loop.advance(.03, 1, 0, true);
        fx.accept(new GameEvent.Parry(at, RIGHT));
        game.dashAttack();
        loop.advance(config.parry().stop() - .003, 1, 0, true);
        assert fx.frozen() && s.isSlowMotionRunning() && room.getPlayer().getStamina() == stamina;
        assert room.getPlayer().getCenter().distanceTo(at) == 0;
        loop.advance(.009, 0, 0, true);
        assert !fx.frozen() && room.getPlayer().isDashing() && s.isSlowMotionRunning();
        for (int i = 0; i < 150; i++) loop.advance(.01, 0, 0, true);
        assert !room.getPlayer().isDashing() && s.isDashReady();
        assert fx.dashStart == null && fx.dashEnd == null && fx.dashDirection == null && fx.trailLife == 0;
        assert fx.flashes.isEmpty() && fx.bannerTime == 0;
        assert fx.shakeX() == 0 && fx.shakeY() == 0 && fx.pieces.count() == 0;
        for (int i = 0; i < 30; i++) fx.accept(new GameEvent.Parry(at, RIGHT));
        assert fx.pieces.count() == config.particles().limit();
        profile.shake(0);
        assert fx.shakeX() == 0;
        game.startNewGame();
        loop.advance(.01, 0, 0, false);
        assert loop.feedback() != fx && loop.feedback().pieces.count() == 0 && !loop.feedback().frozen();
        profile.record(413);
        profile.record(17);
        assert new Profile(config, prefs).best() == 413;
    }

    private void impactDrawings() {
        start();
        var profile = new Profile(config, prefs);
        var fx = new Feedback(s, config, profile, new Sound(config.audio(), profile));
        Vector2D at = room.getPlayer().getCenter();
        fx.accept(new GameEvent.Dash(at, RIGHT));
        fx.accept(new GameEvent.Land(at, RIGHT));
        assert !fx.frozen() && fx.flashes.isEmpty() && fx.pieces.count() == 0;
        assert fx.shakeX() == 0 && fx.shakeY() == 0;
        fx.advanceScene(s.getGameConfig().getPlayerDashTrailDurationSeconds() + .01);
        assert fx.dashStart == null;

        s.setSlowMotionActive(true);
        fx.accept(new GameEvent.Kill(at, RIGHT, false, false, 1, 1));
        int ordinary = fx.pieces.count();
        assert ordinary >= 6 && ordinary <= 12 && fx.bannerTime == 0;
        assert fx.flashes.getFirst().drawing() == Feedback.Drawing.POP;
        fx.advanceReal(config.timing().flash());
        assert fx.flashes.isEmpty() && fx.pieces.count() == ordinary;
        fx.accept(new GameEvent.Kill(at, RIGHT, true, false, 2, 4));
        assert fx.pieces.count() > 2 * ordinary && fx.banner.equals("DOUBLE KILL");
        assert fx.flashes.getFirst().width() > config.kill().width();
        fx.accept(new GameEvent.Kill(at, RIGHT, false, true, 3, 9));
        assert fx.flashes.getLast().drawing() == Feedback.Drawing.SMASH && fx.banner.equals("TRIPLE KILL");
        fx.accept(new GameEvent.NextWave());
        assert fx.flashes.isEmpty() && fx.pieces.count() == 0;
        profile.shake(0);
        profile.mute(true);
        if (profile.flashes()) profile.toggleFlashes();
        fx = new Feedback(s, config, profile, new Sound(config.audio(), profile));
        fx.accept(new GameEvent.Parry(at, RIGHT));
        assert fx.flashes.isEmpty() && fx.shakeX() == 0 && fx.shakeY() == 0;
        assert fx.pieces.count() > 0 && fx.frozen() && fx.banner.equals("PARRY");
        fx.advanceReal(config.timing().banner());
        assert fx.bannerTime == 0 && !fx.frozen();
        profile.toggleFlashes();
        profile.mute(false);
    }

    private void perfectTiming() {
        var profile = new Profile(config, prefs);
        for (boolean flashes : new boolean[]{true, false}) {
            if (flashes != profile.flashes()) profile.toggleFlashes();
            start();
            shooter(3.12, 4);
            var loop = new GameLoop(game, config, profile, new Sound(config.audio(), profile));
            game.dashAttack(RIGHT);
            for (int i = 0; i < 10 && !room.getEnemies().isEmpty(); i++) loop.advance(.008, 0, 0, true);
            Feedback fx = loop.feedback();
            assert fx.killSites.size() == 1 && room.getPlayer().isDashing() && !s.isCleared();
            assert fx.monochrome() == flashes && fx.banner.equals("PERFECT");
            int whiteFrames = (int) Math.ceil(60 * config.perfect().stop());
            int totalFrames = (int) Math.ceil(60 * (config.perfect().stop() + config.cuts().perfectCaption()));
            for (int i = 1; i <= totalFrames; i++) {
                loop.advance(1.0 / 60, 0, 0, true);
                assert fx.monochrome() == (flashes && i < whiteFrames);
                assert (fx.bannerTime > 0) == (i < totalFrames);
            }
            assert s.getCurrentWave() == 2 && fx.killSites.isEmpty();
        }
        profile.toggleFlashes();

        // An early kill followed by a fatal landing must not be celebrated.
        start();
        shooter(3.12, 4);
        room.getStaticEntities().add(new Spike(new Vector2D(5, 4), 1, 1));
        game.dashAttack(RIGHT);
        tick(10);
        assert s.isGameOver() && events.stream().noneMatch(GameEvent.PerfectHit.class::isInstance);
    }

    private void perfectCamera() {
        start();
        room.getPlayer().moveTo(new Vector2D(4, 4));
        Profile profile = new Profile(config, prefs);
        double previous = profile.shake();
        profile.shake(1);
        Feedback fx = new Feedback(s, config, profile, new Sound(config.audio(), profile));
        Vector2D hit = new Vector2D(8.6, 8.6);
        fx.accept(new GameEvent.Kill(hit, RIGHT, true, true, 1, 3));
        fx.accept(new GameEvent.Cleared(true));
        assert Camera.forFrame(room, fx).equals(Camera.STILL);
        fx.advanceReal(.017);
        double first = Camera.forFrame(room, fx).scale();
        fx.advanceReal(.017);
        Camera close = Camera.forFrame(room, fx);
        assert first > 1 && close.scale() > first;
        var hero = room.getPlayer().getCenter();
        assert hero.getX() * close.scale() + close.x() >= 1.35;
        assert hit.getX() * close.scale() + close.x() <= 8.65;
        assert hit.getY() * close.scale() + close.y() <= 8.65;
        fx.advanceReal(.08);
        assert Camera.forFrame(room, fx).equals(close);
        room.getPlayer().moveTo(new Vector2D(1.05, 1.05));
        Camera wide = Camera.forFrame(room, fx);
        assert wide.scale() < close.scale();
        assert room.getPlayer().getCenter().getX() * wide.scale() + wide.x() > 1.349;
        assert hit.getX() * wide.scale() + wide.x() < 8.651;
        profile.shake(previous);
    }

    private void multiHit() {
        start();
        for (int i = 0; i < 4; i++) shooter(3 + .55 * i, 4);
        var profile = new Profile(config, prefs);
        var loop = new GameLoop(game, config, profile, new Sound(config.audio(), profile));
        game.dashAttack();
        int elapsedMillis = 0;
        double limit = 12 + 1000 * (config.timing().stopBudget() + s.getGameConfig().getPlayerDashDurationSeconds());
        while (!s.isCleared() && elapsedMillis++ < limit) loop.advance(.001, 0, 0, false);
        assert s.isCleared() && loop.feedback().banner.equals("PERFECT");
        assert elapsedMillis <= limit;
        for (int i = 0; i < 40; i++) loop.advance(.01, 0, 0, false);
        assert s.getCurrentWave() == 2;
        loop.feedback().accept(new GameEvent.Parry(room.getPlayer().getCenter(), RIGHT));
        assert loop.feedback().banner.equals("PARRY");
    }

    private void slowInputs() {
        start();
        shooter(8,8);
        var player = room.getPlayer();
        double initial = player.getStamina();
        for (int i = 0; i < 200; i++) {
            s.setSlowMotionActive(true);
            tick(1);
        }
        assert Math.abs(player.getStamina() - (initial - 2)) < 1e-8;
        s.setSlowMotionActive(false);
        s.setSlowMotionActive(false);
        tick(1);
        assert slowEvents().equals(List.of(true, false));
        assert Math.abs(player.getStamina() - (initial - 1.99)) < 1e-8;

        for (int wait : new int[]{649,650}) {
            start();
            shooter(8,8);
            s.setSlowMotionActive(true);
            tick(6);
            s.setSlowMotionActive(false);
            for (int click = 0; click < 10; click++) {
                tick(5);
                s.setSlowMotionActive(true);
                s.setSlowMotionActive(false);
            }
            assert slowEvents().equals(List.of(true, false));
            assert room.getPlayer().getStamina() == initial;
            s.update(0,0,(wait - 500) / 1000.);
            s.setSlowMotionActive(true);
            assert s.isSlowMotionRunning() == (wait == 650);
            tick(10);
            s.setSlowMotionActive(true);
            assert s.isSlowMotionRunning() == (wait == 650);
            if (wait == 649) {
                s.setSlowMotionActive(false);
                s.setSlowMotionActive(true);
            }
            assert slowEvents().equals(List.of(true, false, true));
        }
        start();
        shooter(8,8);
        room.getPlayer().setStamina(0);
        s.setSlowMotionActive(true);
        tick(100);
        s.setSlowMotionActive(true);
        assert !s.isSlowMotionRunning() && slowEvents().isEmpty();
        s.setSlowMotionActive(false);
        s.setSlowMotionActive(true);
        assert s.isSlowMotionRunning();
        s.setSlowMotionActive(false);
        s.startNextWave();
        s.setSlowMotionActive(true);
        assert !s.isSlowMotionRunning() && slowEvents().equals(List.of(true,false));
    }

    private List<Boolean> slowEvents() {
        s.drainEvents(events::add);
        return events.stream().filter(GameEvent.Slow.class::isInstance)
                .map(e -> ((GameEvent.Slow)e).active()).toList();
    }

    private void slowClocks() {
        var profile = new Profile(config,prefs);
        for (int fps : new int[]{30,60,144}) {
            start();
            shooter(8,8);
            var loop = new GameLoop(game,config,profile,new Sound(config.audio(),profile));
            loop.slowButton(true);
            var fx = loop.feedback();
            var bullet = incoming(7);
            double x = bullet.getPosition().getX();
            for (int i=0; i<fps; i++) {
                loop.advance(1./fps,0,0,true);
                assert Math.abs(fx.slowWave.coverage() - Math.min(1, (i+1) / (fps*.2))) < 1e-8;
            }
            assert Math.abs((x - bullet.getPosition().getX()) - 2.5) < .04;
            loop.slowButton(false);
            for (int i=0; i<fps*.15; i++) {
                loop.advance(1./fps,0,0);
                assert Math.abs(fx.slowWave.coverage() - Math.max(0,1 - (i+1)/(fps*.15))) < 1e-8;
            }
            assert !s.isSlowMotionRunning();
        }

        start();
        shooter(8,8);
        var loop = new GameLoop(game,config,profile,new Sound(config.audio(),profile));
        loop.slowButton(true);
        var fx = loop.feedback();
        loop.advance(.08,0,0);
        assert Math.abs(fx.slowWave.coverage() - .4) < 1e-8;
        fx.accept(new GameEvent.Parry(room.getPlayer().getCenter(), RIGHT));
        loop.slowButton(false);
        assert fx.frozen() && !s.isSlowMotionRunning();
        loop.advance(.03,0,0);
        assert Math.abs(fx.slowWave.coverage() - .2) < 1e-8;
        loop.advance(.03,0,0);
        assert fx.slowWave.coverage() == 0;
        loop.advance(.59,0,0);
        fx.accept(new GameEvent.Parry(room.getPlayer().getCenter(), RIGHT));
        loop.slowButton(true);
        loop.advance(.09,0,0,true);
        assert !s.isSlowMotionRunning() && fx.slowWave.coverage() == 0;
        loop.slowButton(false);
        loop.slowButton(true);
        assert s.isSlowMotionRunning();
        loop.advance(.07,0,0);
        game.pause();
        loop.advance(2,0,0);
        assert !s.isSlowMotionRunning() && fx.slowWave.coverage() == 0;
        game.resume();
        loop.advance(.649,0,0);
        loop.slowButton(true);
        assert !s.isSlowMotionRunning();
        loop.slowButton(false);
        loop.advance(.001,0,0,true);
        assert !s.isSlowMotionRunning();
        loop.slowButton(false);
        loop.slowButton(true);
        assert s.isSlowMotionRunning();
        loop.advance(.08,0,0);
        s.startNextWave();
        loop.advance(.12,0,0,true);
        assert s.isSlowMotionRunning() && fx.slowWave.coverage() == 1;
        game.returnToMenu();
        loop.syncState();
        assert !s.isSlowMotionRunning() && fx.slowWave.coverage() == 0;
        assert loop.feedback() == null;
    }

    private void exhaustion() {
        start();
        shooter(8, 8);
        room.getPlayer().setStamina(.045);
        s.setSlowMotionActive(true);
        tick(10);
        assert !s.isSlowMotionRunning();
        assert events.stream().filter(GameEvent.Slow.class::isInstance).count() == 2;
        for (int i=0; i<1100; i++) {
            s.setSlowMotionActive(true);
            tick(1);
        }
        assert room.getPlayer().getStamina() == s.getGameConfig().getPlayerMaxStamina();
        assert !s.isSlowMotionRunning() && slowEvents().equals(List.of(true,false));
        s.setSlowMotionActive(false);
        s.setSlowMotionActive(true);
        assert s.isSlowMotionRunning() && slowEvents().equals(List.of(true,false,true));
    }

    private void death() {
        for (GameEvent.Cause cause : GameEvent.Cause.values()) {
            start();
            Vector2D pos = room.getPlayer().getPosition();
            switch (cause) {
                case BULLET -> incoming(2.2);
                case MELEE -> room.getEnemies().add(new MeleeEnemy(pos, .7, .7));
                case SHOOTER -> shooter(2, 4);
                case SPIKES -> room.getStaticEntities().add(new Spike(pos, 1, 1));
            }
            tick(4);
            assert game.getState() == GameState.GAME_OVER;
            assert events.stream().filter(e -> e instanceof GameEvent.Death d && d.cause() == cause).count() == 1;
        }
    }

    private void projectileFacts() {
        for (int target = 0; target < 4; target++) {
            start();
            var sender = shooter(7, 7);
            var victim = switch (target) {
                case 0 -> sender;
                case 1 -> shooter(6, 4);
                case 2 -> new MeleeEnemy(new Vector2D(6, 4), .7, .7);
                default -> null;
            };
            if (target == 2) room.getEnemies().add(victim);
            if (target == 0) sender.moveTo(new Vector2D(6,4));
            if (target == 3) room.getStaticEntities().add(new Wall(new Vector2D(5,4),1,1));
            var b = new Bullet(new Vector2D(4.5,4.1), .5, .5, sender);
            b.setLookDirection(-1,0);
            room.getBullets().add(b);
            game.dashAttack(RIGHT);
            for (int i=0; i<80 && !room.getBullets().isEmpty(); i++) tick(1);
            assert room.getBullets().isEmpty();
            var kills = events.stream().filter(GameEvent.Kill.class::isInstance).map(GameEvent.Kill.class::cast).toList();
            assert kills.size() == (target == 3 ? 0 : 1);
            if (target != 3) {
                var k = kills.getFirst();
                assert k.reflected() && k.returned() == (target == 0);
                assert k.shooter() == (target != 2);
                assert k.origin().distanceTo(b.getTrailOrigin()) == 0;
                assert k.contact().getX() > k.origin().getX() && k.dash() == 1;
            }
        }
        // Exactly the same bullet can be urgent in real time, yet harmless during slow motion.
        for (int test = 0; test < 6; test++) {
            start();
            shooter(7,7);
            var b = incoming(test == 1 ? 4.4 : 3.03);
            if (test == 2) b.setPosition(new Vector2D(3.03,4.71));
            if (test == 3) room.getStaticEntities().add(new Wall(new Vector2D(2.78,4),.15,1));
            if (test == 4) s.setSlowMotionActive(true);
            if (test == 5) b.setLookDirection(1,0);
            game.dashAttack(RIGHT);
            tick(8);
            boolean urgent = b.timeToPlayer() <= config.cuts().danger();
            assert urgent == (test == 0) : test + " " + b.timeToPlayer();
            if (test == 4) assert Math.abs(b.timeToPlayer() - .132) < 1e-8;
            if (test == 2 || test == 3) assert b.isEnemyBullet();
        }
        // The near miss never awards LAST to another bullet hit by this very dash.
        start();
        shooter(7,7);
        incoming(2.94).setPosition(new Vector2D(2.94,4.71));
        incoming(4.1);
        game.dashAttack(RIGHT);
        var profile = new Profile(config,prefs);
        var loop = new GameLoop(game,config,profile,new Sound(config.audio(),profile));
        for (int i=0; i<35; i++) loop.advance(.01,0,0,false);
        assert loop.feedback().danger == null && loop.feedback().returns.size() == 1;

        var fx = new Feedback(s,config,profile,new Sound(config.audio(),profile));
        var at = room.getPlayer().getCenter();
        for (int i=0; i<3; i++) {
            fx.accept(new GameEvent.Dash(at,RIGHT));
            fx.accept(new GameEvent.Parry(at, RIGHT, RIGHT.multiply(-1), at, .02, i+1, 1));
            assert (fx.active() == Feedback.Beat.LAST) == (i != 1);
            fx.advanceReal(i == 0 ? 1.1 : config.cuts().lastCooldown());
            fx.accept(new GameEvent.Land(at, RIGHT));
        }
    }

    private void latePerfect() {
        for (boolean cancel : new boolean[]{true,false}) {
            start();
            shooter(3.07,4);
            shooter(8.29,4);
            room.getStaticEntities().add(new Wall(new Vector2D(9,4),1,1));
            incoming(3.51);
            s.setSlowMotionActive(true);
            game.dashAttack(RIGHT);
            tick(112);
            assert !s.isCleared();
            if (cancel) game.dashAttack(new Vector2D(0,1));
            for (int t = 0; t < 140 && !s.isCleared() && !room.getBullets().isEmpty(); t++) tick(1);
            assert s.isCleared() && s.getCombo().streak() == 1;
            assert events.contains(new GameEvent.Cleared(!cancel));
        }
    }

    private void priority() {
        for (int count = 2; count <= 5; count++) {
            start();
            for (int i = 0; i < count; i++) shooter(2.91,4);
            shooter(8,7);
            var profile = new Profile(config,prefs);
            var loop = new GameLoop(game,config,profile,new Sound(config.audio(),profile));
            game.dashAttack(RIGHT);
            loop.advance(.02,0,0,false);
            var fx = loop.feedback();
            assert s.getCombo().streak() == count && fx.killSites.size() == count;
            int frames = 0;
            Feedback.Beat previous = Feedback.Beat.NONE;
            for (int i=0; i<55; i++) {
                loop.advance(.008,0,0,false);
                if (previous != fx.active() && fx.active() != Feedback.Beat.NONE) frames++;
                previous = fx.active();
            }
            assert frames == 1 && fx.streak == count;
            assert fx.banner.equals(count == 2 ? "DOUBLE KILL" : count == 3 ? "TRIPLE KILL" : "MULTI KILL");
        }
        start();
        for (int i=0; i<4; i++) shooter(3,4);
        var profile = new Profile(config,prefs);
        var loop = new GameLoop(game,config,profile,new Sound(config.audio(),profile));
        game.dashAttack(RIGHT);
        loop.advance(.02,0,0,false);
        var fx = loop.feedback();
        assert fx.active() == Feedback.Beat.PERFECT && fx.killSites.size() == 4;
        game.pause();
        loop.advance(.8,0,0,false);
        assert fx.perfectAge() == 0 && fx.frozen();
        game.resume();
        for (int i=0; i<98 && s.getCurrentWave()==1; i++) {
            loop.advance(.01,0,0,false);
            assert fx.active() == Feedback.Beat.NONE || fx.active() == Feedback.Beat.PERFECT;
        }
        assert s.getCurrentWave() == 2 && fx.contacts.isEmpty() && fx.returns.isEmpty() && fx.sender == null;
        assert fx.pieces.count() == 0 && fx.killSites.isEmpty();

        // Simultaneous events cannot extend a higher-priority cut by restarting its clock.
        start();
        fx = new Feedback(s,config,profile,new Sound(config.audio(),profile));
        var at = room.getPlayer().getCenter();
        fx.accept(new GameEvent.Kill(at,RIGHT,false,false,1,1));
        fx.accept(new GameEvent.Kill(at,RIGHT,false,false,2,2));
        fx.advanceReal(.025);
        fx.accept(new GameEvent.PerfectHit());
        assert fx.monochrome();
        fx.advanceReal(config.doubleKill().stop() - .025);
        assert !fx.frozen() && !fx.monochrome();
        fx.accept(new GameEvent.Death(at,at,GameEvent.Cause.MELEE));
        assert fx.showingDeath() && fx.bannerTime == 0;
    }

    private record Survivor(Class<?> type, double x, double y) {}
    private record Result(int score, List<Survivor> enemies, double x, double y, boolean cleared, boolean dead) {}

    private Result simulate(boolean enabled, int fps) {
        start();
        var profile = new Profile(config,prefs);
        if (profile.flashes() != enabled) profile.toggleFlashes();
        if (profile.closeUps() != enabled) profile.toggleCloseUps();
        profile.mute(!enabled);
        profile.shake(enabled ? .7 : 0);
        shooter(3.33,4);
        shooter(4.71,4);
        shooter(8,7);
        var fx = new Feedback(s,config,profile,new Sound(config.audio(),profile));
        s.setSlowMotionActive(true);
        game.dashAttack(RIGHT);
        for (int i=0; i<100; i++) {
            for (int wait=0; fx.frozen(); wait++) {
                assert wait < 30;
                fx.advanceReal(1./fps);
            }
            fx.advanceScene(1./120);
            game.update(0, i < 80 ? 1 : 0,1./120);
            fx.resolveStep();
            if (!enabled) assert fx.active() == Feedback.Beat.NONE && fx.shakeX() == 0 && fx.shakeY() == 0;
            fx.advanceReal(1./120);
        }
        var p = room.getPlayer().getPosition();
        var survivors = room.getEnemies().stream()
                .map(e -> new Survivor(e.getClass(), e.getPosition().getX(), e.getPosition().getY())).toList();
        return new Result(s.score(),survivors,p.getX(),p.getY(),s.isCleared(),s.isGameOver());
    }

    private void frameRates() {
        for (int fps : new int[]{30,60,120}) {
            var off = simulate(false,fps);
            assert simulate(true,fps).equals(off) && off.score() == 6 && off.enemies().size() == 1;
            var profile = new Profile(config,prefs);
            start();
            shooter(7,7);
            var loop = new GameLoop(game,config,profile,new Sound(config.audio(),profile));
            loop.advance(.02,0,0,false);
            var fx = loop.feedback();
            fx.accept(new GameEvent.Parry(room.getPlayer().getCenter(), RIGHT));
            while (fx.realTime + 1./fps < .02 + config.parry().stop()) loop.advance(1./fps,0,0,false);
            assert fx.frozen();
            game.dashAttack(RIGHT);
            loop.advance(1./fps,0,0,false);
            assert room.getPlayer().isDashing();
            for (int i=0; i<fps*1.35; i++) loop.advance(1./fps,0,0,false);
            assert room.getPlayer().getPosition().getX() == 4.5 && s.isDashReady();

            // A dash entered during a long sender cut must survive the cut exactly once.
            start();
            shooter(7,7);
            loop.advance(.02,0,0,false);
            fx = loop.feedback();
            var at = room.getPlayer().getCenter();
            fx.accept(new GameEvent.Kill(at,RIGHT,true,true,1,3,1,at,at,true,RIGHT));
            assert fx.active() == Feedback.Beat.SENDER;
            game.dashAttack(RIGHT);
            for (int i = 1; i < fps * config.cuts().sender(); i++) {
                loop.advance(1./fps,0,0,false);
                assert fx.frozen() && room.getPlayer().getCenter().distanceTo(at) == 0;
            }
            loop.advance(1./fps,0,0,false);
            assert !fx.frozen() && room.getPlayer().isDashing();
            for (int i=0; i<fps*1.35; i++) loop.advance(1./fps,0,0,false);
            assert room.getPlayer().getPosition().getX() == 4.5 && s.isDashReady();

            for (int phase : new int[]{0,5,10,14,20,23,26}) {
                start();
                incoming(2.7);
                loop.advance(.02,0,0,false);
                assert loop.feedback().showingDeath();
                for (int i=0;i<phase;i++) loop.advance(.03,0,0,false);
                game.startNewGame();
                loop.advance(1./fps,0,0,false);
                fx = loop.feedback();
                assert !fx.frozen() && fx.pieces.count() == 0 && fx.death == null;
            }
        }
    }
}
