package dev.zelrah.anticheat.moderation;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class ModerationAnnouncementServiceTest {
    @Test
    void automaticPermanentBanUsesStyledBanTemplateAndSource() {
        AtomicLong clock = new AtomicLong(1_000_000_000L);
        List<Rendered> rendered = new ArrayList<>();
        ModerationAnnouncementService service = service(clock, rendered);
        service.configure(config(true, true, true, 5_000));
        ModerationEntry ban = entry(PunishmentType.BAN, "ZelrahAC:AntiCheat",
                ModerationEntry.PERMANENT_EXPIRY);

        service.onApplied(ban);

        assertEquals(1, rendered.size());
        assertEquals("moderation-announcement-ban", rendered.get(0).key());
        assertEquals("Otomatik Sistem", rendered.get(0).replacements().get("source"));
        assertEquals("Kalıcı", rendered.get(0).replacements().get("duration"));
        assertEquals("ZelrahAC:AntiCheat", rendered.get(0).replacements().get("actor"));
    }

    @Test
    void duplicatePunishmentsAreCoalescedButDifferentTypesRemainVisible() {
        AtomicLong clock = new AtomicLong(1_000_000_000L);
        List<Rendered> rendered = new ArrayList<>();
        ModerationAnnouncementService service = service(clock, rendered);
        service.configure(config(true, true, true, 5_000));
        ModerationEntry mute = entry(PunishmentType.MUTE, "Umut", Instant.now().plusSeconds(600));

        service.onApplied(mute);
        service.onApplied(mute);
        service.onApplied(entry(PunishmentType.BAN, "Umut", Instant.now().plusSeconds(600)));
        assertEquals(2, rendered.size());

        clock.addAndGet(5_100_000_000L);
        service.onApplied(mute);

        assertEquals(3, rendered.size());
        assertEquals("Yetkili İşlemi", rendered.get(0).replacements().get("source"));
    }

    @Test
    void disabledTypesAndKickAuditRowsAreNeverBroadcast() {
        AtomicLong clock = new AtomicLong(1_000_000_000L);
        List<Rendered> rendered = new ArrayList<>();
        ModerationAnnouncementService service = service(clock, rendered);
        service.configure(config(true, false, true, 0));

        service.onApplied(entry(PunishmentType.BAN, "Moderator", Instant.now().plusSeconds(60)));
        service.onApplied(entry(PunishmentType.KICK, "Moderator", Instant.now()));
        service.onApplied(entry(PunishmentType.MUTE, "Moderator", Instant.now().plusSeconds(60)));

        assertEquals(1, rendered.size());
        assertEquals("moderation-announcement-mute", rendered.get(0).key());
        assertFalse(ModerationAnnouncementService.automaticActor("CONSOLE"));
        assertTrue(ModerationAnnouncementService.automaticActor("zelrahac:chatguard"));
    }

    private static ModerationAnnouncementService service(AtomicLong clock, List<Rendered> rendered) {
        return new ModerationAnnouncementService((key, replacements) -> {
            rendered.add(new Rendered(key, replacements));
            return key;
        }, ignored -> { }, Runnable::run, clock::get);
    }

    private static ModerationAnnouncementConfig config(boolean enabled, boolean bans,
                                                        boolean mutes, long cooldownMillis) {
        return new ModerationAnnouncementConfig(enabled, bans, mutes, cooldownMillis,
                "Otomatik Sistem", "Yetkili İşlemi", "Kalıcı");
    }

    private static ModerationEntry entry(PunishmentType type, String actor, Instant expiry) {
        Instant now = Instant.now();
        boolean active = type != PunishmentType.KICK;
        return new ModerationEntry(0, UUID.fromString("3a114eef-1fa2-42aa-8244-3db17e73688f"),
                "TooCleann", type, "Test reason", actor, now, expiry, active,
                active ? null : now, active ? null : actor);
    }

    private record Rendered(String key, Map<String, String> replacements) { }
}
