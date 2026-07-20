package dev.zelrah.anticheat.command;

import dev.zelrah.anticheat.ZelrahACPlugin;
import dev.zelrah.anticheat.check.Check;
import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.evidence.EvidenceSnapshot;
import dev.zelrah.anticheat.metrics.CheckProfiler;
import dev.zelrah.anticheat.processor.GameplaySnapshot;
import dev.zelrah.anticheat.processor.LatencySnapshot;
import dev.zelrah.anticheat.security.PacketFirewallSnapshot;
import dev.zelrah.anticheat.replay.ReplaySession;
import dev.zelrah.anticheat.storage.StoredViolation;
import org.bukkit.command.*;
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
        plugin.punishments().force(target.playerId(), target.playerName());
        plugin.messages().send(sender, "punished", Map.of("player", target.playerName()));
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
                "violations", "exempt", "reload", "debug", "performance", "punish"), args[0]);
        if (args.length == 2 && Set.of("profile", "inspect", "replay", "violations", "exempt", "punish").contains(args[0].toLowerCase(Locale.ROOT))) {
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
