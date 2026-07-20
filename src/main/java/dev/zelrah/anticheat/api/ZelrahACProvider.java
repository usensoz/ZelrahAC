package dev.zelrah.anticheat.api;

public final class ZelrahACProvider {
    private static volatile ZelrahACApi api;

    private ZelrahACProvider() {
    }

    public static ZelrahACApi get() {
        ZelrahACApi current = api;
        if (current == null) throw new IllegalStateException("ZelrahAC is not enabled");
        return current;
    }

    public static void register(ZelrahACApi implementation) {
        if (api != null) throw new IllegalStateException("ZelrahAC API already registered");
        api = implementation;
    }

    public static void unregister(ZelrahACApi implementation) {
        if (api == implementation) api = null;
    }
}
