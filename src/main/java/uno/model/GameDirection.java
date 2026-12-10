package uno.model;

public enum GameDirection {
    CLOCKWISE(1, "По часовой стрелке"),
    COUNTER_CLOCKWISE(-1, "Против часовой стрелки");

    private final int step;
    private final String displayName;

    GameDirection(int step, String displayName) {
        this.step = step;
        this.displayName = displayName;
    }

    public int getStep() {
        return step;
    }

    public GameDirection reverse() {
        return this == CLOCKWISE ? COUNTER_CLOCKWISE : CLOCKWISE;
    }

    @Override
    public String toString() {
        return displayName;
    }
}