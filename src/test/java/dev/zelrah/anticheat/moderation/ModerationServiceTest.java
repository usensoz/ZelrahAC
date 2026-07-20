package dev.zelrah.anticheat.moderation;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ModerationServiceTest {
    @Test
    void appliesAndRevokesUuidBasedPunishment() {
        MemoryRepository repository = new MemoryRepository();
        ModerationService service = new ModerationService(repository);
        UUID player = UUID.randomUUID();
        service.apply(player, "Tester", PunishmentType.BAN, Duration.ofHours(1), "Combat", "Console");
        assertNotNull(service.active(player, PunishmentType.BAN));
        assertTrue(service.revoke(player, PunishmentType.BAN, "Console"));
        assertNull(service.active(player, PunishmentType.BAN));
        assertEquals(1, repository.saved.size());
        assertEquals(2, repository.revocations);
    }

    @Test
    void expiredLoadedPunishmentIsNotActivated() {
        UUID player = UUID.randomUUID();
        MemoryRepository repository = new MemoryRepository();
        repository.loaded = List.of(new ModerationEntry(1, player, "Tester", PunishmentType.MUTE, "Spam", "Staff",
                Instant.now().minusSeconds(20), Instant.now().minusSeconds(10), true, null, null));
        ModerationService service = new ModerationService(repository);
        service.load();
        assertNull(service.active(player, PunishmentType.MUTE));
    }

    private static final class MemoryRepository implements ModerationRepository {
        private final List<ModerationEntry> saved = new ArrayList<>();
        private List<ModerationEntry> loaded = List.of();
        private int revocations;
        public void start() { }
        public List<ModerationEntry> loadActive(Instant now) { return loaded; }
        public List<ModerationEntry> history(UUID playerId, int limit) { return List.copyOf(saved); }
        public void save(ModerationEntry entry) { saved.add(entry); }
        public void revoke(UUID playerId, PunishmentType type, Instant revokedAt, String actor) { revocations++; }
        public boolean flush(Duration timeout) { return true; }
        public void close() { }
    }
}
