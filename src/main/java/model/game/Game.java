package model.game;

import model.utils.Vector2D;

public class Game {

    private GameState state;
    private GameSession currentSession;

    public Game() {
        this.state = GameState.MENU;
        this.currentSession = null;
    }

    public void startNewGame() {
        if (currentSession != null) currentSession.setSlowMotionActive(false);
        currentSession = new GameSession();
        currentSession.startNewGame();
        state = GameState.PLAYING;
    }

    public void pause() {
        if (state != GameState.PLAYING) {
            return;
        }

        currentSession.clearInput();
        currentSession.setSlowMotionActive(false);
        state = GameState.PAUSED;
    }

    public void help() {
        if (state == GameState.MENU || state == GameState.PAUSED) state = GameState.HELP;
    }

    public void closeHelp() {
        if (state == GameState.HELP) state = hasActiveSession() ? GameState.PAUSED : GameState.MENU;
    }

    public void resume() {
        if (state != GameState.PAUSED) {
            return;
        }

        state = GameState.PLAYING;
    }

    public void returnToMenu() {
        if (currentSession != null) currentSession.setSlowMotionActive(false);
        currentSession = null;
        state = GameState.MENU;
    }

    public void update(double moveX, double moveY, double deltaTimeSeconds) {
        if (state != GameState.PLAYING || currentSession == null) {
            return;
        }

        currentSession.update(moveX, moveY, deltaTimeSeconds);

        if (currentSession.isGameOver()) {
            state = GameState.GAME_OVER;
        }
    }

    public void dashAttack() {
        if (state == GameState.PLAYING) currentSession.dashAttack();
    }

    public void dashAttack(Vector2D direction) {
        if (state != GameState.PLAYING || currentSession == null) {
            return;
        }

        currentSession.dashAttack(direction);
    }

    public GameState getState() {
        return state;
    }

    public GameSession getCurrentSession() {
        return currentSession;
    }

    public boolean hasActiveSession() {
        return currentSession != null;
    }
}
