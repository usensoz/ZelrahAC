package dev.zelrah.anticheat.exemption;

import dev.zelrah.anticheat.TestFixtures;
import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkExemptionTest {
    @Test
    void lowTpsSuppressesViolation() {
        AlwaysCheck check = new AlwaysCheck();
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        AtomicInteger flags = new AtomicInteger();
        bundle.violations().addListener(ignored -> flags.incrementAndGet());
        bundle.session().latency().setTps(12.0);
        bundle.session().process(action(1));
        assertEquals(0, flags.get());
    }

    @Test
    void excessivePingSuppressesViolation() {
        AlwaysCheck check = new AlwaysCheck();
        check.settings(new CheckSettings(true, false, false, 1, 10, 0, 1, 100));
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        AtomicInteger flags = new AtomicInteger();
        bundle.violations().addListener(ignored -> flags.incrementAndGet());
        long now = System.nanoTime();
        bundle.session().latency().sentTransaction(5, now - 500_000_000L);
        bundle.session().process(PacketFrame.transaction(1, now, PacketKind.TRANSACTION_RESPONSE, 5, true));
        bundle.session().process(action(2));
        assertEquals(0, flags.get());
    }

    @Test
    void missingTransactionsBecomePacketLoss() {
        TestFixtures.Bundle bundle = TestFixtures.session(List.of());
        bundle.session().latency().sentTransaction(99, 1);
        for (int i = 1; i <= 20; i++) {
            bundle.session().process(PacketFrame.movement(i, 6_000_000_000L + i * 50_000_000L, PacketKind.FLYING,
                    MovementData.flying(true)));
        }
        assertTrue(bundle.session().latency().current().packetLoss() > 0.9);
    }

    private static PacketFrame action(long sequence) {
        return PacketFrame.action(sequence, System.nanoTime() + sequence, PacketKind.SWING, ActionData.NONE);
    }

    private static final class AlwaysCheck extends AbstractCheck {
        private AlwaysCheck() {
            super("Always", "A", CheckCategory.PLAYER, "test");
            settings(new CheckSettings(true, false, false, 1, 10, 0, 18.5, 350));
        }
        protected CheckResult evaluate(PacketFrame frame, CheckContext context) { return fail(1, 90, "always"); }
    }
}
