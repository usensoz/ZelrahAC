package dev.zelrah.anticheat.processor;

public record CombatSnapshot(long lastAttackNanos, long lastSwingNanos, int targetId, int previousTargetId,
                             boolean targetChanged, int attacksThisTick, boolean swungBeforeAttack,
                             double cps, double intervalStdDev, double intervalKurtosis,
                             double intervalRepetition, int intervalSamples, double intervalEntropy,
                             double intervalPatternScore, double attackIntervalMillis, double swingDelayMillis,
                             int movementPacketsSinceAttack, int rotationPacketsSinceAttack,
                             double rotationTravelSinceAttack, double movementSilenceMillis,
                             double targetSwitchIntervalMillis) {
    public static final CombatSnapshot ZERO = new CombatSnapshot(0, 0, -1, -1, false, 0, false,
            0, 0, 0, 0, 0, 1, 0, 0, -1, 0, 0, 0, 0, 0);
}
