package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.TestFixtures;
import dev.zelrah.anticheat.checks.movement.ElytraA;
import dev.zelrah.anticheat.checks.movement.SpeedA;
import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.packet.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LegitimateScenarioTest {
    @Test
    void speedPotionMovementDoesNotBuffer() {
        SpeedA speed = new SpeedA();
        PlayerSession session = TestFixtures.session(List.of(speed)).session();
        session.collision().update(TestFixtures.environment(false, false, false, 1));
        session.process(move(1, 0.40, 0, 0));
        assertEquals(0.0, speed.buffer());
    }

    @Test
    void slimeAndIceMovementAreExemptFromSpeedHeuristic() {
        SpeedA speed = new SpeedA();
        PlayerSession session = TestFixtures.session(List.of(speed)).session();
        session.collision().update(TestFixtures.environment(false, true, false, 0));
        session.process(move(1, 0.9, 0.8, 0));
        session.collision().update(TestFixtures.environment(true, false, false, 0));
        session.process(move(2, 1.8, 0.8, 0));
        assertEquals(0.0, speed.buffer());
    }

    @Test
    void legitimateElytraCruiseDoesNotBuffer() {
        ElytraA elytra = new ElytraA();
        PlayerSession session = TestFixtures.session(List.of(elytra)).session();
        session.collision().update(TestFixtures.environment(false, false, true, 0));
        session.process(move(1, 1.8, -0.2, 0));
        session.process(move(2, 3.7, -0.45, 0));
        assertEquals(0.0, elytra.buffer());
    }

    private static PacketFrame move(long sequence, double x, double y, double z) {
        return PacketFrame.movement(sequence, sequence * 50_000_000L, PacketKind.MOVE,
                new MovementData(new Vec3(x, y, z), 0, 0, true, false, false));
    }
}
