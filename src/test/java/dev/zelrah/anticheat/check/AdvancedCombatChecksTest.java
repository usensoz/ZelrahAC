package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.TestFixtures;
import dev.zelrah.anticheat.checks.combat.AimAssistB;
import dev.zelrah.anticheat.checks.combat.BackTrackA;
import dev.zelrah.anticheat.checks.combat.KillAuraB;
import dev.zelrah.anticheat.checks.combat.ReachB;
import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.packet.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdvancedCombatChecksTest {
    private static final CheckSettings OBSERVE = new CheckSettings(
            true, false, false, 100.0, 100.0, 0.0, 1.0, 5_000);

    @Test
    void killAuraDetectsOffRaySwitchWithoutRequiredRotation() {
        KillAuraB check = new KillAuraB();
        check.settings(OBSERVE);
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        PlayerSession session = bundle.session();

        session.process(rotation(1, 50_000_000L, Vec3.ZERO, 0.0F, 0.0F));
        bundle.positions().record(2, 100_000_000L, new Vec3(0.0, 0.0, 2.6));
        session.process(attack(2, 100_000_000L, 2));
        session.process(flying(3, 150_000_000L));
        bundle.positions().record(3, 200_000_000L, new Vec3(2.6, 0.0, 0.0));
        session.process(attack(4, 200_000_000L, 3));

        assertTrue(check.buffer() > 0.0);
    }

    @Test
    void legitimateRotatedTargetSwitchDoesNotBuffer() {
        KillAuraB check = new KillAuraB();
        check.settings(OBSERVE);
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        PlayerSession session = bundle.session();

        session.process(rotation(1, 50_000_000L, Vec3.ZERO, 0.0F, 0.0F));
        bundle.positions().record(2, 100_000_000L, new Vec3(0.0, 0.0, 2.6));
        session.process(attack(2, 100_000_000L, 2));
        session.process(rotation(3, 150_000_000L, Vec3.ZERO, -90.0F, 0.0F));
        bundle.positions().record(3, 200_000_000L, new Vec3(2.6, 0.0, 0.0));
        session.process(attack(4, 200_000_000L, 3));

        assertEquals(0.0, check.buffer());
    }

    @Test
    void backTrackRequiresStableRecentTransactionWhileMovementIsSuspended() {
        BackTrackA check = new BackTrackA();
        check.settings(OBSERVE);
        PlayerSession session = TestFixtures.session(List.of(check)).session();
        session.latency().sentTransaction(7L, 10_000_000L);
        session.process(PacketFrame.transaction(1, 40_000_000L,
                PacketKind.TRANSACTION_RESPONSE, 7L, true));
        session.process(flying(2, 100_000_000L));
        session.process(attack(3, 500_000_000L, 2));
        session.process(attack(4, 600_000_000L, 2));
        session.process(attack(5, 700_000_000L, 2));

        assertTrue(check.buffer() > 0.0);
    }

    @Test
    void highPingMovementGapDoesNotTriggerBackTrack() {
        BackTrackA check = new BackTrackA();
        check.settings(OBSERVE);
        PlayerSession session = TestFixtures.session(List.of(check)).session();
        session.latency().sentTransaction(9L, 10_000_000L);
        session.process(PacketFrame.transaction(1, 310_000_000L,
                PacketKind.TRANSACTION_RESPONSE, 9L, true));
        session.process(flying(2, 320_000_000L));
        session.process(attack(3, 700_000_000L, 2));
        session.process(attack(4, 800_000_000L, 2));
        session.process(attack(5, 900_000_000L, 2));

        assertEquals(0.0, check.buffer());
    }

    @Test
    void repeatedSmallReachExcessBuildsEvidence() {
        ReachB check = new ReachB();
        check.settings(OBSERVE);
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        long time = 100_000_000L;
        for (int i = 0; i < 28; i++) {
            bundle.positions().record(2, time, new Vec3(0.0, 0.0, 3.42));
            bundle.session().process(attack(i + 1L, time, 2));
            time += 100_000_000L;
        }
        assertTrue(check.buffer() > 0.0);
    }

    @Test
    void ordinaryThreeBlockCombatDoesNotBufferReachWindow() {
        ReachB check = new ReachB();
        check.settings(OBSERVE);
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        long time = 100_000_000L;
        for (int i = 0; i < 30; i++) {
            bundle.positions().record(2, time, new Vec3(0.0, 0.0, 3.20));
            bundle.session().process(attack(i + 1L, time, 2));
            time += 100_000_000L;
        }
        assertEquals(0.0, check.buffer());
    }

    @Test
    void exactLongWindowAimLockBuildsEvidence() {
        AimAssistB check = new AimAssistB();
        check.settings(OBSERVE);
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        feedAimSeries(bundle, 36, false);
        assertTrue(check.buffer() > 0.0);
    }

    @Test
    void humanAimVarianceDoesNotBufferLongWindow() {
        AimAssistB check = new AimAssistB();
        check.settings(OBSERVE);
        TestFixtures.Bundle bundle = TestFixtures.session(List.of(check));
        feedAimSeries(bundle, 40, true);
        assertEquals(0.0, check.buffer());
    }

    private static void feedAimSeries(TestFixtures.Bundle bundle, int attacks, boolean humanVariance) {
        double playerX = 0.0;
        double idealYaw = -12.0;
        float pitch = (float) Math.toDegrees(Math.atan2(0.72, 2.5));
        double[] errors = {0.25, -1.35, 2.30, -0.70, 1.75, -2.60, 0.90, -1.95};
        long sequence = 1;
        long time = 100_000_000L;
        for (int i = 0; i < attacks; i++) {
            playerX += 0.065;
            idealYaw += (i & 1) == 0 ? 0.65 : 1.05;
            float sentYaw = (float) (idealYaw + (humanVariance ? errors[i % errors.length] : 0.0));
            Vec3 player = new Vec3(playerX, 0.0, 0.0);
            bundle.session().process(rotation(sequence++, time, player, sentYaw, pitch));
            long attackTime = time + 20_000_000L;
            double radians = Math.toRadians(idealYaw);
            Vec3 target = new Vec3(playerX - Math.sin(radians) * 2.5, 0.0,
                    Math.cos(radians) * 2.5);
            bundle.positions().record(2, attackTime, target);
            bundle.session().process(attack(sequence++, attackTime, 2));
            time += 100_000_000L;
        }
    }

    private static PacketFrame attack(long sequence, long time, int target) {
        return PacketFrame.action(sequence, time, PacketKind.ATTACK,
                new ActionData(target, 0, 0, 0, -1, false, 0));
    }

    private static PacketFrame flying(long sequence, long time) {
        return PacketFrame.movement(sequence, time, PacketKind.FLYING,
                MovementData.flying(true));
    }

    private static PacketFrame rotation(long sequence, long time, Vec3 position, float yaw, float pitch) {
        return PacketFrame.movement(sequence, time, PacketKind.MOVE_ROTATION,
                new MovementData(position, yaw, pitch, true, true, true));
    }
}
