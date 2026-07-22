package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;
import dev.zelrah.anticheat.packet.Vec3;
import dev.zelrah.anticheat.processor.EnvironmentState;
import dev.zelrah.anticheat.processor.MovementSnapshot;

import java.util.Locale;

public final class CheckUtil {
    private CheckUtil() {
    }

    public static boolean movementReady(PacketFrame frame, CheckContext context) {
        EnvironmentState environment = context.environment();
        return frame.isMovement() && frame.movement().positionChanged() && environment.chunkLoaded();
    }

    public static boolean cleanMovement(CheckContext context) {
        EnvironmentState environment = context.environment();
        return !environment.unstableMovement() && !context.velocity().active();
    }

    public static String values(String labelA, double valueA, String labelB, double valueB) {
        return String.format(Locale.ROOT, "%s=%.5f %s=%.5f", labelA, valueA, labelB, valueB);
    }

    public static double rotationDistanceTo(Vec3 from, Vec3 target, float yaw, float pitch) {
        Vec3 delta = target.subtract(from);
        double horizontal = Math.sqrt(delta.x() * delta.x() + delta.z() * delta.z());
        float expectedYaw = (float) Math.toDegrees(Math.atan2(-delta.x(), delta.z()));
        float expectedPitch = (float) -Math.toDegrees(Math.atan2(delta.y(), horizontal));
        double yawDifference = Math.abs(dev.zelrah.anticheat.util.MathUtil.wrapDegrees(yaw - expectedYaw));
        double pitchDifference = Math.abs(pitch - expectedPitch);
        return Math.hypot(yawDifference, pitchDifference);
    }

    public static boolean combat(PacketFrame frame) {
        return frame.kind() == PacketKind.ATTACK;
    }

    public static boolean stableCombatNetwork(CheckContext context, double maximumJitter,
                                              double maximumPacketLoss) {
        return !context.latency().lagBurst() && !context.latency().serverLag()
                && context.latency().jitterMillis() <= maximumJitter
                && context.latency().packetLoss() <= maximumPacketLoss
                && context.latency().outstandingTransactions() <= 6;
    }

    public static double allowedHorizontal(CheckContext context) {
        EnvironmentState e = context.environment();
        double base = 0.36 * Math.max(1.0, e.movementAttribute() / 0.1);
        base *= 1.0 + Math.max(0, e.speedAmplifier()) * 0.2;
        if (!context.movement().clientGround()) base += 0.08;
        return base;
    }

    public static boolean descending(MovementSnapshot movement) {
        return movement.vertical() < -0.02;
    }
}
