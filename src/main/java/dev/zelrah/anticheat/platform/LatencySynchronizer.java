package dev.zelrah.anticheat.platform;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPing;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowConfirmation;
import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.data.PlayerSessionManager;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.atomic.AtomicInteger;

public final class LatencySynchronizer implements Runnable {
    private final JavaPlugin plugin;
    private final PlayerSessionManager sessions;
    private final AtomicInteger modernId = new AtomicInteger(1);
    private short legacyId = -1;

    public LatencySynchronizer(JavaPlugin plugin, PlayerSessionManager sessions) {
        this.plugin = plugin;
        this.sessions = sessions;
    }

    @Override
    public void run() {
        for (PlayerSession session : sessions.all()) {
            Player player = plugin.getServer().getPlayer(session.playerId());
            if (player == null) continue;
            User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
            if (user == null) continue;
            long now = System.nanoTime();
            if (user.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_17)) {
                int id = modernId.updateAndGet(value -> value == Integer.MAX_VALUE ? 1 : value + 1);
                session.latency().sentTransaction(id, now);
                user.sendPacket(new WrapperPlayServerPing(id));
            } else {
                if (legacyId >= -1) legacyId = -2; else legacyId--;
                short id = legacyId;
                session.latency().sentTransaction(id, now);
                user.sendPacket(new WrapperPlayServerWindowConfirmation(0, id, false));
            }
        }
    }
}
