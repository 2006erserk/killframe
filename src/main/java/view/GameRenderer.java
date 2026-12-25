package view;

import config.Profile;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.game.Game;
import model.game.GameState;
import model.utils.Vector2D;

public class GameRenderer {
    private final RoomRenderer arena = new RoomRenderer();
    private final ScreenRenderer screens;
    private Camera camera = Camera.STILL;

    public GameRenderer(Profile profile) {
        screens = new ScreenRenderer(profile);
    }

    public ScreenRenderer screens() { return screens; }

    void boss(Canvas canvas, int pose, double shake) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        double side = Math.min(canvas.getWidth(), canvas.getHeight());
        g.save();
        g.setFill(Color.BLACK);
        g.fillRect(0,0,canvas.getWidth(),canvas.getHeight());
        g.translate((canvas.getWidth()-side)/2, (canvas.getHeight()-side)/2);
        g.scale(side/1000,side/1000);
        g.beginPath();
        g.rect(0,0,1000,1000);
        g.clip();
        arena.boss(g,pose,shake);
        g.restore();
    }

    public void render(GraphicsContext g, Canvas canvas, Game game, Feedback fx) {
        g.setFill(Color.BLACK);
        g.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        camera = Camera.STILL;
        if (game.getState() == GameState.PLAYING || (fx != null && fx.showingDeath())) {
            var session = game.getCurrentSession();
            var room = session.getCurrentRoom();
            camera = Camera.forFrame(room, fx);
            arena.render(g, room, ViewTransform.from(canvas, room), session, fx, camera);
        } else {
            screens.render(g, canvas, game, fx);
        }
    }

    /** Aim from the displayed player centre, including the last shake and impact zoom. */
    public Vector2D aim(Canvas canvas, Game game, double mouseX, double mouseY) {
        return aim(canvas, game, mouseX, mouseY, camera);
    }

    public Vector2D aim(Canvas canvas, Game game, double mouseX, double mouseY, Feedback fx) {
        return aim(canvas, game, mouseX, mouseY, Camera.forFrame(game.getCurrentSession().getCurrentRoom(), fx));
    }

    private Vector2D aim(Canvas canvas, Game game, double mouseX, double mouseY, Camera frame) {
        var room = game.getCurrentSession().getCurrentRoom();
        var view = ViewTransform.from(canvas, room);
        var player = room.getPlayer();
        var center = player.getCenter();
        var direction = new Vector2D(mouseX - view.worldToScreenX(center.getX() * frame.scale() + frame.x()),
                mouseY - view.worldToScreenY(center.getY() * frame.scale() + frame.y()));
        return direction.isZero() ? player.getLookDirection() : direction.normalize();
    }
}
