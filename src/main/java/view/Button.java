package view;

import model.game.GameState;

public class Button {

    private GameState targetState;
    private String command;
    private String image;
    private double x;
    private double y;
    private double width;
    private double height;

    public Button() {}

    public GameState getTargetState() {
        return targetState;
    }

    public void setTargetState(GameState targetState) {
        this.targetState = targetState;
    }

    public String getCommand() {
        return command;
    }

    public void setCommand(String command) {
        this.command = command;
    }

    public String getImage() {
        return image;
    }

    public void setImage(String image) {
        this.image = image;
    }

    public double getX() {
        return x;
    }

    public void setX(double x) {
        this.x = x;
    }

    public double getY() {
        return y;
    }

    public void setY(double y) {
        this.y = y;
    }

    public double getWidth() {
        return width;
    }

    public void setWidth(double width) {
        this.width = width;
    }

    public double getHeight() {
        return height;
    }

    public void setHeight(double height) {
        this.height = height;
    }
}