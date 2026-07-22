package dev.zelrah.anticheat.moderation;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.Objects;

public final class ModerationService {
    private final ModerationRepository repository;
    private final ConcurrentHashMap<Key, ModerationEntry> active = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<ModerationApplyListener> applyListeners = new CopyOnWriteArrayList<>();
    private final ThreadLocal<String> actorOverride = new ThreadLocal<>();

    public ModerationService(ModerationRepository repository) {
        this.repository = repository;
    }

    public void load() {
        Instant now = Instant.now();
        for (ModerationEntry entry : repository.loadActive(now)) {
            if (!entry.active() || entry.expired(now) || entry.type() == PunishmentType.KICK) continue;
            active.putIfAbsent(new Key(entry.playerId(), entry.type()), entry);
        }
    }

    public ModerationEntry apply(UUID playerId, String playerName, PunishmentType type,
                                 Duration duration, String reason, String actor) {
        if (duration.isZero() || duration.isNegative()) throw new IllegalArgumentException("duration");
        if (type == PunishmentType.KICK) throw new IllegalArgumentException("KICK is an audit-only punishment");
        Instant now = Instant.now();
        return applyUntil(playerId, playerName, type, now, now.plus(duration), reason, actor);
    }

    public ModerationEntry applyPermanent(UUID playerId, String playerName, PunishmentType type,
                                          String reason, String actor) {
        if (type == PunishmentType.KICK) throw new IllegalArgumentException("KICK cannot be permanent");
        Instant now = Instant.now();
        return applyUntil(playerId, playerName, type, now, ModerationEntry.PERMANENT_EXPIRY, reason, actor);
    }

    private ModerationEntry applyUntil(UUID playerId, String playerName, PunishmentType type, Instant now,
                                       Instant expiresAt, String reason, String actor) {
        Key key = new Key(playerId, type);
        ModerationEntry entry = new ModerationEntry(0, playerId, normalize(playerName, "Unknown"), type,
                normalize(reason, "Sebep belirtilmedi"), normalize(effectiveActor(actor), "CONSOLE"), now, expiresAt,
                true, null, null);
        active.put(key, entry);
        repository.revoke(playerId, type, now, entry.actor() + ":replacement");
        repository.save(entry);
        notifyApplied(entry);
        return entry;
    }

    public void addApplyListener(ModerationApplyListener listener) {
        applyListeners.addIfAbsent(Objects.requireNonNull(listener, "listener"));
    }

    public void removeApplyListener(ModerationApplyListener listener) {
        applyListeners.remove(listener);
    }

    /** Temporarily attributes moderation commands dispatched by ZelrahAC to their real source. */
    public void withActorOverride(String actor, Runnable action) {
        Objects.requireNonNull(action, "action");
        String previous = actorOverride.get();
        actorOverride.set(normalize(actor, "ZelrahAC"));
        try {
            action.run();
        } finally {
            if (previous == null) actorOverride.remove(); else actorOverride.set(previous);
        }
    }

    public ModerationEntry recordKick(UUID playerId, String playerName, String reason, String actor) {
        Instant now = Instant.now();
        ModerationEntry entry = new ModerationEntry(0, playerId, normalize(playerName, "Unknown"),
                PunishmentType.KICK, normalize(reason, "Sebep belirtilmedi"), normalize(actor, "CONSOLE"),
                now, now, false, now, normalize(actor, "CONSOLE"));
        repository.save(entry);
        return entry;
    }

    public ModerationEntry active(UUID playerId, PunishmentType type) {
        Key key = new Key(playerId, type);
        ModerationEntry entry = active.get(key);
        if (entry == null) return null;
        Instant now = Instant.now();
        if (!entry.active() || entry.expired(now)) {
            if (active.remove(key, entry)) repository.expire(playerId, type, now);
            return null;
        }
        return entry;
    }

    public int expireDue(Instant now) {
        int expired = 0;
        for (var item : active.entrySet()) {
            ModerationEntry entry = item.getValue();
            if (!entry.expired(now) || !active.remove(item.getKey(), entry)) continue;
            repository.expire(entry.playerId(), entry.type(), now);
            expired++;
        }
        return expired;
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
        if (entry.permanent()) return "permanent";
        long seconds = entry.remainingSeconds(Instant.now());
        long days = seconds / 86_400; seconds %= 86_400;
        long hours = seconds / 3_600; seconds %= 3_600;
        long minutes = seconds / 60; seconds %= 60;
        if (days > 0) return days + "d " + hours + "h";
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }

    public int activeCount() {
        expireDue(Instant.now());
        return active.size();
    }

    private static String normalize(String value, String fallback) {
        if (value == null) return fallback;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }

    private void notifyApplied(ModerationEntry entry) {
        for (ModerationApplyListener listener : applyListeners) {
            try {
                listener.onApplied(entry);
            } catch (RuntimeException ignored) {
                // A presentation listener must never roll back an already-persisted punishment.
            }
        }
    }

    private String effectiveActor(String supplied) {
        String override = actorOverride.get();
        return override == null ? supplied : override;
    }

    private record Key(UUID playerId, PunishmentType type) { }
}
