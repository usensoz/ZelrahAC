package dev.zelrah.anticheat.punishment;

import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.data.PlayerSessionManager;
import dev.zelrah.anticheat.packet.Vec3;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

public final class BukkitPunishmentExecutor implements PunishmentExecutor {
    private final JavaPlugin plugin;
    private final PlayerSessionManager sessions;

    public BukkitPunishmentExecutor(JavaPlugin plugin, PlayerSessionManager sessions) {
        this.plugin = plugin;
        this.sessions = sessions;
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
            if (player != null) player.kickPlayer(message);
        });
    }

    @Override
    public void command(String command) {
        main(() -> plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), command));
    }

    private void main(Runnable task) {
        if (plugin.getServer().isPrimaryThread()) task.run();
        else plugin.getServer().getScheduler().runTask(plugin, task);
    }
}
