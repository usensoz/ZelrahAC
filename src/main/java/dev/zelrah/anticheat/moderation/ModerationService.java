package dev.zelrah.anticheat.moderation;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ModerationService {
    private final ModerationRepository repository;
    private final ConcurrentHashMap<Key, ModerationEntry> active = new ConcurrentHashMap<>();

    public ModerationService(ModerationRepository repository) {
        this.repository = repository;
    }

    public void load() {
        Instant now = Instant.now();
        for (ModerationEntry entry : repository.loadActive(now)) active.put(new Key(entry.playerId(), entry.type()), entry);
    }

    public ModerationEntry apply(UUID playerId, String playerName, PunishmentType type,
                                 Duration duration, String reason, String actor) {
        if (duration.isZero() || duration.isNegative()) throw new IllegalArgumentException("duration");
        Instant now = Instant.now();
        Key key = new Key(playerId, type);
        ModerationEntry entry = new ModerationEntry(0, playerId, playerName, type, reason, actor,
                now, now.plus(duration), true, null, null);
        active.put(key, entry);
        repository.revoke(playerId, type, now, actor + ":replacement");
        repository.save(entry);
        return entry;
    }

    public ModerationEntry active(UUID playerId, PunishmentType type) {
        Key key = new Key(playerId, type);
        ModerationEntry entry = active.get(key);
        if (entry == null) return null;
        Instant now = Instant.now();
        if (!entry.active() || entry.expired(now)) {
            if (active.remove(key, entry)) repository.revoke(playerId, type, now, "SYSTEM:expired");
            return null;
        }
        return entry;
    }

    public boolean revoke(UUID playerId, PunishmentType type, String actor) {
        ModerationEntry removed = active.remove(new Key(playerId, type));
        repository.revoke(playerId, type, Instant.now(), actor);
        return removed != null;
    }

    public List<ModerationEntry> history(UUID playerId, int limit) {
        return repository.history(playerId, limit);
    }

    public static String formatRemaining(ModerationEntry entry) {
        long seconds = entry.remainingSeconds(Instant.now());
        long days = seconds / 86_400; seconds %= 86_400;
        long hours = seconds / 3_600; seconds %= 3_600;
        long minutes = seconds / 60; seconds %= 60;
        if (days > 0) return days + "d " + hours + "h";
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }

    private record Key(UUID playerId, PunishmentType type) { }
}
