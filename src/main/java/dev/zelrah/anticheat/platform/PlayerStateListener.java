package dev.zelrah.anticheat.platform;

import dev.zelrah.anticheat.check.Check;
import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.data.PlayerSessionManager;
import dev.zelrah.anticheat.packet.*;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.*;

public final class PlayerStateListener implements Listener {
    private final PlayerSessionManager sessions;
    private final PacketPipeline pipeline;
    private final SequenceProvider sequences;

    public PlayerStateListener(PlayerSessionManager sessions, PacketPipeline pipeline, SequenceProvider sequences) {
        this.sessions = sessions;
        this.pipeline = pipeline;
        this.sequences = sequences;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        create(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
        sequences.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Location to = event.getTo();
        if (to == null) return;
        pipeline.send(event.getPlayer().getUniqueId(), PacketFrame.velocity(sequences.next(event.getPlayer().getUniqueId()),
                System.nanoTime(), PacketKind.SERVER_TELEPORT, new Vec3(to.getX(), to.getY(), to.getZ())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        pipeline.send(event.getPlayer().getUniqueId(), PacketFrame.action(sequences.next(event.getPlayer().getUniqueId()),
                System.nanoTime(), PacketKind.WORLD_CHANGE, ActionData.NONE));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) pipeline.receive(player.getUniqueId(),
                PacketFrame.action(sequences.next(player.getUniqueId()), System.nanoTime(), PacketKind.INVENTORY_CLICK, ActionData.NONE));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) pipeline.receive(player.getUniqueId(),
                PacketFrame.action(sequences.next(player.getUniqueId()), System.nanoTime(), PacketKind.INVENTORY_CLOSE, ActionData.NONE));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBowShot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player) || event.getBow() == null
                || !event.getBow().getType().name().equals("BOW")) return;
        pipeline.receive(player.getUniqueId(), PacketFrame.scalar(sequences.next(player.getUniqueId()),
                System.nanoTime(), PacketKind.BOW_SHOT, event.getForce()));
    }

    public PlayerSession create(Player player) {
        PlayerSession session = sessions.create(player.getUniqueId(), player.getName(), player.getEntityId());
        session.bypass(player.hasPermission("zelrahac.bypass"));
        for (Check check : session.checks()) {
            String name = check.info().name().toLowerCase(java.util.Locale.ROOT);
            String type = check.info().type().toLowerCase(java.util.Locale.ROOT);
            if (player.hasPermission("zelrahac.bypass." + name) || player.hasPermission("zelrahac.bypass." + name + '.' + type)) {
                session.bypassCheck(check.info().key());
            }
        }
        Location location = player.getLocation();
        session.movement().teleport(new Vec3(location.getX(), location.getY(), location.getZ()));
        return session;
    }
}
