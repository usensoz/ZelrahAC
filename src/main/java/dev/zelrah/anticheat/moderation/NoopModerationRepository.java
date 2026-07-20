package dev.zelrah.anticheat.moderation;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class NoopModerationRepository implements ModerationRepository {
    public void start() { }
    public List<ModerationEntry> loadActive(Instant now) { return List.of(); }
    public List<ModerationEntry> history(UUID playerId, int limit) { return List.of(); }
    public void save(ModerationEntry entry) { }
    public void revoke(UUID playerId, PunishmentType type, Instant revokedAt, String actor) { }
    public boolean flush(Duration timeout) { return true; }
    public void close() { }
}
