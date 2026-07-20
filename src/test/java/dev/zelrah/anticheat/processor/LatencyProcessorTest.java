package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.MovementData;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LatencyProcessorTest {
    @Test
    void stableFastClockBecomesMeasurable() {
        LatencyProcessor processor = new LatencyProcessor();
        feedClock(processor, 100_000_000L, 45_000_000L);
        LatencySnapshot snapshot = processor.current();
        assertTrue(snapshot.timerReliable());
        assertTrue(snapshot.timerRatio() > 1.09);
        assertTrue(snapshot.timerBalanceMillis() > 240.0);
    }

    @Test
    void highPingNeverBecomesTimerEvidence() {
        LatencyProcessor processor = new LatencyProcessor();
        feedClock(processor, 400_000_000L, 45_000_000L);
        LatencySnapshot snapshot = processor.current();
        assertTrue(snapshot.pingMillis() > 350.0);
        assertFalse(snapshot.timerReliable());
    }

    @Test
    void lagCatchupBurstReceivesGrace() {
        LatencyProcessor processor = new LatencyProcessor();
        long now = 1_000_000_000L;
        for (int i = 0; i < 60; i++) {
            now += 50_000_000L;
            processor.process(movement(i + 1, now));
        }
        now += 500_000_000L;
        processor.process(movement(61, now));
        for (int i = 0; i < 8; i++) {
            now += 2_000_000L;
            processor.process(movement(62 + i, now));
        }
        assertTrue(processor.current().lagBurst());
        assertFalse(processor.current().timerReliable());
    }

    @Test
    void lowTpsCreatesTimerGrace() {
        LatencyProcessor processor = new LatencyProcessor();
        processor.setServerTiming(16.0, 80.0, 1_000_000_000L);
        assertTrue(processor.current().serverLag());
        assertFalse(processor.current().timerReliable());
    }

    private static void feedClock(LatencyProcessor processor, long roundTrip, long movementInterval) {
        long now = 1_000_000_000L;
        for (int i = 0; i < 80; i++) {
            now += movementInterval;
            if (i == 10 || i == 35 || i == 60) {
                long id = i + 1L;
                processor.sentTransaction(id, now - roundTrip);
                processor.process(PacketFrame.transaction(10_000 + i, now, PacketKind.TRANSACTION_RESPONSE, id, true));
            }
            processor.process(movement(i + 1, now));
        }
    }

    private static PacketFrame movement(long sequence, long now) {
        return PacketFrame.movement(sequence, now, PacketKind.FLYING, MovementData.flying(true));
    }
}
