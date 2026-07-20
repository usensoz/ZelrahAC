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
        long rewind = (long) (context.latency().pingMillis() * 0.5 * 1_000_000.0);
        PositionSample target = context.session().services().positions().at(targetId, attackNanos - rewind);
        if (target == null) return null;
        Vec3 eye = context.movement().to().add(new Vec3(0.0, 1.62, 0.0));
        Vec3 look = RAY.lookVector(context.rotation().yaw(), context.rotation().pitch());
        double expansion = 0.04 + Math.min(0.08, context.latency().jitterMillis() / 1000.0);
        BoundingBox box = BoundingBox.player(target.position(), expansion);
        double distance = RAY.intersectDistance(eye, look, box, 8.0);
        double aimError = CheckUtil.rotationDistanceTo(eye,
                target.position().add(new Vec3(0.0, 0.9, 0.0)), context.rotation().yaw(), context.rotation().pitch());
        return new Sample(target.position(), distance, aimError, box);
    }

    public record Sample(Vec3 target, double distance, double aimError, BoundingBox box) {
        public boolean missed() { return !Double.isFinite(distance); }
    }
}
