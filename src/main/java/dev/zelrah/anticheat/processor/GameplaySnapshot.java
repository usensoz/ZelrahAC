package dev.zelrah.anticheat.processor;

public record GameplaySnapshot(GameplayStyle style, double movementPacketsPerSecond, double actionsPerSecond,
                               double attacksPerSecond, double placementsPerSecond, double digsPerSecond,
                               double distancePerSecond, double averageHorizontalSpeed, double airborneRatio,
                               double networkBurstRatio, int observedSeconds) {
    public static final GameplaySnapshot ZERO = new GameplaySnapshot(GameplayStyle.IDLE, 0, 0, 0, 0, 0,
            0, 0, 0, 0, 0);
}
