package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class LatencyProcessor {
    private static final int TIMER_WINDOW = 80;
    private static final int LOSS_WINDOW = 64;
    private static final long EXPECTED_MOVEMENT_NANOS = 50_000_000L;
    private static final long TRANSACTION_TIMEOUT_NANOS = 5_000_000_000L;
    private static final int MAXIMUM_OUTSTANDING = 32;

    private final Map<Long, Long> transactions = new HashMap<>();
    private final long[] movementTimes = new long[TIMER_WINDOW];
    private final boolean[] transactionOutcomes = new boolean[LOSS_WINDOW];
    private long lastMovementNanos;
    private long lastTransactionNanos;
    private long lagBurstUntil;
    private long serverLagUntil;
    private double ping;
    private double jitter;
    private double timerBalance;
    private double lagCreditMillis;
    private double tps = 20.0;
    private double tickMillis = 50.0;
    private int movementCursor;
    private int movementSamples;
    private int movementPackets;
    private int pingSamples;
    private int outcomeCursor;
    private int outcomeSamples;
    private int successfulOutcomes;
    private LatencySnapshot snapshot = LatencySnapshot.DEFAULT;

    public synchronized void sentTransaction(long id, long nanoTime) {
        expireTransactions(nanoTime);
        if (transactions.size() >= MAXIMUM_OUTSTANDING) removeOldestTransaction();
        transactions.put(id, nanoTime);
        refresh(nanoTime);
    }

    public synchronized void process(PacketFrame frame) {
        long now = frame.nanoTime();
        if (frame.isMovement()) {
            if (++movementPackets % 20 == 0) expireTransactions(now);
            processMovement(now);
        } else if (frame.kind() == PacketKind.TRANSACTION_RESPONSE) {
            Long sentAt = transactions.remove(frame.transaction().id());
            if (sentAt != null) {
                double sample = Math.max(0.0, (now - sentAt) / 1_000_000.0);
                double previousPing = ping;
                ping = pingSamples == 0 ? sample : ping * 0.82 + sample * 0.18;
                jitter = pingSamples == 0 ? 0.0 : jitter * 0.82 + Math.abs(sample - previousPing) * 0.18;
                pingSamples++;
                lastTransactionNanos = now;
                recordOutcome(true);
            }
        }
        refresh(now);
    }

    private void processMovement(long now) {
        if (lastMovementNanos != 0) {
            long intervalNanos = Math.max(0, now - lastMovementNanos);
            double intervalMillis = intervalNanos / 1_000_000.0;
            if (intervalNanos > 200_000_000L) {
                lagCreditMillis = Math.min(2_000.0, lagCreditMillis + intervalMillis - 50.0);
                lagBurstUntil = Math.max(lagBurstUntil, now + 1_500_000_000L);
                timerBalance = Math.max(-1_500.0, timerBalance + 50.0 - intervalMillis);
            } else if (intervalNanos < 15_000_000L && lagCreditMillis > 0.0) {
                lagCreditMillis = Math.max(0.0, lagCreditMillis - (50.0 - intervalMillis));
                lagBurstUntil = Math.max(lagBurstUntil, now + 750_000_000L);
            } else {
                timerBalance = clamp(timerBalance + 50.0 - intervalMillis, -1_500.0, 1_500.0);
                lagCreditMillis = Math.max(0.0, lagCreditMillis - 2.5);
            }
        }
        lastMovementNanos = now;
        movementTimes[movementCursor] = now;
        movementCursor = (movementCursor + 1) % movementTimes.length;
        if (movementSamples < movementTimes.length) movementSamples++;
    }

    private void expireTransactions(long now) {
        long cutoff = now - TRANSACTION_TIMEOUT_NANOS;
        Iterator<Map.Entry<Long, Long>> iterator = transactions.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue() < cutoff) {
                iterator.remove();
                recordOutcome(false);
            }
        }
    }

    private void removeOldestTransaction() {
        long oldestId = 0;
        long oldestTime = Long.MAX_VALUE;
        for (Map.Entry<Long, Long> entry : transactions.entrySet()) {
            if (entry.getValue() < oldestTime) {
                oldestTime = entry.getValue();
                oldestId = entry.getKey();
            }
        }
        if (oldestTime != Long.MAX_VALUE) {
            transactions.remove(oldestId);
            recordOutcome(false);
        }
    }

    private void recordOutcome(boolean success) {
        if (outcomeSamples == transactionOutcomes.length && transactionOutcomes[outcomeCursor]) successfulOutcomes--;
        transactionOutcomes[outcomeCursor] = success;
        if (success) successfulOutcomes++;
        outcomeCursor = (outcomeCursor + 1) % transactionOutcomes.length;
        if (outcomeSamples < transactionOutcomes.length) outcomeSamples++;
    }

    private void refresh(long now) {
        double loss = outcomeSamples == 0 ? 0.0 : 1.0 - successfulOutcomes / (double) outcomeSamples;
        double timerRatio = timerRatio(now);
        double movementPps = timerRatio <= 0.0 ? 0.0 : timerRatio * 20.0;
        boolean lagBurst = now < lagBurstUntil;
        boolean serverLag = now < serverLagUntil || tps < 18.5 || tickMillis > 75.0;
        double maximumJitter = Math.max(75.0, ping * 0.35 + 20.0);
        boolean recentTransaction = lastTransactionNanos != 0 && now - lastTransactionNanos <= 3_500_000_000L;
        boolean timerReliable = movementSamples >= 60 && pingSamples >= 3 && ping <= 250.0 && jitter <= maximumJitter
                && loss <= 0.08 && transactions.size() <= 6 && recentTransaction && !lagBurst && !serverLag;
        snapshot = new LatencySnapshot(ping, jitter, loss, timerBalance, tps, lastTransactionNanos,
                transactions.size(), timerRatio, movementPps, timerReliable, lagBurst, serverLag, movementSamples);
    }

    private double timerRatio(long now) {
        if (movementSamples < 2) return 1.0;
        int oldestIndex = movementSamples == movementTimes.length ? movementCursor : 0;
        long oldest = movementTimes[oldestIndex];
        long actual = now - oldest;
        if (oldest == 0 || actual <= 0) return 1.0;
        long expected = (long) (movementSamples - 1) * EXPECTED_MOVEMENT_NANOS;
        return clamp(expected / (double) actual, 0.0, 5.0);
    }

    public LatencySnapshot current() {
        return snapshot;
    }

    public synchronized void setTps(double tps) {
        setServerTiming(tps, tps < 18.5 ? 100.0 : 50.0, System.nanoTime());
    }

    public synchronized void setServerTiming(double tps, double tickMillis, long now) {
        this.tps = clamp(tps, 0.0, 20.0);
        this.tickMillis = Math.max(0.0, tickMillis);
        if (this.tps < 18.5 || tickMillis > 75.0) serverLagUntil = Math.max(serverLagUntil, now + 2_000_000_000L);
        refresh(now);
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
