package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class FastPlaceA extends AbstractCheck {
    public FastPlaceA() { super("FastPlace", "A", CheckCategory.PLAYER, "Repeated block placement below human timing floor"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (frame.kind() != PacketKind.BLOCK_PLACE || c.action().placeIntervalMillis() <= 0) return pass();
        return c.action().placeIntervalMillis() < 35.0
                ? fail(0.45, 55, CheckUtil.values("intervalMs", c.action().placeIntervalMillis(), "places", c.action().placesSinceMovement())) : pass();
    }
}
