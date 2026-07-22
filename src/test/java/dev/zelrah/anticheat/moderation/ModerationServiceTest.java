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

    @Test
    void permanentBanNeverExpiresAndIsFormattedExplicitly() {
        MemoryRepository repository = new MemoryRepository();
        ModerationService service = new ModerationService(repository);
        UUID player = UUID.randomUUID();
        ModerationEntry entry = service.applyPermanent(player, "Tester", PunishmentType.BAN,
                "Repeated combat cheating", "Console");

        assertTrue(entry.permanent());
        assertFalse(entry.expired(Instant.parse("9999-01-01T00:00:00Z")));
        assertEquals("permanent", ModerationService.formatRemaining(entry));
        assertSame(entry, service.active(player, PunishmentType.BAN));
    }

    @Test
    void globalExpirySweepRemovesOnlyDueEntries() {
        Instant now = Instant.now();
        UUID temporary = UUID.randomUUID();
        UUID permanent = UUID.randomUUID();
        MemoryRepository repository = new MemoryRepository();
        repository.loaded = List.of(
                new ModerationEntry(1, temporary, "Temp", PunishmentType.MUTE, "Spam", "Staff",
                        now.minusSeconds(10), now.plusSeconds(10), true, null, null),
                new ModerationEntry(2, permanent, "Permanent", PunishmentType.BAN, "Cheating", "Staff",
                        now.minusSeconds(10), ModerationEntry.PERMANENT_EXPIRY, true, null, null));
        ModerationService service = new ModerationService(repository);
        service.load();

        assertEquals(1, service.expireDue(now.plusSeconds(11)));
        assertNull(service.active(temporary, PunishmentType.MUTE));
        assertNotNull(service.active(permanent, PunishmentType.BAN));
        assertEquals(1, repository.expirations);
    }

    @Test
    void kickIsStoredAsInactiveAuditAndNeverBlocksLogin() {
        MemoryRepository repository = new MemoryRepository();
        ModerationService service = new ModerationService(repository);
        UUID player = UUID.randomUUID();

        ModerationEntry entry = service.recordKick(player, "Tester", "Staff review", "Moderator");

        assertEquals(PunishmentType.KICK, entry.type());
        assertFalse(entry.active());
        assertNotNull(entry.revokedAt());
        assertNull(service.active(player, PunishmentType.KICK));
        assertEquals(List.of(entry), repository.saved);
    }

    @Test
    void listenersReceiveOnlyNewlyAppliedBansAndMutes() {
        MemoryRepository repository = new MemoryRepository();
        ModerationService service = new ModerationService(repository);
        List<ModerationEntry> announced = new ArrayList<>();
        service.addApplyListener(announced::add);
        UUID player = UUID.randomUUID();

        ModerationEntry mute = service.apply(player, "Tester", PunishmentType.MUTE,
                Duration.ofMinutes(10), "Spam", "Moderator");
        ModerationEntry ban = service.applyPermanent(player, "Tester", PunishmentType.BAN,
                "Cheating", "Moderator");
        service.recordKick(player, "Tester", "Review", "Moderator");

        assertEquals(List.of(mute, ban), announced);
    }

    @Test
    void actorOverrideIsScopedAndRestoredAfterAutomaticCommand() {
        MemoryRepository repository = new MemoryRepository();
        ModerationService service = new ModerationService(repository);
        UUID player = UUID.randomUUID();
        List<ModerationEntry> applied = new ArrayList<>();
        service.addApplyListener(applied::add);

        service.withActorOverride("ZelrahAC:AntiCheat", () -> service.apply(player, "Tester",
                PunishmentType.BAN, Duration.ofDays(7), "Unfair Combat", "CONSOLE"));
        service.apply(player, "Tester", PunishmentType.MUTE, Duration.ofMinutes(5), "Spam", "Umut");

        assertEquals("ZelrahAC:AntiCheat", applied.get(0).actor());
        assertEquals("Umut", applied.get(1).actor());
    }

    @Test
    void presentationListenerFailureCannotUndoPunishment() {
        MemoryRepository repository = new MemoryRepository();
        ModerationService service = new ModerationService(repository);
        UUID player = UUID.randomUUID();
        service.addApplyListener(entry -> { throw new IllegalStateException("renderer unavailable"); });

        assertDoesNotThrow(() -> service.apply(player, "Tester", PunishmentType.MUTE,
                Duration.ofMinutes(5), "Spam", "Moderator"));
        assertNotNull(service.active(player, PunishmentType.MUTE));
        assertEquals(1, repository.saved.size());
    }

    @Test
    void blankAutomaticReasonUsesTurkishFallback() {
        MemoryRepository repository = new MemoryRepository();
        ModerationService service = new ModerationService(repository);

        ModerationEntry entry = service.apply(UUID.randomUUID(), "Tester", PunishmentType.MUTE,
                Duration.ofMinutes(5), "   ", "ZelrahAC:ChatGuard");

        assertEquals("Sebep belirtilmedi", entry.reason());
    }

    private static final class MemoryRepository implements ModerationRepository {
        private final List<ModerationEntry> saved = new ArrayList<>();
        private List<ModerationEntry> loaded = List.of();
        private int revocations;
        private int expirations;
        public void start() { }
        public List<ModerationEntry> loadActive(Instant now) { return loaded; }
        public List<ModerationEntry> history(UUID playerId, int limit) { return List.copyOf(saved); }
        public long countDistinctPlayers(PunishmentType type, String actor) { return 0L; }
        public void save(ModerationEntry entry) { saved.add(entry); }
        public void revoke(UUID playerId, PunishmentType type, Instant revokedAt, String actor) { revocations++; }
        public void expire(UUID playerId, PunishmentType type, Instant expiredAt) { expirations++; }
        public boolean flush(Duration timeout) { return true; }
        public void close() { }
    }
}
