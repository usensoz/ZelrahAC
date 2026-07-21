package dev.zelrah.anticheat.storage;

import java.time.Instant;

public record DatabaseStats(long violations, long punishments, long activePunishments, long fileBytes,
                            long totalDeleted, Instant lastCleanup, boolean cleanupRunning) {
}
