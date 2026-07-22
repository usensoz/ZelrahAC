package dev.zelrah.anticheat.moderation;

import dev.zelrah.anticheat.storage.DatabaseConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class JdbcModerationRepositoryTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void persistsPermanentBanAndInactiveKickInOwnedDatabase() throws Exception {
        Path database = temporaryDirectory.resolve("zelrahac.db");
        DatabaseConfig config = new DatabaseConfig(DatabaseConfig.Type.SQLITE, "127.0.0.1", 3306,
                "zelrahac", "", "", false);
        UUID playerId = UUID.randomUUID();
        Instant now = Instant.now();
        JdbcModerationRepository repository = new JdbcModerationRepository(config, database.toString(),
                Logger.getLogger("JdbcModerationRepositoryTest"));
        repository.start();
        try {
            repository.save(new ModerationEntry(0, playerId, "Tester", PunishmentType.BAN, "Combat", "Console",
                    now, ModerationEntry.PERMANENT_EXPIRY, true, null, null));
            repository.save(new ModerationEntry(0, playerId, "Tester", PunishmentType.KICK, "Review", "Staff",
                    now.plusMillis(1), now.plusMillis(1), false, now.plusMillis(1), "Staff"));
            assertTrue(repository.flush(Duration.ofSeconds(3)));

            List<ModerationEntry> active = repository.loadActive(now);
            assertEquals(1, active.size());
            assertTrue(active.get(0).permanent());
            List<ModerationEntry> history = repository.history(playerId, 10);
            assertEquals(2, history.size());
            assertTrue(history.stream().anyMatch(entry -> entry.type() == PunishmentType.KICK && !entry.active()));
        } finally {
            repository.close();
        }
    }

    @Test
    void expiryUpdateCannotRevokeAReplacementWithLaterExpiry() throws Exception {
        Path database = temporaryDirectory.resolve("replacement.db");
        DatabaseConfig config = new DatabaseConfig(DatabaseConfig.Type.SQLITE, "127.0.0.1", 3306,
                "zelrahac", "", "", false);
        UUID playerId = UUID.randomUUID();
        Instant now = Instant.now();
        JdbcModerationRepository repository = new JdbcModerationRepository(config, database.toString(),
                Logger.getLogger("JdbcModerationRepositoryTest"));
        repository.start();
        try {
            repository.save(new ModerationEntry(0, playerId, "Tester", PunishmentType.MUTE, "Old", "Staff",
                    now.minusSeconds(60), now.minusSeconds(1), true, null, null));
            repository.save(new ModerationEntry(0, playerId, "Tester", PunishmentType.MUTE, "Replacement", "Staff",
                    now, now.plusSeconds(600), true, null, null));
            repository.expire(playerId, PunishmentType.MUTE, now);
            assertTrue(repository.flush(Duration.ofSeconds(3)));

            List<ModerationEntry> active = repository.loadActive(now);
            assertEquals(1, active.size());
            assertEquals("Replacement", active.get(0).reason());
        } finally {
            repository.close();
        }
    }

    @Test
    void countsDistinctAutomaticBansWithoutCountingStaffOrDuplicateRows() throws Exception {
        Path database = temporaryDirectory.resolve("broadcast-count.db");
        DatabaseConfig config = new DatabaseConfig(DatabaseConfig.Type.SQLITE, "127.0.0.1", 3306,
                "zelrahac", "", "", false);
        UUID automaticPlayer = UUID.randomUUID();
        Instant now = Instant.now();
        JdbcModerationRepository repository = new JdbcModerationRepository(config, database.toString(),
                Logger.getLogger("JdbcModerationRepositoryTest"));
        repository.start();
        try {
            repository.save(entry(automaticPlayer, "Auto", "ZelrahAC:AntiCheat", now));
            repository.save(entry(automaticPlayer, "Auto", "ZelrahAC:AntiCheat", now.plusMillis(1)));
            repository.save(entry(UUID.randomUUID(), "Staffed", "Umut", now.plusMillis(2)));
            repository.save(entry(UUID.randomUUID(), "AutoTwo", "ZelrahAC:AntiCheat", now.plusMillis(3)));
            assertTrue(repository.flush(Duration.ofSeconds(3)));

            assertEquals(2L, repository.countDistinctPlayers(PunishmentType.BAN, "ZelrahAC:AntiCheat"));
            assertEquals(1L, repository.countDistinctPlayers(PunishmentType.BAN, "Umut"));
        } finally {
            repository.close();
        }
    }

    private static ModerationEntry entry(UUID playerId, String name, String actor, Instant created) {
        return new ModerationEntry(0, playerId, name, PunishmentType.BAN, "Haksız PvP Avantajı", actor,
                created, ModerationEntry.PERMANENT_EXPIRY, true, null, null);
    }
}
