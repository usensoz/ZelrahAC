package dev.zelrah.anticheat.chat;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ChatSecurityServiceTest {
    @Test
    void aSingleProhibitedMessageIsBlockedButNeverMutes() {
        ChatSecurityService service = service();
        UUID player = UUID.randomUUID();

        ChatDecision decision = service.analyze(player, "bu mesaj amk içeriyor", 1_000_000_000L);

        assertTrue(decision.blocked());
        assertTrue(decision.includes(ChatViolationType.PROFANITY));
        assertFalse(decision.automaticMute());
        assertEquals(1, decision.incidents());
    }

    @Test
    void repeatedProhibitedLanguageBuildsIndependentEvidenceBeforeMute() {
        ChatSecurityService service = service();
        UUID player = UUID.randomUUID();
        long second = 1_000_000_000L;

        assertFalse(service.analyze(player, "amk", second).automaticMute());
        assertFalse(service.analyze(player, "orospu", 3 * second).automaticMute());
        ChatDecision decision = service.analyze(player, "s!ktir", 5 * second);

        assertTrue(decision.automaticMute());
        assertEquals(ChatViolationType.PROFANITY, decision.primaryType());
        assertEquals("Tekrarlanan sohbet ihlali: küfür", service.automaticMuteReason(decision));
    }

    @Test
    void legitimateWordsContainingShortFragmentsAreNotProfanity() {
        ChatSecurityService service = service();

        ChatDecision decision = service.analyze(UUID.randomUUID(),
                "Piknik yapalım, sıkıntı yok ve analiz hazır", 1_000_000_000L);

        assertFalse(decision.suspicious());
    }

    @Test
    void punctuationAndSpelledOutObfuscationAreFiltered() {
        ChatSecurityService service = service();

        assertTrue(service.analyze(UUID.randomUUID(), "o.r.o.s.p.u", 1_000_000_000L)
                .includes(ChatViolationType.PROFANITY));
        assertTrue(service.analyze(UUID.randomUUID(), "a m k", 1_000_000_000L)
                .includes(ChatViolationType.PROFANITY));
    }

    @Test
    void rapidMessagesNeedFourFloodIncidentsBeforeMute() {
        ChatSecurityService service = service();
        UUID player = UUID.randomUUID();
        long start = 1_000_000_000L;

        assertFalse(service.analyze(player, "bir", start).suspicious());
        assertFalse(service.analyze(player, "iki", start + 100_000_000L).automaticMute());
        assertFalse(service.analyze(player, "üç", start + 200_000_000L).automaticMute());
        assertFalse(service.analyze(player, "dört", start + 300_000_000L).automaticMute());
        assertFalse(service.analyze(player, "beş", start + 400_000_000L).automaticMute());
        ChatDecision decision = service.analyze(player, "altı", start + 500_000_000L);

        assertTrue(decision.includes(ChatViolationType.FLOOD));
        assertTrue(decision.automaticMute());
        assertEquals(ChatViolationType.FLOOD, decision.primaryType());
    }

    @Test
    void repeatedMessagesUseSimilarityRatherThanOnlyMessageRate() {
        ChatSecurityService service = service();
        UUID player = UUID.randomUUID();
        long second = 1_000_000_000L;

        assertFalse(service.analyze(player, "sunucuma gelir misiniz", second).suspicious());
        assertFalse(service.analyze(player, "sunucuma gelir misiniz", 2 * second).automaticMute());
        assertFalse(service.analyze(player, "sunucuma gelir misiniz.", 3 * second).automaticMute());
        ChatDecision decision = service.analyze(player, "sunucuma gelir misiniz", 4 * second);

        assertTrue(decision.includes(ChatViolationType.SPAM));
        assertTrue(decision.automaticMute());
        assertEquals(ChatViolationType.SPAM, decision.primaryType());
    }

    @Test
    void scoresAndIncidentCountsDecayAfterQuietPeriod() {
        ChatSecurityService service = service();
        UUID player = UUID.randomUUID();
        service.analyze(player, "amk", 1_000_000_000L);

        ChatSecuritySnapshot snapshot = service.snapshot(player, 200_000_000_000L);

        assertEquals(0.0, snapshot.profanityBuffer(), 0.001);
        assertEquals(0, snapshot.profanityIncidents());
    }

    @Test
    void playerProfilesCanBeReleasedOnDisconnect() {
        ChatSecurityService service = service();
        UUID player = UUID.randomUUID();
        service.analyze(player, "normal mesaj", 1_000_000_000L);
        assertEquals(1, service.profileCount());

        service.remove(player);

        assertEquals(0, service.profileCount());
    }

    @Test
    void anEligibleChannelCannotBeMaskedByAnotherSimultaneousSignal() {
        ChatSecurityService service = service();
        UUID player = UUID.randomUUID();
        long second = 1_000_000_000L;

        service.analyze(player, "normal", second);
        service.analyze(player, "amk", 3 * second);
        service.analyze(player, "orospu", 3 * second + 100_000_000L);
        ChatDecision decision = service.analyze(player, "siktir", 3 * second + 200_000_000L);

        assertTrue(decision.includes(ChatViolationType.FLOOD));
        assertTrue(decision.includes(ChatViolationType.PROFANITY));
        assertTrue(decision.automaticMute());
        assertEquals(ChatViolationType.PROFANITY, decision.primaryType());
    }

    private static ChatSecurityService service() {
        ChatSecurityConfig config = new ChatSecurityConfig(true, true,
                new ChatSecurityConfig.Flood(500, 1, 5_000, 40, 4.5, 1.0, 0.45, 4),
                new ChatSecurityConfig.Spam(20_000, 0.88, 10, 2.8, 1.0, 0.10, 3),
                new ChatSecurityConfig.Profanity(true,
                        List.of("amk", "aq", "orospu", "siktir", "sik", "pic"),
                        4.0, 1.5, 0.12, 3),
                new ChatSecurityConfig.Actions(true, 600, 1_500, 90_000,
                        true, "Tekrarlanan sohbet ihlali: %type%"));
        ChatSecurityService service = new ChatSecurityService();
        service.configure(config);
        return service;
    }
}
