package dev.zelrah.anticheat.processor;

public record ActionSnapshot(long lastPlaceNanos, long lastDigNanos, long lastUseNanos, long lastInventoryNanos,
                             double placeIntervalMillis, double digIntervalMillis, int placesSinceMovement,
                             int actionsThisTick, boolean inventoryOpen, boolean usingItem,
                             boolean sprinting, boolean sneaking) {
    public static final ActionSnapshot ZERO = new ActionSnapshot(0, 0, 0, 0, 0, 0, 0, 0,
            false, false, false, false);
}
