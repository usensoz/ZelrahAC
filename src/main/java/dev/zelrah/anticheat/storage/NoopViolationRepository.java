package dev.zelrah.anticheat.storage;

import dev.zelrah.anticheat.check.Violation;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

public final class NoopViolationRepository implements ViolationRepository {
    @Override public void start() { }
    @Override public void save(Violation violation) { }
    @Override public List<StoredViolation> find(UUID playerId, int limit) { return List.of(); }
    @Override public boolean flush(Duration timeout) { return true; }
    @Override public void close() { }
}
