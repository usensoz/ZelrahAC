package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class AimAssistA extends AbstractCheck {
    public AimAssistA() { super("AimAssist", "A", CheckCategory.COMBAT, "Low-variance quantized combat rotation"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.combat(frame) || c.rotation().cinematic() || c.rotation().deltaYaw() < 0.25) return pass();
        boolean quantized = c.rotation().gcd() > 0.0 && c.rotation().gcd() < 0.012;
        boolean smoothLock = c.rotation().accelerationYaw() < 0.018 && c.rotation().variance() < 0.08;
        return quantized && smoothLock ? fail(0.45, 58,
                CheckUtil.values("gcd", c.rotation().gcd(), "acceleration", c.rotation().accelerationYaw())) : pass();
    }
}
