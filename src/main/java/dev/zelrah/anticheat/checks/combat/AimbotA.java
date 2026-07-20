package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class AimbotA extends AbstractCheck {
    public AimbotA() { super("Aimbot", "A", CheckCategory.COMBAT, "Instant high-acceleration target snap"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.combat(frame) || c.rotation().cinematic()) return pass();
        CombatGeometry.Sample sample = CombatGeometry.sample(c, frame.action().entityId(), frame.nanoTime());
        if (sample == null) return pass();
        return c.rotation().deltaYaw() > 55.0 && c.rotation().accelerationYaw() > 35.0 && sample.aimError() < 0.08
                ? fail(1.0, 84, CheckUtil.values("snap", c.rotation().deltaYaw(), "aimError", sample.aimError())) : pass();
    }
}
