package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class InventoryMoveA extends AbstractCheck {
    public InventoryMoveA() { super("InventoryMove", "A", CheckCategory.PLAYER, "Sustained directional movement while inventory is open"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !c.action().inventoryOpen() || c.environment().vehicle()) return pass();
        return c.movement().horizontal() > 0.18 && c.rotation().deltaYaw() > 0.0
                ? fail(0.35, 49, CheckUtil.values("speed", c.movement().horizontal(), "yawDelta", c.rotation().deltaYaw())) : pass();
    }
}
