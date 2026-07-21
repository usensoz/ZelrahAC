package dev.zelrah.anticheat.storage;

public record DatabaseCleanupResult(int deletedViolations, int expiredPunishments, int deletedPunishments,
                                    long elapsedMillis, boolean skipped) {
    public int totalDeleted() {
        return deletedViolations + deletedPunishments;
    }
}
