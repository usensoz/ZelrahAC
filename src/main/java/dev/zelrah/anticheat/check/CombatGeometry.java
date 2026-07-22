package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.packet.Vec3;
import dev.zelrah.anticheat.world.BoundingBox;
import dev.zelrah.anticheat.world.PositionSample;
import dev.zelrah.anticheat.world.RayTraceEngine;

public final class CombatGeometry {
    private static final RayTraceEngine RAY = new RayTraceEngine();

    private CombatGeometry() {
    }

    public static Sample sample(CheckContext context, int targetId, long attackNanos) {
        return context.combatGeometry(targetId, attackNanos);
    }

    static Sample compute(CheckContext context, int targetId, long attackNanos) {
        long rewind = (long) (context.latency().pingMillis() * 0.5 * 1_000_000.0);
        long targetNanos = attackNanos - rewind;
        PositionSample target = context.session().services().positions().at(targetId, targetNanos);
        if (target == null) return null;
        double historyDeltaMillis = Math.abs(target.nanoTime() - targetNanos) / 1_000_000.0;
        double maximumHistoryDelta = 180.0 + Math.min(120.0, context.latency().jitterMillis() * 1.5);
        if (historyDeltaMillis > maximumHistoryDelta) return null;
        Vec3 eye = context.movement().to().add(new Vec3(0.0, 1.62, 0.0));
        Vec3 look = RAY.lookVector(context.rotation().yaw(), context.rotation().pitch());
        double expansion = 0.04 + Math.min(0.08, context.latency().jitterMillis() / 1000.0);
        BoundingBox box = BoundingBox.player(target.position(), expansion);
        double distance = RAY.intersectDistance(eye, look, box, 8.0);
        Vec3 center = target.position().add(new Vec3(0.0, 0.9, 0.0));
        double aimError = CheckUtil.rotationDistanceTo(eye,
                center, context.rotation().yaw(), context.rotation().pitch());
        double directDistance = Math.sqrt(center.subtract(eye).lengthSquared());
        return new Sample(target.position(), distance, directDistance, aimError, historyDeltaMillis, box);
    }

    public static double angularSeparation(CheckContext context, int firstTargetId, int secondTargetId,
                                           long attackNanos) {
        Sample second = sample(context, secondTargetId, attackNanos);
        if (second == null) return Double.NaN;
        long rewind = (long) (context.latency().pingMillis() * 0.5 * 1_000_000.0);
        long targetNanos = attackNanos - rewind;
        PositionSample first = context.session().services().positions().at(firstTargetId, targetNanos);
        if (first == null) return Double.NaN;
        double historyDeltaMillis = Math.abs(first.nanoTime() - targetNanos) / 1_000_000.0;
        double maximumHistoryDelta = 180.0 + Math.min(120.0, context.latency().jitterMillis() * 1.5);
        if (historyDeltaMillis > maximumHistoryDelta) return Double.NaN;
        Vec3 eye = context.movement().to().add(new Vec3(0.0, 1.62, 0.0));
        Vec3 firstDirection = first.position().add(new Vec3(0.0, 0.9, 0.0)).subtract(eye);
        Vec3 secondDirection = second.target().add(new Vec3(0.0, 0.9, 0.0)).subtract(eye);
        double denominator = Math.sqrt(firstDirection.lengthSquared() * secondDirection.lengthSquared());
        if (denominator < 1.0E-9) return Double.NaN;
        double dot = firstDirection.x() * secondDirection.x()
                + firstDirection.y() * secondDirection.y()
                + firstDirection.z() * secondDirection.z();
        double cosine = Math.max(-1.0, Math.min(1.0, dot / denominator));
        return Math.toDegrees(Math.acos(cosine));
    }

    public record Sample(Vec3 target, double distance, double directDistance, double aimError,
                         double historyDeltaMillis, BoundingBox box) {
        public boolean missed() { return !Double.isFinite(distance); }
    }
}
