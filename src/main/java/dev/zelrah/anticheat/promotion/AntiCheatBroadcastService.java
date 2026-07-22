package dev.zelrah.anticheat.promotion;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.LongBinaryOperator;

/**
 * Main-thread state machine for low-frequency security broadcasts. Database work is deliberately
 * left to the caller: {@link #begin(long, int)} only claims a due broadcast, and
 * {@link #complete(long, long, int)} renders the result after the asynchronous count completes.
 */
public final class AntiCheatBroadcastService {
    public static final long NO_BROADCAST = -1L;
    private static final long EMPTY_SERVER_RETRY_NANOS = 60_000_000_000L;
    private final BiFunction<String, Map<String, String>, String> renderer;
    private final Consumer<String> broadcaster;
    private final LongBinaryOperator delaySelector;
    private AntiCheatBroadcastConfig config = AntiCheatBroadcastConfig.disabled();
    private long generation;
    private long nextBroadcastNanos = Long.MAX_VALUE;
    private boolean queryInFlight;

    public AntiCheatBroadcastService(BiFunction<String, Map<String, String>, String> renderer,
                                     Consumer<String> broadcaster) {
        this(renderer, broadcaster, AntiCheatBroadcastService::randomDelay);
    }

    AntiCheatBroadcastService(BiFunction<String, Map<String, String>, String> renderer,
                              Consumer<String> broadcaster, LongBinaryOperator delaySelector) {
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
        this.delaySelector = Objects.requireNonNull(delaySelector, "delaySelector");
    }

    public void configure(AntiCheatBroadcastConfig config, long nowNanos) {
        this.config = Objects.requireNonNull(config, "config");
        generation++;
        queryInFlight = false;
        nextBroadcastNanos = config.enabled() ? scheduleAfter(nowNanos) : Long.MAX_VALUE;
    }

    /** Returns a generation token when an async count should start, otherwise {@link #NO_BROADCAST}. */
    public long begin(long nowNanos, int onlinePlayers) {
        AntiCheatBroadcastConfig current = config;
        if (!current.enabled() || queryInFlight || nowNanos < nextBroadcastNanos) return NO_BROADCAST;
        if (onlinePlayers < current.minimumOnlinePlayers()) {
            nextBroadcastNanos = saturatingAdd(nowNanos, EMPTY_SERVER_RETRY_NANOS);
            return NO_BROADCAST;
        }
        queryInFlight = true;
        nextBroadcastNanos = scheduleAfter(nowNanos);
        return generation;
    }

    /** Completes a claimed broadcast on the main thread. Stale completions after reload are ignored. */
    public void complete(long token, long distinctBannedPlayers, int onlinePlayers) {
        if (token != generation) return;
        queryInFlight = false;
        AntiCheatBroadcastConfig current = config;
        if (!current.enabled() || onlinePlayers < current.minimumOnlinePlayers()) return;
        long safeCount = Math.max(0L, distinctBannedPlayers);
        String key = safeCount == 0L ? "anticheat-broadcast-ready" : "anticheat-broadcast-statistics";
        broadcaster.accept(renderer.apply(key, Map.of("bans", Long.toString(safeCount))));
    }

    private long scheduleAfter(long nowNanos) {
        long minimum = millisToNanos(config.minimumIntervalMillis());
        long maximum = millisToNanos(config.maximumIntervalMillis());
        long selected = delaySelector.applyAsLong(minimum, maximum);
        if (selected < minimum) selected = minimum;
        else if (selected > maximum) selected = maximum;
        return saturatingAdd(nowNanos, selected);
    }

    private static long millisToNanos(long millis) {
        return millis > Long.MAX_VALUE / 1_000_000L ? Long.MAX_VALUE : millis * 1_000_000L;
    }

    private static long randomDelay(long minimum, long maximum) {
        if (minimum == maximum) return minimum;
        if (maximum == Long.MAX_VALUE) return ThreadLocalRandom.current().nextLong(minimum, maximum);
        return ThreadLocalRandom.current().nextLong(minimum, maximum + 1L);
    }

    private static long saturatingAdd(long left, long right) {
        return right > 0L && left > Long.MAX_VALUE - right ? Long.MAX_VALUE : left + right;
    }
}
