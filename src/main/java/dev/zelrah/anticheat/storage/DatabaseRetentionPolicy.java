package dev.zelrah.anticheat.storage;

public record DatabaseRetentionPolicy(int violationDays, int moderationDays, int cleanupIntervalHours,
                                      int batchSize, int maximumDeletesPerRun,
                                      int maximumViolationRows, int maximumPunishmentRows) {
    public static final DatabaseRetentionPolicy DEFAULT = new DatabaseRetentionPolicy(
            30, 180, 6, 500, 10_000, 250_000, 50_000);
}
