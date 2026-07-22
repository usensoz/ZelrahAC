package dev.zelrah.anticheat.moderation;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class NoopModerationRepository implements ModerationRepository {
    public void start() { }
    public List<ModerationEntry> loadActive(Instant now) { return List.of(); }
    public List<ModerationEntry> history(UUID playerId, int limit) { return List.of(); }
    public long countDistinctPlayers(PunishmentType type, String actor) { return 0L; }
    public void save(ModerationEntry entry) { }
    public void revoke(UUID playerId, PunishmentType type, Instant revokedAt, String actor) { }
    public void expire(UUID playerId, PunishmentType type, Instant expiredAt) { }
    public boolean flush(Duration timeout) { return true; }
    public void close() { }
}
