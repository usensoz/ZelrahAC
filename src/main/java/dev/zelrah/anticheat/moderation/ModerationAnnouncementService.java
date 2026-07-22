package dev.zelrah.anticheat.moderation;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Converts every Zelrah-owned ban or mute into one configurable public announcement. The service
 * is Bukkit-independent; callers provide main-thread execution, rendering, and broadcast sinks.
 */
public final class ModerationAnnouncementService implements ModerationApplyListener {
    private static final int DEDUPLICATION_CAPACITY = 256;
    private final BiFunction<String, Map<String, String>, String> renderer;
    private final Consumer<String> broadcaster;
    private final Consumer<Runnable> mainExecutor;
    private final LongSupplier clock;
    private final Deduplicator deduplicator = new Deduplicator(DEDUPLICATION_CAPACITY);
    private volatile ModerationAnnouncementConfig config = ModerationAnnouncementConfig.disabled();

    public ModerationAnnouncementService(BiFunction<String, Map<String, String>, String> renderer,
                                         Consumer<String> broadcaster,
                                         Consumer<Runnable> mainExecutor) {
        this(renderer, broadcaster, mainExecutor, System::nanoTime);
    }

    ModerationAnnouncementService(BiFunction<String, Map<String, String>, String> renderer,
                                  Consumer<String> broadcaster, Consumer<Runnable> mainExecutor,
                                  LongSupplier clock) {
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
        this.mainExecutor = Objects.requireNonNull(mainExecutor, "mainExecutor");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void configure(ModerationAnnouncementConfig config) {
        this.config = Objects.requireNonNull(config, "config");
        if (!config.enabled()) deduplicator.clear();
    }

    @Override
    public void onApplied(ModerationEntry entry) {
        ModerationAnnouncementConfig current = config;
        if (!shouldAnnounce(entry, current)) return;
        AnnouncementKey key = new AnnouncementKey(entry.playerId(), entry.type());
        long cooldownNanos = millisToNanos(current.duplicateCooldownMillis());
        if (!deduplicator.claim(key, clock.getAsLong(), cooldownNanos)) return;

        boolean automatic = automaticActor(entry.actor());
        String duration = entry.permanent() ? current.permanentLabel() : ModerationService.formatRemaining(entry);
        Map<String, String> replacements = Map.of(
                "player", entry.playerName(),
                "reason", entry.reason(),
                "duration", duration,
                "actor", entry.actor(),
                "source", automatic ? current.automaticLabel() : current.manualLabel(),
                "type", entry.type().name());
        String messageKey = entry.type() == PunishmentType.BAN
                ? "moderation-announcement-ban" : "moderation-announcement-mute";
        mainExecutor.accept(() -> {
            ModerationAnnouncementConfig latest = config;
            if (!shouldAnnounce(entry, latest)) return;
            broadcaster.accept(renderer.apply(messageKey, replacements));
        });
    }

    static boolean automaticActor(String actor) {
        if (actor == null) return false;
        String normalized = actor.trim();
        return normalized.equalsIgnoreCase("ZelrahAC")
                || normalized.regionMatches(true, 0, "ZelrahAC:", 0, "ZelrahAC:".length());
    }

    private static boolean shouldAnnounce(ModerationEntry entry, ModerationAnnouncementConfig config) {
        if (!config.enabled() || entry == null) return false;
        return (entry.type() == PunishmentType.BAN && config.announceBans())
                || (entry.type() == PunishmentType.MUTE && config.announceMutes());
    }

    private static long millisToNanos(long millis) {
        if (millis <= 0) return 0;
        return millis > Long.MAX_VALUE / 1_000_000L ? Long.MAX_VALUE : millis * 1_000_000L;
    }

    private record AnnouncementKey(UUID playerId, PunishmentType type) { }

    private static final class Deduplicator {
        private final AnnouncementKey[] keys;
        private final long[] times;
        private int next;

        private Deduplicator(int capacity) {
            keys = new AnnouncementKey[capacity];
            times = new long[capacity];
        }

        private synchronized boolean claim(AnnouncementKey key, long now, long cooldown) {
            for (int index = 0; index < keys.length; index++) {
                if (!key.equals(keys[index])) continue;
                long previous = times[index];
                if (cooldown > 0 && now >= previous && now - previous < cooldown) return false;
                times[index] = now;
                return true;
            }
            keys[next] = key;
            times[next] = now;
            next = (next + 1) % keys.length;
            return true;
        }

        private synchronized void clear() {
            for (int index = 0; index < keys.length; index++) keys[index] = null;
            next = 0;
        }
    }
}
