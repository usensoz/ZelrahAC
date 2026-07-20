package dev.zelrah.anticheat.world;

import dev.zelrah.anticheat.packet.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RayTraceEngineTest {
    private final RayTraceEngine ray = new RayTraceEngine();

    @Test
    void intersectsPlayerBoxAtExpectedDistance() {
        double distance = ray.intersectDistance(new Vec3(0, 1.62, 0), new Vec3(0, 0, 1),
                BoundingBox.player(new Vec3(0, 0, 3), 0), 6);
        assertEquals(2.7, distance, 1.0E-9);
    }

    @Test
    void missesOffAxisBox() {
        double distance = ray.intersectDistance(new Vec3(0, 1.62, 0), new Vec3(1, 0, 0),
                BoundingBox.player(new Vec3(0, 0, 3), 0), 6);
        assertEquals(Double.POSITIVE_INFINITY, distance);
    }

    @Test
    void yawZeroLooksPositiveZ() {
        Vec3 look = ray.lookVector(0, 0);
        assertEquals(0, look.x(), 1.0E-9);
        assertEquals(1, look.z(), 1.0E-9);
    }
}
