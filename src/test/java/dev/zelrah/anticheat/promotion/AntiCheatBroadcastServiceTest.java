package dev.zelrah.anticheat.promotion;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AntiCheatBroadcastServiceTest {
    @Test
    void waitsForConfiguredDelayAndMinimumOnlinePlayers() {
        List<Rendered> rendered = new ArrayList<>();
        AntiCheatBroadcastService service = service(rendered);
        service.configure(new AntiCheatBroadcastConfig(true, 1_000, 2_000, 2), 0L);

        assertEquals(AntiCheatBroadcastService.NO_BROADCAST, service.begin(999_999_999L, 2));
        assertEquals(AntiCheatBroadcastService.NO_BROADCAST, service.begin(1_000_000_000L, 1));
        assertEquals(AntiCheatBroadcastService.NO_BROADCAST, service.begin(60_999_999_999L, 2));
        long token = service.begin(61_000_000_000L, 2);
        service.complete(token, 7L, 2);

        assertEquals(1, rendered.size());
        assertEquals("anticheat-broadcast-statistics", rendered.get(0).key());
        assertEquals("7", rendered.get(0).replacements().get("bans"));
    }

    @Test
    void zeroHistoryUsesReadyMessageInsteadOfClaimingPlayersWereBanned() {
        List<Rendered> rendered = new ArrayList<>();
        AntiCheatBroadcastService service = service(rendered);
        service.configure(new AntiCheatBroadcastConfig(true, 1_000, 1_000, 0), 0L);

        long token = service.begin(1_000_000_000L, 0);
        service.complete(token, 0L, 0);

        assertEquals(1, rendered.size());
        assertEquals("anticheat-broadcast-ready", rendered.get(0).key());
    }

    @Test
    void reloadInvalidatesAnInFlightDatabaseResult() {
        List<Rendered> rendered = new ArrayList<>();
        AntiCheatBroadcastService service = service(rendered);
        AntiCheatBroadcastConfig config = new AntiCheatBroadcastConfig(true, 1_000, 1_000, 0);
        service.configure(config, 0L);
        long staleToken = service.begin(1_000_000_000L, 1);

        service.configure(config, 1_000_000_000L);
        service.complete(staleToken, 12L, 1);

        assertEquals(0, rendered.size());
    }

    private static AntiCheatBroadcastService service(List<Rendered> rendered) {
        return new AntiCheatBroadcastService((key, replacements) -> {
            rendered.add(new Rendered(key, replacements));
            return key;
        }, ignored -> { }, (minimum, maximum) -> minimum);
    }

    private record Rendered(String key, Map<String, String> replacements) { }
}
