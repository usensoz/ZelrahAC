package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class BlinkA extends AbstractCheck {
    private long lastMovement;
    private int burst;
    private boolean afterGap;
    public BlinkA() { super("Blink", "A", CheckCategory.PLAYER, "Delayed movement burst after packet silence"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!frame.isMovement()) return pass();
        long interval = lastMovement == 0 ? 50_000_000L : frame.nanoTime() - lastMovement;
        lastMovement = frame.nanoTime();
        if (interval > 650_000_000L && c.latency().pingMillis() < 250) { afterGap = true; burst = 0; return pass(); }
        if (afterGap && interval < 12_000_000L) burst++; else if (interval > 30_000_000L) { afterGap = false; burst = 0; }
        return afterGap && burst >= 5 ? fail(0.65, 67, CheckUtil.values("burst", burst, "intervalMs", interval / 1_000_000.0)) : pass();
    }
}
