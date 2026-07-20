package dev.zelrah.anticheat.security;

public enum PacketCategory {
    MOVEMENT,
    COMBAT,
    INTERACTION,
    INVENTORY,
    PAYLOAD,
    CHAT,
    OTHER;

    public static PacketCategory classify(String packetName, boolean movement) {
        if (movement) return MOVEMENT;
        String name = packetName == null ? "" : packetName;
        if (contains(name, "ATTACK") || contains(name, "INTERACT_ENTITY") || contains(name, "ANIMATION")) return COMBAT;
        if (contains(name, "PLUGIN_MESSAGE") || contains(name, "CUSTOM_PAYLOAD") || contains(name, "EDIT_BOOK")
                || contains(name, "UPDATE_SIGN")) return PAYLOAD;
        if (contains(name, "CHAT") || contains(name, "COMMAND") || contains(name, "TAB_COMPLETE")) return CHAT;
        if (contains(name, "WINDOW") || contains(name, "SLOT") || contains(name, "CREATIVE_INVENTORY")) return INVENTORY;
        if (contains(name, "BLOCK") || contains(name, "USE_ITEM") || contains(name, "ENTITY_ACTION")) return INTERACTION;
        return OTHER;
    }

    private static boolean contains(String value, String token) {
        return value.indexOf(token) >= 0;
    }
}
