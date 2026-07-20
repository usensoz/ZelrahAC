package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class ActionProcessor {
    private ActionSnapshot current = ActionSnapshot.ZERO;

    public void process(PacketFrame frame) {
        if (frame.isMovement()) {
            current = new ActionSnapshot(current.lastPlaceNanos(), current.lastDigNanos(), current.lastUseNanos(),
                    current.lastInventoryNanos(), current.placeIntervalMillis(), current.digIntervalMillis(), 0, 0,
                    current.inventoryOpen(), current.usingItem(), current.sprinting(), current.sneaking());
            return;
        }
        int actions = current.actionsThisTick() + 1;
        switch (frame.kind()) {
            case BLOCK_PLACE -> current = new ActionSnapshot(frame.nanoTime(), current.lastDigNanos(), current.lastUseNanos(),
                    current.lastInventoryNanos(), interval(frame.nanoTime(), current.lastPlaceNanos()), current.digIntervalMillis(),
                    current.placesSinceMovement() + 1, actions, current.inventoryOpen(), current.usingItem(),
                    current.sprinting(), current.sneaking());
            case BLOCK_DIG -> current = new ActionSnapshot(current.lastPlaceNanos(), frame.nanoTime(), current.lastUseNanos(),
                    current.lastInventoryNanos(), current.placeIntervalMillis(), interval(frame.nanoTime(), current.lastDigNanos()),
                    current.placesSinceMovement(), actions, current.inventoryOpen(), current.usingItem(),
                    current.sprinting(), current.sneaking());
            case USE_ITEM -> current = copy(frame.nanoTime(), current.lastInventoryNanos(), true, current.inventoryOpen(), actions,
                    current.sprinting(), current.sneaking());
            case RELEASE_USE_ITEM -> current = copy(current.lastUseNanos(), current.lastInventoryNanos(), false,
                    current.inventoryOpen(), actions, current.sprinting(), current.sneaking());
            case INVENTORY_CLICK -> current = copy(current.lastUseNanos(), frame.nanoTime(), current.usingItem(), true, actions,
                    current.sprinting(), current.sneaking());
            case INVENTORY_CLOSE -> current = copy(current.lastUseNanos(), frame.nanoTime(), current.usingItem(), false, actions,
                    current.sprinting(), current.sneaking());
            case ENTITY_ACTION -> {
                int code = frame.action().actionCode();
                boolean sneak = code == 1 || (code != 2 && current.sneaking());
                boolean sprint = code == 3 || (code != 4 && current.sprinting());
                current = copy(current.lastUseNanos(), current.lastInventoryNanos(), current.usingItem(),
                        current.inventoryOpen(), actions, sprint, sneak);
            }
            default -> current = copy(current.lastUseNanos(), current.lastInventoryNanos(), current.usingItem(),
                    current.inventoryOpen(), actions, current.sprinting(), current.sneaking());
        }
    }

    public void inventoryOpen(boolean open) {
        current = new ActionSnapshot(current.lastPlaceNanos(), current.lastDigNanos(), current.lastUseNanos(),
                current.lastInventoryNanos(), current.placeIntervalMillis(), current.digIntervalMillis(),
                current.placesSinceMovement(), current.actionsThisTick(), open, current.usingItem(),
                current.sprinting(), current.sneaking());
    }

    private ActionSnapshot copy(long lastUse, long inventoryTime, boolean using, boolean inventory, int actions,
                                boolean sprinting, boolean sneaking) {
        return new ActionSnapshot(current.lastPlaceNanos(), current.lastDigNanos(), lastUse, inventoryTime,
                current.placeIntervalMillis(), current.digIntervalMillis(), current.placesSinceMovement(), actions,
                inventory, using, sprinting, sneaking);
    }

    private static double interval(long now, long previous) {
        return previous == 0 ? 0.0 : (now - previous) / 1_000_000.0;
    }

    public ActionSnapshot current() {
        return current;
    }
}
