package dev.zelrah.anticheat.command;

import dev.zelrah.anticheat.ZelrahACPlugin;
import dev.zelrah.anticheat.moderation.ModerationEntry;
import dev.zelrah.anticheat.moderation.ModerationService;
import dev.zelrah.anticheat.moderation.PunishmentType;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Global moderation entry points. The namespaced forms remain available when another plugin owns /mute. */
public final class MuteCommand implements CommandExecutor, TabCompleter {
    private final ZelrahACPlugin plugin;

    public MuteCommand(ZelrahACPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        boolean unmute = command.getName().equalsIgnoreCase("unmute");
        String permission = unmute ? "zelrahac.unmute" : "zelrahac.mute";
        if (!sender.hasPermission(permission)) {
            plugin.messages().send(sender, "no-permission");
            return true;
        }
        if (unmute) {
            if (args.length != 1) {
                plugin.messages().send(sender, "usage-unmute");
                return true;
            }
            OfflinePlayer target = plugin.getServer().getOfflinePlayer(args[0]);
            boolean removed = plugin.moderation().revoke(target.getUniqueId(), PunishmentType.MUTE, sender.getName());
            plugin.messages().send(sender, "moderation-revoked", Map.of("type", "MUTE", "player", args[0],
                    "state", removed ? "active punishment removed" : "no active punishment"));
            return true;
        }

        if (args.length < 3) {
            plugin.messages().send(sender, "usage-mute");
            return true;
        }
        Duration duration = DurationParser.parse(args[1]);
        if (duration == null) {
            plugin.messages().send(sender, "invalid-duration");
            return true;
        }
        OfflinePlayer target = plugin.getServer().getOfflinePlayer(args[0]);
        String name = target.getName() == null ? args[0] : target.getName();
        String reason = reason(args, 2);
        ModerationEntry entry = plugin.moderation().apply(target.getUniqueId(), name, PunishmentType.MUTE,
                duration, reason, sender.getName());
        plugin.messages().send(sender, "moderation-applied", Map.of("type", "MUTE", "player", name,
                "duration", args[1], "reason", reason, "remaining", ModerationService.formatRemaining(entry)));
        Player online = target.getPlayer();
        if (online != null) plugin.messages().send(online, "mute-notice-temporary", Map.of(
                "reason", reason, "remaining", ModerationService.formatRemaining(entry), "actor", sender.getName()));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            ArrayList<String> names = new ArrayList<>();
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) names.add(player.getName());
            }
            return names;
        }
        if (args.length == 2 && command.getName().equalsIgnoreCase("mute")) {
            return filter(List.of("10m", "30m", "1h", "1d", "7d"), args[1]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> values, String input) {
        String prefix = input.toLowerCase(Locale.ROOT);
        ArrayList<String> result = new ArrayList<>();
        for (String value : values) if (value.startsWith(prefix)) result.add(value);
        return result;
    }

    private static String reason(String[] args, int start) {
        String value = String.join(" ", Arrays.copyOfRange(args, start, args.length)).trim();
        if (value.isEmpty()) return "Sebep belirtilmedi";
        return value.length() <= 512 ? value : value.substring(0, 512);
    }
}
