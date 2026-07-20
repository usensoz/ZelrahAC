package dev.zelrah.anticheat.platform;

import org.bukkit.entity.Player;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

public final class CompatibilityAccess {
    private final MethodHandle gliding = booleanMethod("isGliding");
    private final MethodHandle riptiding = booleanMethod("isRiptiding");

    public boolean isGliding(Player player) { return invokeBoolean(gliding, player); }
    public boolean isRiptiding(Player player) { return invokeBoolean(riptiding, player); }

    private static MethodHandle booleanMethod(String name) {
        try {
            return MethodHandles.publicLookup().findVirtual(Player.class, name, MethodType.methodType(boolean.class));
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    private static boolean invokeBoolean(MethodHandle handle, Player player) {
        if (handle == null) return false;
        try { return (boolean) handle.invoke(player); }
        catch (Throwable ignored) { return false; }
    }
}
