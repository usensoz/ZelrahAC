package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class HitBoxA extends AbstractCheck {
    public HitBoxA() { super("HitBox", "A", CheckCategory.COMBAT, "Attack ray misses expanded historical hitbox"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.combat(frame) || c.latency().jitterMillis() > 120 || c.session().recentlyTeleported(1500)) return pass();
        CombatGeometry.Sample sample = CombatGeometry.sample(c, frame.action().entityId(), frame.nanoTime());
        return sample != null && sample.missed() && sample.aimError() > 12.0
                ? fail(0.55, 61, CheckUtil.values("aimError", sample.aimError(), "ping", c.latency().pingMillis())) : pass();
    }
}
