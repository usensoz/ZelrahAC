package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.ActionData;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameplayProcessorTest {
    @Test
    void classifiesCombatWithoutUsingItAsGuilt() {
        GameplayProcessor processor = new GameplayProcessor();
        MovementSnapshot movement = MovementSnapshot.ZERO;
        long start = 1_000_000_000L;
        for (int i = 0; i < 20; i++) {
            long now = start + i * 100_000_000L;
            processor.process(PacketFrame.action(i + 1, now, PacketKind.ATTACK,
                    new ActionData(2, 0, 0, 0, -1, false, 0)), movement);
        }
        GameplaySnapshot snapshot = processor.current(start + 2_000_000_000L);
        assertEquals(GameplayStyle.PVP, snapshot.style());
        assertTrue(snapshot.attacksPerSecond() > 5.0);
    }

    @Test
    void lagCatchupIsReportedAsNetworkBurst() {
        GameplayProcessor processor = new GameplayProcessor();
        MovementSnapshot movement = MovementSnapshot.ZERO;
        processor.process(PacketFrame.action(1, 1_000_000_000L, PacketKind.SWING, ActionData.NONE), movement);
        processor.process(PacketFrame.action(2, 1_400_000_000L, PacketKind.SWING, ActionData.NONE), movement);
        for (int i = 0; i < 5; i++) processor.process(PacketFrame.action(3 + i,
                1_401_000_000L + i * 1_000_000L, PacketKind.SWING, ActionData.NONE), movement);
        assertTrue(processor.current(1_500_000_000L).networkBurstRatio() > 0.0);
    }
}
