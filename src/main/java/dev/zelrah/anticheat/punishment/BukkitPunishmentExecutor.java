package dev.zelrah.anticheat.punishment;

import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.data.PlayerSessionManager;
import dev.zelrah.anticheat.packet.Vec3;
import dev.zelrah.anticheat.integration.combatlogx.CombatLogXIntegration;
import dev.zelrah.anticheat.moderation.ModerationService;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;
import java.util.function.Function;

public final class BukkitPunishmentExecutor implements PunishmentExecutor {
    private final JavaPlugin plugin;
    private final PlayerSessionManager sessions;
    private final ModerationService moderation;
    private final CombatLogXIntegration combatLogX;
    private final Function<String, String> messageRenderer;

    public BukkitPunishmentExecutor(JavaPlugin plugin, PlayerSessionManager sessions, ModerationService moderation,
                                    CombatLogXIntegration combatLogX, Function<String, String> messageRenderer) {
        this.plugin = plugin;
        this.sessions = sessions;
        this.moderation = moderation;
        this.combatLogX = combatLogX;
        this.messageRenderer = messageRenderer;
    }

    @Override
    public void setback(UUID playerId) {
        main(() -> {
            Player player = plugin.getServer().getPlayer(playerId);
            PlayerSession session = sessions.get(playerId);
            if (player == null || session == null) return;
            Vec3 safe = session.movement().current().from();
            player.teleport(new Location(player.getWorld(), safe.x(), safe.y(), safe.z(),
                    session.rotation().current().yaw(), session.rotation().current().pitch()));
        });
    }

    @Override
    public void kick(UUID playerId, String message) {
        main(() -> {
            Player player = plugin.getServer().getPlayer(playerId);
            if (player == null) return;
            combatLogX.prepareAdministrativeRemoval(player);
            moderation.recordKick(playerId, player.getName(),
                    "AntiCheat eşiği aşıldı: " + stripFormatting(message), "ZelrahAC");
            player.kickPlayer(messageRenderer.apply(message));
        });
    }

    @Override
    public void command(String command, String actor) {
        main(() -> moderation.withActorOverride(actor,
                () -> plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), command)));
    }

    private void main(Runnable task) {
        if (plugin.getServer().isPrimaryThread()) task.run();
        else plugin.getServer().getScheduler().runTask(plugin, task);
    }

    private static String stripFormatting(String input) {
        return input.replaceAll("<[^>]+>", "").replace('§', '&');
    }
}
