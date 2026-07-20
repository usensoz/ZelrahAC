package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class ReachA extends AbstractCheck {
    public ReachA() { super("Reach", "A", CheckCategory.COMBAT, "Latency-compensated historical reach"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.combat(frame) || c.latency().packetLoss() > 0.1 || c.session().recentlyTeleported(1500)) return pass();
        CombatGeometry.Sample sample = CombatGeometry.sample(c, frame.action().entityId(), frame.nanoTime());
        if (sample == null || sample.missed()) return pass();
        double allowed = 3.05 + Math.min(0.12, c.latency().jitterMillis() * 0.001);
        double excess = sample.distance() - allowed;
        return excess > 0.08 ? fail(0.75 + excess, (int) Math.min(98, 62 + excess * 80),
                CheckUtil.values("distance", sample.distance(), "allowed", allowed)) : pass();
    }
}
