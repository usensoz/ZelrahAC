package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class FastBreakA extends AbstractCheck {
    public FastBreakA() { super("FastBreak", "A", CheckCategory.PLAYER, "Repeated dig transitions below protocol timing floor"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (frame.kind() != PacketKind.BLOCK_DIG || c.action().digIntervalMillis() <= 0) return pass();
        return c.action().digIntervalMillis() < 25.0 && c.action().actionsThisTick() > 2
                ? fail(0.6, 65, CheckUtil.values("intervalMs", c.action().digIntervalMillis(), "actions", c.action().actionsThisTick())) : pass();
    }
}
