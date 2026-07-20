package dev.zelrah.anticheat.data;

import dev.zelrah.anticheat.TestFixtures;
import dev.zelrah.anticheat.packet.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SessionTransitionTest {
    @Test
    void teleportResetsMovementOrigin() {
        TestFixtures.Bundle bundle = TestFixtures.session(List.of());
        Vec3 target = new Vec3(100, 70, -40);
        bundle.session().process(PacketFrame.velocity(1, System.nanoTime(), PacketKind.SERVER_TELEPORT, target));
        assertEquals(target, bundle.session().movement().current().to());
        assertTrue(bundle.session().recentlyTeleported(1000));
    }

    @Test
    void worldChangeWindowIsTracked() {
        TestFixtures.Bundle bundle = TestFixtures.session(List.of());
        bundle.session().process(PacketFrame.action(1, System.nanoTime(), PacketKind.WORLD_CHANGE, ActionData.NONE));
        assertTrue(bundle.session().recentlyChangedWorld(1000));
    }

    @Test
    void velocityIsComparedAcrossTicks() {
        TestFixtures.Bundle bundle = TestFixtures.session(List.of());
        bundle.session().process(PacketFrame.velocity(1, 1, PacketKind.SERVER_VELOCITY, new Vec3(0.5, 0.4, 0)));
        bundle.session().process(PacketFrame.movement(2, 50_000_000, PacketKind.MOVE,
                new MovementData(new Vec3(0.25, 0.2, 0), 0, 0, true, false, false)));
        assertTrue(bundle.session().velocity().current().active());
        assertEquals(0.5, bundle.session().velocity().current().horizontalRatio(), 0.01);
    }
}
