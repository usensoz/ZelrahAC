package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class FastBowA extends AbstractCheck {
    public FastBowA() { super("FastBow", "A", CheckCategory.COMBAT, "Use-release cycle shorter than bow charge time"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (frame.kind() != PacketKind.BOW_SHOT || c.action().lastUseNanos() == 0) return pass();
        double useMillis = (frame.nanoTime() - c.action().lastUseNanos()) / 1_000_000.0;
        double force = Math.max(0.0, Math.min(1.0, frame.scalar()));
        if (force < 0.35) return pass();
        double expectedMillis = 1_000.0 * (-1.0 + Math.sqrt(1.0 + 3.0 * force));
        double deficit = expectedMillis - useMillis;
        return deficit > 225.0 ? fail(0.55 + Math.min(0.65, deficit / 800.0),
                (int) Math.min(94, 58 + deficit / 12.0),
                CheckUtil.values("useMs", useMillis, "expectedMs", expectedMillis)) : pass();
    }
}
