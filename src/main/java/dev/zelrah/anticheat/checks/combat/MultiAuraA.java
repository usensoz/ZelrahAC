package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class MultiAuraA extends AbstractCheck {
    private int previousTarget = -1;
    private long previousAttack;
    public MultiAuraA() { super("MultiAura", "A", CheckCategory.COMBAT, "Multiple targets within one client tick"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.combat(frame)) return pass();
        long interval = frame.nanoTime() - previousAttack;
        boolean invalid = previousTarget != -1 && previousTarget != frame.action().entityId() && interval < 45_000_000L;
        previousTarget = frame.action().entityId(); previousAttack = frame.nanoTime();
        return invalid ? fail(1.2, 90, CheckUtil.values("intervalMs", interval / 1_000_000.0, "targets", 2)) : pass();
    }
}
