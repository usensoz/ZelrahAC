package dev.zelrah.anticheat.promotion;

/** Configuration for infrequent public anti-cheat status broadcasts. */
public record AntiCheatBroadcastConfig(boolean enabled, long minimumIntervalMillis,
                                       long maximumIntervalMillis, int minimumOnlinePlayers) {
    private static final long DEFAULT_MINIMUM_INTERVAL = 20 * 60_000L;
    private static final long DEFAULT_MAXIMUM_INTERVAL = 35 * 60_000L;

    public AntiCheatBroadcastConfig {
        if (minimumIntervalMillis <= 0) minimumIntervalMillis = DEFAULT_MINIMUM_INTERVAL;
        if (maximumIntervalMillis < minimumIntervalMillis) maximumIntervalMillis = minimumIntervalMillis;
        if (minimumOnlinePlayers < 0) minimumOnlinePlayers = 0;
    }

    public static AntiCheatBroadcastConfig disabled() {
        return new AntiCheatBroadcastConfig(false, DEFAULT_MINIMUM_INTERVAL,
                DEFAULT_MAXIMUM_INTERVAL, 2);
    }
}
