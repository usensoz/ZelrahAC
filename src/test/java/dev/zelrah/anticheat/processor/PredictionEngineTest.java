package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.TestFixtures;
import dev.zelrah.anticheat.packet.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PredictionEngineTest {
    @Test
    void appliesVanillaGravityAndDrag() {
        MovementSnapshot previous = new MovementSnapshot(1, Vec3.ZERO, new Vec3(0, 10, 0),
                new Vec3(0.2, 0.42, 0.1), Vec3.ZERO, 0, 0.22, 0.42, false, true, 1, 0);
        Vec3 predicted = new PredictionEngine().predict(previous, TestFixtures.environment());
        assertEquals(10.3332, predicted.y(), 1.0E-6);
        assertEquals(0.182, predicted.x(), 1.0E-6);
    }

    @Test
    void climbableVerticalMotionIsClamped() {
        EnvironmentState base = TestFixtures.environment();
        EnvironmentState climbable = new EnvironmentState(true, false, false, false, false, false, true,
                false, false, false, false, false, false, false, false, true, false, 0, 0, 0, 0.1);
        MovementSnapshot previous = new MovementSnapshot(1, Vec3.ZERO, Vec3.ZERO, new Vec3(0, 1, 0),
                Vec3.ZERO, 0, 0, 1, false, false, 2, 0);
        assertEquals(0.2, new PredictionEngine().predict(previous, climbable).y(), 1.0E-9);
        assertNotNull(base);
    }
}
