package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class FastUseA extends AbstractCheck {
    private long previousUse;
    public FastUseA() { super("FastUse", "A", CheckCategory.PLAYER, "Use actions exceed one legitimate client cycle"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (frame.kind() != PacketKind.USE_ITEM) return pass();
        long interval = previousUse == 0 ? Long.MAX_VALUE : frame.nanoTime() - previousUse;
        previousUse = frame.nanoTime();
        return interval < 35_000_000L ? fail(0.55, 62,
                CheckUtil.values("intervalMs", interval / 1_000_000.0, "actions", c.action().actionsThisTick())) : pass();
    }
}
