package dev.zelrah.anticheat.moderation;

import dev.zelrah.anticheat.ZelrahACPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.Locale;
import java.util.Set;

public final class ModerationListener implements Listener {
    private static final Set<String> MUTED_COMMANDS = Set.of("msg", "tell", "w", "whisper", "r", "reply", "me");
    private final ZelrahACPlugin plugin;
    private final ModerationService moderation;

    public ModerationListener(ZelrahACPlugin plugin, ModerationService moderation) {
        this.plugin = plugin;
        this.moderation = moderation;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        ModerationEntry ban = moderation.active(event.getUniqueId(), PunishmentType.BAN);
        if (ban == null) return;
        event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, plugin.messages().render(
                "<red>You are temporarily banned.</red>\n<gray>Reason: <white>" + safe(ban.reason())
                        + "</white></gray>\n<gray>Remaining: <yellow>" + ModerationService.formatRemaining(ban) + "</yellow></gray>"));
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        ModerationEntry mute = moderation.active(event.getPlayer().getUniqueId(), PunishmentType.MUTE);
        if (mute == null) return;
        event.setCancelled(true);
        event.getPlayer().sendMessage(plugin.messages().render("<red>You are muted.</red> <gray>Reason: <white>"
                + safe(mute.reason()) + "</white>, remaining: <yellow>" + ModerationService.formatRemaining(mute) + "</yellow></gray>"));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String raw = event.getMessage();
        int end = raw.indexOf(' ');
        String label = raw.substring(1, end < 0 ? raw.length() : end).toLowerCase(Locale.ROOT);
        int namespace = label.indexOf(':');
        if (namespace >= 0) label = label.substring(namespace + 1);
        if (!MUTED_COMMANDS.contains(label)) return;
        ModerationEntry mute = moderation.active(event.getPlayer().getUniqueId(), PunishmentType.MUTE);
        if (mute == null) return;
        event.setCancelled(true);
        event.getPlayer().sendMessage(plugin.messages().render("<red>You cannot use chat commands while muted.</red>"));
    }

    private static String safe(String input) {
        return input.replace("<", "\\<").replace("§", "");
    }
}
