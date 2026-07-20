package dev.zelrah.anticheat.platform;

import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

public final class BedrockDetector {
    private final String prefix;
    private final MethodHandle floodgateInstance;
    private final MethodHandle isFloodgatePlayer;

    public BedrockDetector(PluginManager pluginManager, String prefix) {
        this.prefix = prefix == null ? "." : prefix;
        MethodHandle instance = null;
        MethodHandle detector = null;
        if (pluginManager.isPluginEnabled("floodgate")) {
            try {
                Class<?> api = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                instance = lookup.findStatic(api, "getInstance", MethodType.methodType(api));
                detector = lookup.findVirtual(api, "isFloodgatePlayer", MethodType.methodType(boolean.class, java.util.UUID.class));
            } catch (ReflectiveOperationException ignored) {
                instance = null;
                detector = null;
            }
        }
        floodgateInstance = instance;
        isFloodgatePlayer = detector;
    }

    public boolean isBedrock(Player player) {
        if (!prefix.isEmpty() && player.getName().startsWith(prefix)) return true;
        if (floodgateInstance == null || isFloodgatePlayer == null) return false;
        try {
            Object api = floodgateInstance.invoke();
            return (boolean) isFloodgatePlayer.invoke(api, player.getUniqueId());
        } catch (Throwable ignored) {
            return false;
        }
    }
}
