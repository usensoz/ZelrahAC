package dev.zelrah.anticheat.storage;

import dev.zelrah.anticheat.check.Violation;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

public interface ViolationRepository extends AutoCloseable {
    void start() throws Exception;
    void save(Violation violation);
    List<StoredViolation> find(UUID playerId, int limit);
    boolean flush(Duration timeout);
    @Override void close();
}
