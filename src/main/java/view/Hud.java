package view;

import config.GameConfig;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import model.game.GameSession;

/** Drawn in the room's stationary outer wall, in the same units as the arena. */
final class Hud {
    private final Image bar = new Image(getClass().getResource("/images/stamina/bar.png").toExternalForm());
    private final Image container = new Image(getClass().getResource("/images/stamina/container.png").toExternalForm());

    void draw(GraphicsContext g, GameSession session, Feedback fx) {
        var config = session.getGameConfig();
        double w = session.getCurrentRoom().getWidth();
        double h = session.getCurrentRoom().getHeight();

        counters(g, config, w, session.getScore(), session.getCurrentWave());

        double x = config.getHudStaminaX(), y = config.getHudStaminaY();
        double bw = config.getHudStaminaWidth(), bh = config.getHudStaminaHeight();
        double energy = Math.clamp(session.getCurrentRoom().getPlayer().getStamina() / config.getPlayerMaxStamina(), 0, 1);
        g.drawImage(container, x, y, bw, bh);
        if (energy > 0) {
            g.drawImage(bar, 0, 0, energy * bar.getWidth(), bar.getHeight(), x, y, energy * bw, bh);
        }
        double charge = session.dashCharge();
        g.drawImage(Doodles.TRACK, x + .07, y + bh + .05, bw - .14, .13);
        if (charge > 0) {
            g.drawImage(Doodles.CHARGE, 0, 0, Doodles.CHARGE.getWidth() * charge, Doodles.CHARGE.getHeight(),
                    x + .07, y + bh + .05, (bw - .14) * charge, .13);
        }
        if (fx.bannerTime > 0) caption(g, fx, w, h);
    }

    static void counters(GraphicsContext g, GameConfig config, double w, String score, int wave) {
        // Grow long numbers into the empty wall space before compressing the pen strokes.
        double extra = Math.clamp(score.length() - 3, 0, 3) * .60;
        Ink.number(g, score, config.getHudScoreX() + extra / 2, config.getHudScoreY(),
                config.getHudScoreFontSize(), 1.78 + extra, Color.WHITE);
        CombatArt.WAVE.centered(g, 0, w / 2 - .32, .50, 1.29);
        String digits = Integer.toString(wave);
        double width = Math.min(1.86, .50 * digits.length());
        Ink.number(g, digits, w / 2 + .51 + width / 2, .50, .56, width, Color.WHITE);
    }

    static void caption(GraphicsContext g, Feedback fx, double w, double h) {
        double age = fx.config.timing().banner() - fx.bannerTime;
        int frame = age < .09 ? 0 : 1;
        switch (fx.banner) {
            case "PARRY" -> CombatArt.PARRY.centered(g, frame, w / 2, h - .50, 3.40);
            case "DOUBLE KILL" -> CombatArt.DOUBLE.centered(g, frame, w / 2, h - .50, 5.94);
            case "TRIPLE KILL" -> CombatArt.TRIPLE.centered(g, frame, w / 2, h - .51, 6.75);
            case "MULTI KILL" -> {
                CombatArt.MULTI.centered(g, frame, w / 2, h - .51, 6.42);
                if (fx.streak > 4) Ink.number(g, fx.streak, w / 2 + 3.32, h - .5, .76, 1.3, Color.WHITE);
            }
            case "REFLECT KILL", "RETURN TO SENDER", "OVERKILL" ->
                    Ink.caption(g, fx.banner, w / 2, h - .51, .77, w - .8);
            case "PERFECT" -> CombatArt.PERFECT.centered(g, 1, w / 2, h - .68, 6.86);
        }
    }
}
