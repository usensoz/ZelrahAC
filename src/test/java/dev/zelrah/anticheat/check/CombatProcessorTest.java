package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.processor.CombatProcessor;
import dev.zelrah.anticheat.packet.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CombatProcessorTest {
    @Test
    void computesDistributionBeyondCps() {
        CombatProcessor processor = new CombatProcessor();
        long time = 0;
        for (int i = 0; i < 30; i++) {
            time += 100_000_000L;
            processor.process(PacketFrame.action(i + 1, time, PacketKind.ATTACK,
                    new ActionData(2, 0, 0, 0, -1, false, 0)));
        }
        assertEquals(10.0, processor.current().cps(), 0.01);
        assertTrue(processor.current().intervalStdDev() < 1.0);
        assertTrue(processor.current().intervalRepetition() > 0.9);
    }
}
