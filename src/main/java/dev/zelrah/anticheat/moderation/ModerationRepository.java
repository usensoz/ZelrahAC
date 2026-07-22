package dev.zelrah.anticheat.moderation;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ModerationRepository extends AutoCloseable {
    void start() throws Exception;
    List<ModerationEntry> loadActive(Instant now);
    List<ModerationEntry> history(UUID playerId, int limit);
    long countDistinctPlayers(PunishmentType type, String actor);
    void save(ModerationEntry entry);
    void revoke(UUID playerId, PunishmentType type, Instant revokedAt, String actor);
    void expire(UUID playerId, PunishmentType type, Instant expiredAt);
    boolean flush(Duration timeout);
    @Override void close();
}
