package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class NoSwingA extends AbstractCheck {
    public NoSwingA() { super("NoSwing", "A", CheckCategory.COMBAT, "Attack without a preceding swing packet"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        return CheckUtil.combat(frame) && !c.combat().swungBeforeAttack()
                ? fail(0.45, 55, CheckUtil.values("swingAgeMs", (frame.nanoTime() - c.combat().lastSwingNanos()) / 1_000_000.0,
                "ping", c.latency().pingMillis())) : pass();
    }
}
