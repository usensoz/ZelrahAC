package dev.zelrah.anticheat.storage;

import dev.zelrah.anticheat.check.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class JdbcViolationRepositoryTest {
    @TempDir Path tempDirectory;

    @Test
    void persistsAndReadsSqliteViolation() throws Exception {
        DatabaseConfig config = new DatabaseConfig(DatabaseConfig.Type.SQLITE, "", 0, "", "", "", false);
        JdbcViolationRepository repository = new JdbcViolationRepository(config,
                tempDirectory.resolve("test.db").toString(), Logger.getAnonymousLogger());
        UUID player = UUID.randomUUID();
        repository.start();
        try {
            repository.save(new Violation(player, "Tester", new CheckInfo("Speed", "A", CheckCategory.MOVEMENT, "test"),
                    2, 3, 80, 40, "motion=0.5", Instant.now()));
            assertTrue(repository.flush(Duration.ofSeconds(2)));
            List<StoredViolation> rows = repository.find(player, 10);
            assertEquals(1, rows.size());
            assertEquals("speed-a", rows.getFirst().checkKey());
        } finally {
            repository.close();
        }
    }
}
