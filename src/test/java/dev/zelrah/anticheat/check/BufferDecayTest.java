package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.TestFixtures;
import dev.zelrah.anticheat.packet.*;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class BufferDecayTest {
    @Test
    void requiresRepeatedEvidenceAndDecays() {
        ProbeCheck check = new ProbeCheck();
        check.settings(new CheckSettings(true, false, false, 1.5, 10, 0.25, 1, 5000));
        TestFixtures.Bundle bundle = TestFixtures.session(java.util.List.of(check));
        AtomicInteger flags = new AtomicInteger();
        bundle.violations().addListener(ignored -> flags.incrementAndGet());
        bundle.session().process(move(1, 1.0));
        assertEquals(0, flags.get());
        bundle.session().process(move(2, 1.0));
        assertEquals(1, flags.get());
        double before = check.buffer();
        bundle.session().process(move(3, 0.0));
        assertTrue(check.buffer() < before);
    }

    @Test
    void repeatedEvidenceCannotSpamViolationsEveryPacket() {
        ProbeCheck check = new ProbeCheck();
        check.settings(new CheckSettings(true, false, false, 1, 10, 0, 1, 5000));
        TestFixtures.Bundle bundle = TestFixtures.session(java.util.List.of(check));
        AtomicInteger flags = new AtomicInteger();
        bundle.violations().addListener(ignored -> flags.incrementAndGet());
        for (int i = 1; i <= 20; i++) bundle.session().process(move(i, 1.0));
        assertEquals(1, flags.get());
        bundle.session().process(PacketFrame.movement(21, 1_100_000_000L, PacketKind.MOVE,
                new MovementData(new Vec3(0, 1, 0), 0, 0, true, false, false)));
        assertEquals(2, flags.get());
    }

    private static PacketFrame move(long sequence, double y) {
        return PacketFrame.movement(sequence, sequence * 50_000_000L, PacketKind.MOVE,
                new MovementData(new Vec3(0, y, 0), 0, 0, true, false, false));
    }

    private static final class ProbeCheck extends AbstractCheck {
        private ProbeCheck() { super("Probe", "A", CheckCategory.PLAYER, "test"); }
        protected CheckResult evaluate(PacketFrame frame, CheckContext context) {
            return frame.isMovement() && frame.movement().position().y() > 0.5 ? fail(1, 80, "probe") : pass();
        }
    }
}
