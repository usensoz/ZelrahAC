package dev.zelrah.anticheat.processor;

public record LatencySnapshot(double pingMillis, double jitterMillis, double packetLoss, double timerBalanceMillis,
                              double tps, long lastTransactionNanos, int outstandingTransactions,
                              double timerRatio, double movementPacketsPerSecond, boolean timerReliable,
                              boolean lagBurst, boolean serverLag, int timerSamples) {
    public static final LatencySnapshot DEFAULT = new LatencySnapshot(0, 0, 0, 0, 20.0, 0, 0,
            1.0, 20.0, false, false, false, 0);
}
