package dev.zelrah.anticheat.packet;

public record ActionData(int entityId, int blockX, int blockY, int blockZ, int face, boolean sneaking, int actionCode) {
    public static final ActionData NONE = new ActionData(-1, 0, 0, 0, -1, false, 0);
}
