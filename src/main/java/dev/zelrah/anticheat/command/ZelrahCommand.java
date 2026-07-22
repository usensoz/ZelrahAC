package dev.zelrah.anticheat.command;

import dev.zelrah.anticheat.ZelrahACPlugin;
import dev.zelrah.anticheat.check.Check;
import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.evidence.EvidenceSnapshot;
import dev.zelrah.anticheat.metrics.CheckProfiler;
import dev.zelrah.anticheat.moderation.ModerationEntry;
import dev.zelrah.anticheat.moderation.ModerationService;
import dev.zelrah.anticheat.moderation.PunishmentType;
import dev.zelrah.anticheat.integration.combatlogx.CombatTagStatus;
import dev.zelrah.anticheat.processor.GameplaySnapshot;
import dev.zelrah.anticheat.processor.LatencySnapshot;
import dev.zelrah.anticheat.security.PacketFirewallSnapshot;
import dev.zelrah.anticheat.chat.ChatSecuritySnapshot;
import dev.zelrah.anticheat.replay.ReplaySession;
import dev.zelrah.anticheat.storage.StoredViolation;
import dev.zelrah.anticheat.storage.DatabaseCleanupResult;
import dev.zelrah.anticheat.storage.DatabaseStats;
import org.bukkit.command.*;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.*;

public final class ZelrahCommand implements CommandExecutor, TabCompleter {
    private final ZelrahACPlugin plugin;

    public ZelrahCommand(ZelrahACPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) { plugin.messages().send(sender, "help"); return true; }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "alerts" -> toggle(sender, "zelrahac.alerts", true);
            case "verbose" -> toggle(sender, "zelrahac.verbose", false);
            case "check" -> check(sender, args);
            case "profile" -> profile(sender, args);
            case "inspect" -> inspect(sender, args);
            case "replay" -> replay(sender, args);
            case "violations" -> violations(sender, args);
            case "exempt" -> exempt(sender, args);
            case "reload" -> reload(sender);
            case "debug" -> debug(sender);
            case "performance" -> performance(sender);
            case "punish" -> punish(sender, args);
            case "ban" -> permanentBan(sender, args);
            case "tempban" -> moderate(sender, args, PunishmentType.BAN);
            case "tempmute" -> moderate(sender, args, PunishmentType.MUTE);
            case "kick" -> kick(sender, args);
            case "unban" -> revoke(sender, args, PunishmentType.BAN);
            case "unmute" -> revoke(sender, args, PunishmentType.MUTE);
            case "history" -> moderationHistory(sender, args);
            case "combat" -> combatStatus(sender, args);
            case "rcon" -> rcon(sender, args);
            case "dbstats" -> databaseStats(sender);
            case "dbcleanup" -> databaseCleanup(sender);
            default -> plugin.messages().send(sender, "unknown-command");
        }
        return true;
    }

    private void toggle(CommandSender sender, String permission, boolean alerts) {
        if (!(sender instanceof Player player) || !allowed(sender, permission)) return;
        boolean enabled = alerts ? plugin.alerts().toggleAlerts(player.getUniqueId())
                : plugin.alerts().toggleVerbose(player.getUniqueId());
        plugin.messages().send(sender, "toggle", Map.of("feature", alerts ? "alerts" : "verbose", "state", enabled ? "enabled" : "disabled"));
    }

    private void check(CommandSender sender, String[] args) {
        if (!allowed(sender, "zelrahac.admin")) return;
        if (args.length != 3 || !(args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) {
            plugin.messages().send(sender, "usage-check"); return;
        }
        boolean enabled = args[2].equalsIgnoreCase("on");
        int changed = plugin.setCheckEnabled(args[1], enabled);
        plugin.messages().send(sender, changed == 0 ? "check-not-found" : "check-updated",
                Map.of("check", args[1], "state", enabled ? "enabled" : "disabled", "count", Integer.toString(changed)));
    }

    private void profile(CommandSender sender, String[] args) {
        if (!allowed(sender, "zelrahac.inspect") || args.length != 2) { if (args.length != 2) plugin.messages().send(sender, "usage-player"); return; }
        PlayerSession session = plugin.sessions().get(args[1]);
        if (session == null) { plugin.messages().send(sender, "player-not-found"); return; }
        plugin.messages().send(sender, "profile-header", Map.of("player", session.playerName(),
                "risk", format(session.risk().current()), "ping", format(session.latency().current().pingMillis()),
                "tps", format(session.latency().current().tps())));
        GameplaySnapshot gameplay = session.gameplay().current(System.nanoTime());
        LatencySnapshot latency = session.latency().current();
        PacketFirewallSnapshot firewall = session.firewall().snapshot(System.nanoTime());
        plugin.messages().send(sender, "profile-gameplay", Map.of("style", gameplay.style().name(),
                "move", format(gameplay.movementPacketsPerSecond()), "actions", format(gameplay.actionsPerSecond()),
                "attacks", format(gameplay.attacksPerSecond()), "place", format(gameplay.placementsPerSecond()),
                "dig", format(gameplay.digsPerSecond()), "distance", format(gameplay.distancePerSecond())));
        plugin.messages().send(sender, "profile-network", Map.of("jitter", format(latency.jitterMillis()),
                "loss", format(latency.packetLoss() * 100.0), "timer", format(latency.timerRatio()),
                "pps", format(latency.movementPacketsPerSecond()), "reliable", Boolean.toString(latency.timerReliable()),
                "burst", Boolean.toString(latency.lagBurst())));
        plugin.messages().send(sender, "profile-firewall", Map.of("accepted", Long.toString(firewall.acceptedPackets()),
                "rate", Long.toString(firewall.rateLimitedPackets()), "invalid", Long.toString(firewall.invalidPackets()),
                "oversized", Long.toString(firewall.oversizedPackets()), "reason", firewall.lastReason().name()));
        ChatSecuritySnapshot chat = plugin.chatSecurity().snapshot(session.playerId(), System.nanoTime());
        plugin.messages().send(sender, "profile-chat", Map.of("flood", format(chat.floodBuffer()),
                "flood-incidents", Integer.toString(chat.floodIncidents()), "spam", format(chat.spamBuffer()),
                "spam-incidents", Integer.toString(chat.spamIncidents()), "profanity", format(chat.profanityBuffer()),
                "profanity-incidents", Integer.toString(chat.profanityIncidents()),
                "blocked", Long.toString(chat.blockedMessages())));
        if (plugin.combatLogX().showStatusInProfiles()) {
            CombatTagStatus combat = plugin.combatLogX().status(session.playerId());
            plugin.messages().send(sender, "profile-combat", Map.of(
                    "available", Boolean.toString(combat.available()), "tagged", Boolean.toString(combat.tagged()),
                    "time", formatElapsed(combat.taggedMillis()), "version", combat.pluginVersion()));
        }
        for (Check check : session.checks()) if (check.buffer() > 0.01 || check.violationLevel() > 0.0) {
            plugin.messages().send(sender, "profile-check", Map.of("check", check.info().key(),
                    "buffer", format(check.buffer()), "vl", format(check.violationLevel())));
        }
    }

    private void inspect(CommandSender sender, String[] args) {
        if (!(sender instanceof Player viewer) || !allowed(sender, "zelrahac.inspect")) return;
        if (args.length != 2) { plugin.messages().send(sender, "usage-player"); return; }
        PlayerSession target = plugin.sessions().get(args[1]);
        if (target == null) { plugin.messages().send(sender, "player-not-found"); return; }
        boolean enabled = plugin.alerts().toggleInspect(viewer.getUniqueId(), target.playerId());
        plugin.messages().send(sender, "inspect-toggle", Map.of("player", target.playerName(), "state", enabled ? "enabled" : "disabled"));
    }

    private void replay(CommandSender sender, String[] args) {
        if (!(sender instanceof Player viewer) || !allowed(sender, "zelrahac.inspect")) return;
        if (args.length != 2) { plugin.messages().send(sender, "usage-player"); return; }
        PlayerSession target = plugin.sessions().get(args[1]);
        if (target == null) { plugin.messages().send(sender, "player-not-found"); return; }
        EvidenceSnapshot evidence = plugin.evidence().latest(target.playerId());
        ReplaySession replay = plugin.replays().create(evidence);
        if (replay.size() == 0) { plugin.messages().send(sender, "replay-empty"); return; }
        plugin.replayPlayback().start(viewer.getUniqueId(), replay);
        plugin.messages().send(sender, "replay-started", Map.of("player", target.playerName(), "packets", Integer.toString(replay.size())));
    }

    private void violations(CommandSender sender, String[] args) {
        if (!allowed(sender, "zelrahac.inspect")) return;
        if (args.length != 2) { plugin.messages().send(sender, "usage-player"); return; }
        PlayerSession target = plugin.sessions().get(args[1]);
        if (target == null) { plugin.messages().send(sender, "player-not-found"); return; }
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            List<StoredViolation> stored = plugin.repository().find(target.playerId(), 20);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                plugin.messages().send(sender, "violations-header", Map.of("player", target.playerName(), "count", Integer.toString(stored.size())));
                for (StoredViolation violation : stored) plugin.messages().send(sender, "violation-line",
                        Map.of("check", violation.checkKey(), "vl", format(violation.violationLevel()),
                                "confidence", Integer.toString(violation.confidence()), "risk", format(violation.risk())));
            });
        });
    }

    private void exempt(CommandSender sender, String[] args) {
        if (!allowed(sender, "zelrahac.admin")) return;
        if (args.length != 3) { plugin.messages().send(sender, "usage-exempt"); return; }
        PlayerSession target = plugin.sessions().get(args[1]);
        Duration duration = DurationParser.parse(args[2]);
        if (target == null) { plugin.messages().send(sender, "player-not-found"); return; }
        if (duration == null) { plugin.messages().send(sender, "invalid-duration"); return; }
        plugin.exemptions().exempt(target.playerId(), duration);
        plugin.messages().send(sender, "exempted", Map.of("player", target.playerName(), "duration", args[2]));
    }

    private void reload(CommandSender sender) {
        if (!allowed(sender, "zelrahac.admin")) return;
        plugin.reloadRuntime();
        plugin.messages().send(sender, "reloaded");
    }

    private void debug(CommandSender sender) {
        if (!allowed(sender, "zelrahac.admin")) return;
        PacketFirewallSnapshot firewall = plugin.firewall().totals();
        plugin.messages().send(sender, "debug", Map.of("players", Integer.toString(plugin.sessions().all().size()),
                "mode", plugin.punishments().mode().name(), "tps", format(plugin.tickMonitor().tps()),
                "allowed", Long.toString(firewall.acceptedPackets()), "blocked", Long.toString(firewall.rateLimitedPackets()
                        + firewall.invalidPackets() + firewall.oversizedPackets())));
    }

    private void performance(CommandSender sender) {
        if (!allowed(sender, "zelrahac.admin")) return;
        List<Map.Entry<String, CheckProfiler.TimingSnapshot>> entries = new ArrayList<>(plugin.profiler().snapshot().entrySet());
        entries.sort((a, b) -> Long.compare(b.getValue().averageNanos(), a.getValue().averageNanos()));
        plugin.messages().send(sender, "performance-header");
        for (int i = 0; i < Math.min(10, entries.size()); i++) {
            Map.Entry<String, CheckProfiler.TimingSnapshot> entry = entries.get(i);
            plugin.messages().send(sender, "performance-line", Map.of("check", entry.getKey(),
                    "average", Long.toString(entry.getValue().averageNanos()),
                    "maximum", Long.toString(entry.getValue().maximumNanos()),
                    "calls", Long.toString(entry.getValue().calls())));
        }
    }

    private void punish(CommandSender sender, String[] args) {
        if (!allowed(sender, "zelrahac.admin")) return;
        if (args.length != 2) { plugin.messages().send(sender, "usage-player"); return; }
        PlayerSession target = plugin.sessions().get(args[1]);
        if (target == null) { plugin.messages().send(sender, "player-not-found"); return; }
        boolean executed = plugin.punishments().force(target.playerId(), target.playerName(), sender.getName());
        plugin.messages().send(sender, executed ? "punished" : "punish-shadow-blocked", Map.of("player", target.playerName()));
    }

    @SuppressWarnings("deprecation")
    private void moderate(CommandSender sender, String[] args, PunishmentType type) {
        String permission = type == PunishmentType.BAN ? "zelrahac.tempban" : "zelrahac.tempmute";
        if (!allowed(sender, permission)) return;
        if (args.length < 4) {
            plugin.messages().send(sender, type == PunishmentType.BAN ? "usage-tempban" : "usage-tempmute");
            return;
        }
        Duration duration = DurationParser.parse(args[2]);
        if (duration == null) { plugin.messages().send(sender, "invalid-duration"); return; }
        OfflinePlayer target = plugin.getServer().getOfflinePlayer(args[1]);
        String name = target.getName() == null ? args[1] : target.getName();
        String reason = reason(args, 3);
        ModerationEntry entry = plugin.moderation().apply(target.getUniqueId(), name, type, duration, reason, sender.getName());
        if (type == PunishmentType.BAN) disconnectBannedPlayer(target.getUniqueId(), reason, false);
        plugin.messages().send(sender, "moderation-applied", Map.of("type", type.name(), "player", name,
                "duration", args[2], "reason", reason, "remaining", ModerationService.formatRemaining(entry)));
    }

    @SuppressWarnings("deprecation")
    private void permanentBan(CommandSender sender, String[] args) {
        if (!allowed(sender, "zelrahac.ban")) return;
        if (args.length < 3) { plugin.messages().send(sender, "usage-ban"); return; }
        OfflinePlayer target = plugin.getServer().getOfflinePlayer(args[1]);
        String name = target.getName() == null ? args[1] : target.getName();
        String reason = reason(args, 2);
        ModerationEntry entry = plugin.moderation().applyPermanent(target.getUniqueId(), name, PunishmentType.BAN,
                reason, sender.getName());
        disconnectBannedPlayer(target.getUniqueId(), reason, true);
        plugin.messages().send(sender, "moderation-applied", Map.of("type", "BAN", "player", name,
                "duration", "permanent", "reason", reason, "remaining", ModerationService.formatRemaining(entry)));
    }

    private void kick(CommandSender sender, String[] args) {
        if (!allowed(sender, "zelrahac.kick")) return;
        if (args.length < 3) { plugin.messages().send(sender, "usage-kick"); return; }
        Player target = plugin.getServer().getPlayerExact(args[1]);
        if (target == null) { plugin.messages().send(sender, "player-not-found"); return; }
        String reason = reason(args, 2);
        plugin.combatLogX().prepareAdministrativeRemoval(target);
        plugin.moderation().recordKick(target.getUniqueId(), target.getName(), reason, sender.getName());
        target.kickPlayer(plugin.messages().format("kick-screen", Map.of("reason", reason, "actor", sender.getName())));
        plugin.messages().send(sender, "kick-applied", Map.of("player", target.getName(), "reason", reason));
    }

    private void disconnectBannedPlayer(UUID playerId, String reason, boolean permanent) {
        Player online = plugin.getServer().getPlayer(playerId);
        if (online == null) return;
        plugin.combatLogX().prepareAdministrativeRemoval(online);
        String key = permanent ? "ban-kick-permanent" : "ban-kick-temporary";
        online.kickPlayer(plugin.messages().format(key, Map.of("reason", reason)));
    }

    @SuppressWarnings("deprecation")
    private void revoke(CommandSender sender, String[] args, PunishmentType type) {
        String permission = type == PunishmentType.BAN ? "zelrahac.unban" : "zelrahac.unmute";
        if (!allowed(sender, permission)) return;
        if (args.length != 2) { plugin.messages().send(sender, "usage-player"); return; }
        OfflinePlayer target = plugin.getServer().getOfflinePlayer(args[1]);
        boolean active = plugin.moderation().revoke(target.getUniqueId(), type, sender.getName());
        plugin.messages().send(sender, "moderation-revoked", Map.of("type", type.name(), "player", args[1],
                "state", active ? "active punishment removed" : "no active in-memory punishment"));
    }

    @SuppressWarnings("deprecation")
    private void moderationHistory(CommandSender sender, String[] args) {
        if (!allowed(sender, "zelrahac.history")) return;
        if (args.length != 2) { plugin.messages().send(sender, "usage-player"); return; }
        OfflinePlayer target = plugin.getServer().getOfflinePlayer(args[1]);
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            List<ModerationEntry> entries = plugin.moderation().history(target.getUniqueId(), 20);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                plugin.messages().send(sender, "moderation-history", Map.of("player", args[1], "count", Integer.toString(entries.size())));
                for (ModerationEntry entry : entries) {
                    boolean active = entry.active() && !entry.expired(java.time.Instant.now());
                    plugin.messages().send(sender, "moderation-history-line", Map.of(
                            "type", entry.type().name(), "reason", entry.reason(), "actor", entry.actor(),
                            "active", Boolean.toString(active),
                            "remaining", active ? ModerationService.formatRemaining(entry) : "inactive"));
                }
            });
        });
    }

    private void combatStatus(CommandSender sender, String[] args) {
        if (!allowed(sender, "zelrahac.inspect")) return;
        if (args.length != 2) { plugin.messages().send(sender, "usage-player"); return; }
        Player target = plugin.getServer().getPlayerExact(args[1]);
        if (target == null) { plugin.messages().send(sender, "player-not-found"); return; }
        CombatTagStatus status = plugin.combatLogX().status(target);
        if (!status.available()) {
            plugin.messages().send(sender, "combatlogx-unavailable", Map.of("version", status.pluginVersion()));
            return;
        }
        plugin.messages().send(sender, "combatlogx-status", Map.of("player", target.getName(),
                "tagged", Boolean.toString(status.tagged()), "time", formatElapsed(status.taggedMillis()),
                "version", status.pluginVersion()));
    }

    private void rcon(CommandSender sender, String[] args) {
        if (!(sender instanceof ConsoleCommandSender) || !allowed(sender, "zelrahac.rcon")) return;
        if (args.length == 2 && args[1].equalsIgnoreCase("status")) {
            sender.sendMessage("ZELRAH_JSON {\"ok\":true,\"online\":" + plugin.getServer().getOnlinePlayers().size()
                    + ",\"max\":" + plugin.getServer().getMaxPlayers() + ",\"tps\":" + format(plugin.tickMonitor().tps())
                    + ",\"mode\":\"" + plugin.punishments().mode().name() + "\"}");
            return;
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("player")) {
            PlayerSession session = plugin.sessions().get(args[2]);
            if (session == null) sender.sendMessage("ZELRAH_JSON {\"ok\":false,\"error\":\"PLAYER_OFFLINE\"}");
            else sender.sendMessage("ZELRAH_JSON {\"ok\":true,\"name\":\"" + json(session.playerName())
                    + "\",\"uuid\":\"" + session.playerId() + "\",\"risk\":" + format(session.risk().current())
                    + ",\"ping\":" + format(session.latency().current().pingMillis())
                    + ",\"combatTagged\":" + plugin.combatLogX().status(session.playerId()).tagged() + "}");
            return;
        }
        if (args.length == 2 && args[1].equalsIgnoreCase("dbstats")) {
            DatabaseStats stats = plugin.databaseMaintenance().cachedStats();
            sender.sendMessage("ZELRAH_JSON {\"ok\":true,\"violations\":" + stats.violations()
                    + ",\"punishments\":" + stats.punishments() + ",\"activePunishments\":" + stats.activePunishments()
                    + ",\"bytes\":" + stats.fileBytes() + ",\"deleted\":" + stats.totalDeleted()
                    + ",\"running\":" + stats.cleanupRunning() + "}");
            return;
        }
        if (args.length == 2 && args[1].equalsIgnoreCase("dbcleanup")) {
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> plugin.databaseMaintenance().cleanup());
            sender.sendMessage("ZELRAH_JSON {\"ok\":true,\"accepted\":true}");
            return;
        }
        sender.sendMessage("ZELRAH_JSON {\"ok\":false,\"error\":\"USAGE\"}");
    }

    private void databaseStats(CommandSender sender) {
        if (!allowed(sender, "zelrahac.admin")) return;
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            DatabaseStats stats = plugin.databaseMaintenance().stats();
            plugin.getServer().getScheduler().runTask(plugin, () -> plugin.messages().send(sender, "database-stats", Map.of(
                    "violations", Long.toString(stats.violations()), "punishments", Long.toString(stats.punishments()),
                    "active", Long.toString(stats.activePunishments()), "size", humanBytes(stats.fileBytes()),
                    "deleted", Long.toString(stats.totalDeleted()), "running", Boolean.toString(stats.cleanupRunning()))));
        });
    }

    private void databaseCleanup(CommandSender sender) {
        if (!allowed(sender, "zelrahac.admin")) return;
        plugin.messages().send(sender, "database-cleanup-started");
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            DatabaseCleanupResult result = plugin.databaseMaintenance().cleanup();
            plugin.getServer().getScheduler().runTask(plugin, () -> plugin.messages().send(sender, "database-cleanup-finished", Map.of(
                    "violations", Integer.toString(result.deletedViolations()), "punishments", Integer.toString(result.deletedPunishments()),
                    "expired", Integer.toString(result.expiredPunishments()), "elapsed", Long.toString(result.elapsedMillis()),
                    "state", result.skipped() ? "already running" : "completed")));
        });
    }

    private static String humanBytes(long bytes) {
        if (bytes < 0) return "n/a";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KiB", bytes / 1024.0);
        if (bytes < 1024L * 1024 * 1024) return String.format(Locale.ROOT, "%.1f MiB", bytes / (1024.0 * 1024));
        return String.format(Locale.ROOT, "%.2f GiB", bytes / (1024.0 * 1024 * 1024));
    }

    private static String json(String input) {
        return input.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }

    private static String reason(String[] args, int start) {
        String joined = String.join(" ", Arrays.copyOfRange(args, start, args.length)).trim();
        if (joined.isEmpty()) return "Sebep belirtilmedi";
        return joined.length() <= 512 ? joined : joined.substring(0, 512);
    }

    private static String formatElapsed(long millis) {
        long seconds = Math.max(0L, millis / 1_000L);
        long minutes = seconds / 60L;
        seconds %= 60L;
        return minutes > 0 ? minutes + "m " + seconds + "s" : seconds + "s";
    }

    private boolean allowed(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) return true;
        plugin.messages().send(sender, "no-permission");
        return false;
    }

    private static String format(double value) { return String.format(Locale.ROOT, "%.2f", value); }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return filter(List.of("alerts", "verbose", "check", "profile", "inspect", "replay",
                "violations", "exempt", "reload", "debug", "performance", "punish", "ban", "tempban", "tempmute",
                "kick", "unban", "unmute", "history", "combat", "rcon", "dbstats", "dbcleanup"), args[0]);
        if (args.length == 2 && Set.of("profile", "inspect", "replay", "violations", "exempt", "punish",
                "ban", "tempban", "tempmute", "kick", "unban", "unmute", "history", "combat")
                .contains(args[0].toLowerCase(Locale.ROOT))) {
            List<String> names = new ArrayList<>();
            for (PlayerSession session : plugin.sessions().all()) names.add(session.playerName());
            return filter(names, args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("check")) return filter(List.of("on", "off"), args[2]);
        return List.of();
    }

    private static List<String> filter(List<String> choices, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String choice : choices) if (choice.toLowerCase(Locale.ROOT).startsWith(lower)) result.add(choice);
        return result;
    }
}
