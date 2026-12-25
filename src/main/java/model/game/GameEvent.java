package model.game;

import model.utils.Vector2D;

/** Immutable facts from one simulation step. All positions are centres in room units. */
public sealed interface GameEvent {
    record Dash(Vector2D at, Vector2D direction) implements GameEvent {}
    record Land(Vector2D at, Vector2D direction) implements GameEvent {}
    record Ready(Vector2D at) implements GameEvent {}
    record Slow(boolean active) implements GameEvent {}
    record Shot(Vector2D at, Vector2D direction) implements GameEvent {}
    record Parry(Vector2D at, Vector2D direction, Vector2D incoming, Vector2D origin, double timeToPlayer,
                 int dash, int ordinal) implements GameEvent {
        public Parry(Vector2D at, Vector2D direction) {
            this(at, direction, direction.multiply(-1), at, Double.POSITIVE_INFINITY, 0, 1);
        }
    }
    record Kill(Vector2D at, Vector2D direction, boolean shooter, boolean reflected,
                int streak, int points, int dash, Vector2D origin, Vector2D contact,
                boolean returned, Vector2D facing) implements GameEvent {
        public Kill(Vector2D at, Vector2D direction, boolean shooter, boolean reflected,
                    int streak, int points) {
            this(at, direction, shooter, reflected, streak, points, 0, at, at, false, direction);
        }
    }
    record PerfectHit() implements GameEvent {}
    record Cleared(boolean perfect) implements GameEvent {}
    record NextWave() implements GameEvent {}
    enum Cause { BULLET, SPIKES, MELEE, SHOOTER }
    record Death(Vector2D at, Vector2D source, Cause cause) implements GameEvent {}
}
