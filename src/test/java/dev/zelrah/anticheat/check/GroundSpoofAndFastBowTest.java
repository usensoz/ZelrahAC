package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.TestFixtures;
import dev.zelrah.anticheat.checks.combat.FastBowA;
import dev.zelrah.anticheat.checks.movement.GroundSpoofA;
import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.packet.*;
import dev.zelrah.anticheat.processor.EnvironmentState;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroundSpoofAndFastBowTest {
    @Test
    void groundSpoofRequiresSustainedFreshCollisionMismatch() {
        GroundSpoofA check = new GroundSpoofA();
        check.settings(new CheckSettings(true, false, false, 1.0, 12, 0.05, 1, 5000));
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        PlayerSession session = bundle.session();
        session.collision().update(airEnvironment());
        AtomicInteger flags = new AtomicInteger();
        bundle.violations().addListener(ignored -> flags.incrementAndGet());

        for (int i = 1; i <= 7; i++) session.process(groundMove(i));
        assertEquals(0, flags.get());
        for (int i = 8; i <= 12; i++) session.process(groundMove(i));
        assertEquals(1, flags.get());
    }

    @Test
    void groundedPlayerNeverBuildsGroundSpoofBuffer() {
        GroundSpoofA check = new GroundSpoofA();
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        bundle.session().collision().update(TestFixtures.environment());
        for (int i = 1; i <= 40; i++) bundle.session().process(groundMove(i));
        assertEquals(0.0, check.buffer());
    }

    @Test
    void releaseUseAloneIsNotTreatedAsBowShot() {
        FastBowA check = new FastBowA();
        check.settings(new CheckSettings(true, false, false, 1, 12, 0.05, 1, 5000));
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        PlayerSession session = bundle.session();
        session.process(PacketFrame.action(1, 1_000_000_000L, PacketKind.USE_ITEM, ActionData.NONE));
        session.process(PacketFrame.action(2, 1_050_000_000L, PacketKind.RELEASE_USE_ITEM, ActionData.NONE));
        assertEquals(0.0, check.buffer());
    }

    @Test
    void serverConfirmedFullForceShotCanProduceFastBowEvidence() {
        FastBowA check = new FastBowA();
        check.settings(new CheckSettings(true, false, false, 0.5, 12, 0.05, 1, 5000));
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        PlayerSession session = bundle.session();
        session.process(PacketFrame.action(1, 1_000_000_000L, PacketKind.USE_ITEM, ActionData.NONE));
        session.process(PacketFrame.scalar(2, 1_100_000_000L, PacketKind.BOW_SHOT, 1.0));
        assertTrue(check.buffer() > 0.0);
    }

    private static PacketFrame groundMove(long sequence) {
        return PacketFrame.movement(sequence, sequence * 50_000_000L, PacketKind.MOVE,
                new MovementData(new Vec3(sequence * 0.05, 64, 0), 0, 0, true, false, true));
    }

    private static EnvironmentState airEnvironment() {
        return new EnvironmentState(true, false, false, false, false, false, false, false, false,
                false, false, false, false, false, false, false, false, 0, 0, 0, 0.1);
    }
}
