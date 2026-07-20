package dev.zelrah.anticheat.replay;

import dev.zelrah.anticheat.message.MessageService;
import dev.zelrah.anticheat.packet.PacketFrame;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ReplayPlaybackManager implements Runnable {
    private final JavaPlugin plugin;
    private final MessageService messages;
    private final Map<UUID, ReplaySession> active = new ConcurrentHashMap<>();

    public ReplayPlaybackManager(JavaPlugin plugin, MessageService messages) {
        this.plugin = plugin;
        this.messages = messages;
    }

    public void start(UUID viewer, ReplaySession replay) {
        active.put(viewer, replay);
    }

    @Override
    public void run() {
        for (Map.Entry<UUID, ReplaySession> entry : active.entrySet()) {
            Player viewer = plugin.getServer().getPlayer(entry.getKey());
            if (viewer == null) { active.remove(entry.getKey()); continue; }
            List<ReplayFrame> due = entry.getValue().advance(50_000_000L);
            PacketFrame latestMovement = null;
            for (int i = 0; i < due.size(); i++) if (due.get(i).packet().isMovement()) latestMovement = due.get(i).packet();
            if (latestMovement != null && latestMovement.movement().positionChanged()) {
                viewer.sendMessage(messages.render("<dark_gray>[Replay]</dark_gray> <gray>t="
                        + entry.getValue().cursor() + "/" + entry.getValue().size() + " pos="
                        + format(latestMovement.movement().position().x()) + ',' + format(latestMovement.movement().position().y())
                        + ',' + format(latestMovement.movement().position().z()) + "</gray>"));
            }
            if (entry.getValue().finished()) {
                active.remove(entry.getKey());
                viewer.sendMessage(messages.render("<green>Replay completed.</green>"));
            }
        }
    }

    private static String format(double value) { return String.format(java.util.Locale.ROOT, "%.2f", value); }
}
