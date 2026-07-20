package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.Vec3;
import dev.zelrah.anticheat.util.MathUtil;

public final class PredictionEngine {
    public Vec3 predict(MovementSnapshot previous, EnvironmentState environment) {
        Vec3 delta = previous.delta();
        double friction = environment.ice() ? 0.98 : environment.slime() ? 0.8 : 0.91;
        double gravity = environment.liquid() ? 0.02 : 0.08;
        double verticalDrag = environment.liquid() ? 0.8 : 0.98;
        double x = delta.x() * friction;
        double z = delta.z() * friction;
        double y = (delta.y() - gravity) * verticalDrag;
        if (previous.clientGround() && Math.abs(y) < 0.08) y = 0.0;
        if (environment.climbable()) y = MathUtil.clamp(y, -0.15, 0.2);
        return previous.to().add(new Vec3(x, y, z));
    }
}
