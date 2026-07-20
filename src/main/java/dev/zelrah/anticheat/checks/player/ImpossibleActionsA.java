package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class ImpossibleActionsA extends AbstractCheck {
    public ImpossibleActionsA() { super("ImpossibleActions", "A", CheckCategory.PLAYER, "Mutually exclusive actions in one movement tick"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        boolean combatInventory = frame.kind() == PacketKind.ATTACK && c.action().inventoryOpen();
        boolean overload = c.action().actionsThisTick() > 8;
        boolean conflicting = c.action().usingItem() && (frame.kind() == PacketKind.BLOCK_DIG || frame.kind() == PacketKind.ATTACK);
        return combatInventory || overload || conflicting
                ? fail(0.65, 68, "inventory=" + c.action().inventoryOpen() + " using=" + c.action().usingItem()
                + " actions=" + c.action().actionsThisTick()) : pass();
    }
}
