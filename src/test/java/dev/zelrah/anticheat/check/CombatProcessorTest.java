package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.processor.CombatProcessor;
import dev.zelrah.anticheat.processor.RotationProcessor;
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
        assertTrue(processor.current().intervalPatternScore() > 0.9);
        assertEquals(0.0, processor.current().intervalEntropy(), 0.001);
    }

    @Test
    void recognizesRepeatingMultiIntervalPattern() {
        CombatProcessor processor = new CombatProcessor();
        long time = 100_000_000L;
        for (int i = 0; i < 70; i++) {
            time += (i & 1) == 0 ? 85_000_000L : 115_000_000L;
            processor.process(attack(i + 1, time));
        }
        assertTrue(processor.current().intervalSamples() >= 60);
        assertTrue(processor.current().intervalPatternScore() > 0.95);
        assertTrue(processor.current().intervalEntropy() < 0.40);
        assertTrue(processor.current().intervalStdDev() > 10.0);
    }

    @Test
    void variedHumanLikeIntervalsDoNotLookPeriodic() {
        CombatProcessor processor = new CombatProcessor();
        long time = 100_000_000L;
        long state = 0x5EEDL;
        for (int i = 0; i < 75; i++) {
            state = (state * 1_103_515_245L + 12_345L) & 0x7fff_ffffL;
            time += (65L + ((state >>> 8) % 105L)) * 1_000_000L;
            processor.process(attack(i + 1, time));
        }
        assertTrue(processor.current().intervalEntropy() > 0.60);
        assertTrue(processor.current().intervalPatternScore() < 0.55);
    }

    @Test
    void recordsMovementSilenceAndRotationTravelOncePerAttack() {
        CombatProcessor combat = new CombatProcessor();
        RotationProcessor rotation = new RotationProcessor();
        PacketFrame first = rotation(1, 50_000_000L, 20.0F);
        rotation.process(first);
        combat.process(first, rotation.current());
        PacketFrame second = rotation(2, 100_000_000L, 35.0F);
        rotation.process(second);
        combat.process(second, rotation.current());
        combat.process(attack(3, 150_000_000L), rotation.current());

        assertEquals(2, combat.current().movementPacketsSinceAttack());
        assertEquals(2, combat.current().rotationPacketsSinceAttack());
        assertEquals(35.0, combat.current().rotationTravelSinceAttack(), 0.01);
        assertEquals(50.0, combat.current().movementSilenceMillis(), 0.01);
    }

    private static PacketFrame attack(long sequence, long time) {
        return PacketFrame.action(sequence, time, PacketKind.ATTACK,
                new ActionData(2, 0, 0, 0, -1, false, 0));
    }

    private static PacketFrame rotation(long sequence, long time, float yaw) {
        return PacketFrame.movement(sequence, time, PacketKind.ROTATION,
                new MovementData(Vec3.ZERO, yaw, 0.0F, false, true, true));
    }
}
