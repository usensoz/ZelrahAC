package dev.zelrah.anticheat.integration.combatlogx;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.logging.Level;

/**
 * Optional CombatLogX bridge. It deliberately has no compile-time CombatLogX dependency, allowing
 * ZelrahAC to load on every supported server even when a different CombatLogX V11 build is used.
 * Reflection discovery happens once during startup; status calls only use cached method objects.
 */
public final class CombatLogXIntegration implements AutoCloseable {
    private static final String EVENT_PACKAGE = "com.github.sirblobman.combatlogx.api.event.";

    private final JavaPlugin owner;
    private final Listener eventListener = new Listener() { };
    private final Map<UUID, Long> taggedSince = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastPunishmentAudit = new ConcurrentHashMap<>();
    private volatile CombatLogXConfig config = CombatLogXConfig.DEFAULT;
    private volatile Plugin combatLogX;
    private volatile Object combatManager;
    private volatile Method isInCombat;
    private volatile BiConsumer<UUID, String> punishmentAuditor = (ignoredId, ignoredName) -> { };
    private volatile boolean eventsRegistered;

    public CombatLogXIntegration(JavaPlugin owner) {
        this.owner = owner;
    }

    public void configure(CombatLogXConfig config) {
        this.config = config == null ? CombatLogXConfig.DEFAULT : config;
    }

    public void punishmentAuditor(BiConsumer<UUID, String> auditor) {
        this.punishmentAuditor = auditor == null ? (ignoredId, ignoredName) -> { } : auditor;
    }

    public void start() {
        PluginManager plugins = owner.getServer().getPluginManager();
        Plugin detected = plugins.getPlugin("CombatLogX");
        if (detected == null || !detected.isEnabled()) {
            combatLogX = null;
            owner.getLogger().info("CombatLogX not detected; optional integration is idle.");
            return;
        }
        try {
            Method managerAccessor = detected.getClass().getMethod("getCombatManager");
            Object manager = managerAccessor.invoke(detected);
            Method statusMethod = findPlayerMethod(manager.getClass(), "isInCombat");
            combatLogX = detected;
            combatManager = manager;
            isInCombat = statusMethod;
            registerEvents(detected);
            owner.getLogger().info("CombatLogX " + detected.getDescription().getVersion()
                    + " integration enabled (status, administrative untag and audit bridge).");
        } catch (ReflectiveOperationException | RuntimeException exception) {
            combatLogX = null;
            combatManager = null;
            isInCombat = null;
            owner.getLogger().log(Level.WARNING,
                    "CombatLogX was detected but its V11 API could not be linked; continuing without integration", exception);
        }
    }

    public CombatTagStatus status(UUID playerId) {
        Player player = owner.getServer().getPlayer(playerId);
        return player == null ? unavailableStatus() : status(player);
    }

    public CombatTagStatus status(Player player) {
        Plugin plugin = combatLogX;
        Method method = isInCombat;
        Object manager = combatManager;
        if (!config.enabled() || plugin == null || !plugin.isEnabled() || method == null || manager == null) {
            return unavailableStatus();
        }
        try {
            boolean tagged = Boolean.TRUE.equals(method.invoke(manager, player));
            long now = System.currentTimeMillis();
            if (tagged) taggedSince.putIfAbsent(player.getUniqueId(), now);
            else taggedSince.remove(player.getUniqueId());
            long since = taggedSince.getOrDefault(player.getUniqueId(), now);
            return new CombatTagStatus(true, tagged, tagged ? Math.max(0L, now - since) : 0L,
                    plugin.getDescription().getVersion());
        } catch (IllegalAccessException | InvocationTargetException exception) {
            owner.getLogger().log(Level.FINE, "CombatLogX status query failed", exception);
            return unavailableStatus();
        }
    }

    /**
     * Removes a tag before a ZelrahAC administrative kick/ban. This prevents CombatLogX from
     * interpreting a staff action as a voluntary combat logout. The public CombatLogX command is
     * used intentionally because it is stable across V11 builds.
     */
    public boolean prepareAdministrativeRemoval(Player player) {
        if (!config.enabled() || !config.untagAdministrativeRemovals()) return false;
        CombatTagStatus status = status(player);
        if (!status.available() || !status.tagged()) return false;
        if (!Bukkit.isPrimaryThread()) {
            owner.getServer().getScheduler().runTask(owner, () -> prepareAdministrativeRemoval(player));
            return true;
        }
        boolean dispatched = owner.getServer().dispatchCommand(owner.getServer().getConsoleSender(),
                "combatlogx untag " + player.getName());
        if (dispatched) taggedSince.remove(player.getUniqueId());
        return dispatched;
    }

    public boolean showStatusInProfiles() {
        return config.enabled() && config.showStatusInProfiles();
    }

    public boolean available() {
        Plugin plugin = combatLogX;
        return config.enabled() && plugin != null && plugin.isEnabled() && isInCombat != null;
    }

    private CombatTagStatus unavailableStatus() {
        Plugin plugin = combatLogX;
        String version = plugin == null ? "not-installed" : plugin.getDescription().getVersion();
        return new CombatTagStatus(false, false, 0L, version);
    }

    private void registerEvents(Plugin plugin) {
        if (eventsRegistered) return;
        ClassLoader loader = plugin.getClass().getClassLoader();
        registerEvent(loader, "PlayerTagEvent", EventKind.TAG);
        registerEvent(loader, "PlayerReTagEvent", EventKind.RETAG);
        registerEvent(loader, "PlayerUntagEvent", EventKind.UNTAG);
        registerEvent(loader, "PlayerPunishEvent", EventKind.PUNISH);
        eventsRegistered = true;
    }

    @SuppressWarnings("unchecked")
    private void registerEvent(ClassLoader loader, String simpleName, EventKind kind) {
        try {
            Class<?> rawType = Class.forName(EVENT_PACKAGE + simpleName, false, loader);
            if (!Event.class.isAssignableFrom(rawType)) return;
            Class<? extends Event> eventType = (Class<? extends Event>) rawType;
            Method playerAccessor = findPlayerAccessor(rawType);
            owner.getServer().getPluginManager().registerEvent(eventType, eventListener, EventPriority.MONITOR,
                    (ignored, event) -> handleEvent(kind, event, playerAccessor), owner, false);
        } catch (ClassNotFoundException exception) {
            owner.getLogger().fine("CombatLogX event unavailable: " + simpleName);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            owner.getLogger().log(Level.FINE, "Could not register CombatLogX event " + simpleName, exception);
        }
    }

    private void handleEvent(EventKind kind, Event event, Method playerAccessor) {
        if (!config.enabled()) return;
        if (event instanceof Cancellable cancellable && cancellable.isCancelled()) return;
        try {
            Object value = playerAccessor.invoke(event);
            if (!(value instanceof Player player)) return;
            UUID playerId = player.getUniqueId();
            long now = System.currentTimeMillis();
            switch (kind) {
                case TAG, RETAG -> taggedSince.putIfAbsent(playerId, now);
                case UNTAG -> taggedSince.remove(playerId);
                case PUNISH -> {
                    taggedSince.remove(playerId);
                    if (!config.auditPunishments()) return;
                    Long previous = lastPunishmentAudit.put(playerId, now);
                    if (previous == null || now - previous > 2_000L) punishmentAuditor.accept(playerId, player.getName());
                }
            }
        } catch (IllegalAccessException | InvocationTargetException exception) {
            owner.getLogger().log(Level.FINE, "Could not read CombatLogX event", exception);
        }
    }

    private static Method findPlayerMethod(Class<?> type, String name) throws NoSuchMethodException {
        for (Method method : type.getMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == 1
                    && method.getParameterTypes()[0].isAssignableFrom(Player.class)
                    && (method.getReturnType() == boolean.class || method.getReturnType() == Boolean.class)) {
                return method;
            }
        }
        throw new NoSuchMethodException(type.getName() + '#' + name + "(Player)");
    }

    private static Method findPlayerAccessor(Class<?> eventType) throws NoSuchMethodException {
        for (String name : new String[]{"getPlayer", "getWho"}) {
            try {
                Method method = eventType.getMethod(name);
                if (Player.class.isAssignableFrom(method.getReturnType())) return method;
            } catch (NoSuchMethodException ignored) {
                // Try the next API-compatible accessor name.
            }
        }
        throw new NoSuchMethodException(eventType.getName() + " player accessor");
    }

    @Override
    public void close() {
        HandlerList.unregisterAll(eventListener);
        taggedSince.clear();
        lastPunishmentAudit.clear();
        combatLogX = null;
        combatManager = null;
        isInCombat = null;
        eventsRegistered = false;
    }

    private enum EventKind { TAG, RETAG, UNTAG, PUNISH }
}
