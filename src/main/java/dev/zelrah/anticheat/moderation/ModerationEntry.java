package dev.zelrah.anticheat.moderation;

import java.time.Instant;
import java.util.UUID;

public record ModerationEntry(long id, UUID playerId, String playerName, PunishmentType type,
                              String reason, String actor, Instant createdAt, Instant expiresAt,
                              boolean active, Instant revokedAt, String revokedBy) {
    /**
     * A database-safe permanent timestamp. {@link Instant#MAX} cannot be serialized to epoch
     * milliseconds, while year 9999 is supported by both SQLite and MySQL BIGINT columns.
     */
    public static final Instant PERMANENT_EXPIRY = Instant.ofEpochMilli(253_402_300_799_999L);

    public boolean permanent() {
        return type != PunishmentType.KICK && !expiresAt.isBefore(PERMANENT_EXPIRY);
    }

    public boolean expired(Instant now) {
        return !permanent() && !expiresAt.isAfter(now);
    }

    public long remainingSeconds(Instant now) {
        if (permanent()) return Long.MAX_VALUE;
        return Math.max(0L, expiresAt.getEpochSecond() - now.getEpochSecond());
    }
}
