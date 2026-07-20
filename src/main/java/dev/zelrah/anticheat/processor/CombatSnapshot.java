package dev.zelrah.anticheat.processor;

public record CombatSnapshot(long lastAttackNanos, long lastSwingNanos, int targetId, int attacksThisTick,
                             boolean swungBeforeAttack, double cps, double intervalStdDev,
                             double intervalKurtosis, double intervalRepetition) {
    public static final CombatSnapshot ZERO = new CombatSnapshot(0, 0, -1, 0, false, 0, 0, 0, 0);
}
