package dev.zelrah.anticheat.moderation;

import dev.zelrah.anticheat.ZelrahACPlugin;
import dev.zelrah.anticheat.chat.ChatDecision;
import dev.zelrah.anticheat.chat.ChatSecurityService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ModerationListener implements Listener {
    private static final Set<String> MUTED_COMMANDS = Set.of("msg", "message", "tell", "m", "pm", "t", "w",
            "whisper", "r", "reply", "me", "emsg", "emessage", "etell", "em", "epm", "ewhisper",
            "er", "ereply", "eme");
    private final ZelrahACPlugin plugin;
    private final ModerationService moderation;
    private final ChatSecurityService chatSecurity;
    private final ConcurrentHashMap<UUID, Long> muteNoticeTimes = new ConcurrentHashMap<>();

    public ModerationListener(ZelrahACPlugin plugin, ModerationService moderation,
                              ChatSecurityService chatSecurity) {
        this.plugin = plugin;
        this.moderation = moderation;
        this.chatSecurity = chatSecurity;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        ModerationEntry ban = moderation.active(event.getUniqueId(), PunishmentType.BAN);
        if (ban == null) return;
        String key = ban.permanent() ? "ban-screen-permanent" : "ban-screen-temporary";
        event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, plugin.messages().format(key,
                Map.of("reason", ban.reason(), "remaining", ModerationService.formatRemaining(ban),
                        "actor", ban.actor())));
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        ModerationEntry mute = moderation.active(event.getPlayer().getUniqueId(), PunishmentType.MUTE);
        if (mute != null) {
            event.setCancelled(true);
            if (claimMuteNotice(event.getPlayer().getUniqueId(), System.nanoTime())) {
                String key = mute.permanent() ? "mute-notice-permanent" : "mute-notice-temporary";
                sendToPlayer(event.getPlayer(), key, Map.of("reason", mute.reason(),
                        "remaining", ModerationService.formatRemaining(mute), "actor", mute.actor()));
            }
            return;
        }
        muteNoticeTimes.remove(event.getPlayer().getUniqueId());
        if (event.getPlayer().hasPermission("zelrahac.chat.bypass")) return;

        ChatDecision decision = chatSecurity.analyze(event.getPlayer().getUniqueId(), event.getMessage(), System.nanoTime());
        if (!decision.suspicious()) return;
        if (decision.blocked()) event.setCancelled(true);
        if (decision.automaticMute()) {
            String reason = chatSecurity.automaticMuteReason(decision);
            ModerationEntry applied = moderation.apply(event.getPlayer().getUniqueId(), event.getPlayer().getName(),
                    PunishmentType.MUTE, Duration.ofSeconds(chatSecurity.automaticMuteSeconds()), reason,
                    "ZelrahAC:ChatGuard");
            sendToPlayer(event.getPlayer(), "chat-automatic-mute", Map.of(
                    "type", decision.typeList(), "reason", reason,
                    "remaining", ModerationService.formatRemaining(applied)));
            publishStaffAlert(event.getPlayer(), decision, "auto-muted");
            return;
        }
        if (decision.warning()) {
            sendToPlayer(event.getPlayer(), "chat-warning", decisionReplacements(decision, "blocked"));
            publishStaffAlert(event.getPlayer(), decision, decision.blocked() ? "blocked" : "observed");
        }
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
        if (claimMuteNotice(event.getPlayer().getUniqueId(), System.nanoTime())) {
            event.getPlayer().sendMessage(plugin.messages().format("muted-command", Map.of(
                    "reason", mute.reason(), "remaining", ModerationService.formatRemaining(mute))));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        chatSecurity.remove(event.getPlayer().getUniqueId());
        muteNoticeTimes.remove(event.getPlayer().getUniqueId());
    }

    private void sendToPlayer(Player player, String key, Map<String, String> replacements) {
        plugin.executeMain(() -> {
            Player online = plugin.getServer().getPlayer(player.getUniqueId());
            if (online != null) plugin.messages().send(online, key, replacements);
        });
    }

    private void publishStaffAlert(Player player, ChatDecision decision, String action) {
        if (!chatSecurity.staffAlertsEnabled()) return;
        Map<String, String> replacements = Map.of("player", player.getName(),
                "type", decision.typeList(), "buffer", format(decision.buffer()),
                "threshold", format(decision.threshold()), "incidents", Integer.toString(decision.incidents()),
                "message", decision.excerpt(), "action", action);
        plugin.executeMain(() -> {
            for (Player viewer : plugin.getServer().getOnlinePlayers()) {
                if (viewer.getUniqueId().equals(player.getUniqueId())) continue;
                if (viewer.hasPermission("zelrahac.chat.alerts") || viewer.hasPermission("zelrahac.alerts")) {
                    plugin.messages().send(viewer, "chat-staff-alert", replacements);
                }
            }
        });
    }

    private static Map<String, String> decisionReplacements(ChatDecision decision, String action) {
        return Map.of("type", decision.typeList(), "buffer", format(decision.buffer()),
                "threshold", format(decision.threshold()), "incidents", Integer.toString(decision.incidents()),
                "message", decision.excerpt(), "action", action);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private boolean claimMuteNotice(UUID playerId, long now) {
        Long previous = muteNoticeTimes.putIfAbsent(playerId, now);
        if (previous == null) return true;
        if (now < previous || now - previous >= 1_000_000_000L) {
            return muteNoticeTimes.replace(playerId, previous, now);
        }
        return false;
    }
}
