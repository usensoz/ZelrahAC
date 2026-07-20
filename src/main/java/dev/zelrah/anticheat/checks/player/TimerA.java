package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class TimerA extends AbstractCheck {
    public TimerA() { super("Timer", "A", CheckCategory.PLAYER, "Movement clock exceeds transaction-synchronized server clock"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!frame.isMovement() || c.session().recentlyJoined(5000) || !c.latency().timerReliable()) return pass();
        double balance = c.latency().timerBalanceMillis();
        double ratio = c.latency().timerRatio();
        double tolerance = 1.075 + Math.min(0.025, c.latency().jitterMillis() / 4_000.0);
        return balance > 240.0 && ratio > tolerance
                ? fail(0.45 + Math.min(0.6, (ratio - tolerance) * 5.0),
                (int) Math.min(94, 55 + (ratio - tolerance) * 300.0),
                CheckUtil.values("ratio", ratio, "balanceMs", balance)) : pass();
    }
}
