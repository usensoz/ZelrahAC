package dev.zelrah.anticheat.security;

public record PacketFirewallConfig(
        boolean enabled,
        int globalPacketsPerSecond,
        int movementPacketsPerSecond,
        int combatPacketsPerSecond,
        int interactionPacketsPerSecond,
        int inventoryPacketsPerSecond,
        int payloadPacketsPerSecond,
        int chatPacketsPerSecond,
        int otherPacketsPerSecond,
        double burstMultiplier,
        int maximumPluginMessageBytes,
        int maximumBookCharacters,
        int maximumSignCharacters,
        int maximumCommandCharacters,
        double maximumCoordinate
) {
    public static final PacketFirewallConfig DEFAULT = new PacketFirewallConfig(true, 900, 160, 120, 180,
            160, 40, 40, 500, 1.5, 32_767, 50_000, 2_000, 2_048, 3.0E7);

    public int rate(PacketCategory category) {
        return switch (category) {
            case MOVEMENT -> movementPacketsPerSecond;
            case COMBAT -> combatPacketsPerSecond;
            case INTERACTION -> interactionPacketsPerSecond;
            case INVENTORY -> inventoryPacketsPerSecond;
            case PAYLOAD -> payloadPacketsPerSecond;
            case CHAT -> chatPacketsPerSecond;
            case OTHER -> otherPacketsPerSecond;
        };
    }
}
