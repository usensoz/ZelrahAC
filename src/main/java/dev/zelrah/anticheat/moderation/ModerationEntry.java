package dev.zelrah.anticheat.moderation;

import java.time.Instant;
import java.util.UUID;

public record ModerationEntry(long id, UUID playerId, String playerName, PunishmentType type,
                              String reason, String actor, Instant createdAt, Instant expiresAt,
                              boolean active, Instant revokedAt, String revokedBy) {
    public boolean expired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public long remainingSeconds(Instant now) {
        return Math.max(0L, expiresAt.getEpochSecond() - now.getEpochSecond());
    }
}
