package dev.zelrah.anticheat.config;

import dev.zelrah.anticheat.check.CheckSettings;
import dev.zelrah.anticheat.punishment.PunishmentMode;
import dev.zelrah.anticheat.storage.DatabaseConfig;
import dev.zelrah.anticheat.storage.DatabaseRetentionPolicy;
import dev.zelrah.anticheat.exemption.ExemptionPolicy;
import dev.zelrah.anticheat.check.CheckCategory;
import dev.zelrah.anticheat.punishment.PunishmentPlan;
import dev.zelrah.anticheat.security.PacketFirewallConfig;
import dev.zelrah.anticheat.integration.combatlogx.CombatLogXConfig;
import dev.zelrah.anticheat.chat.ChatSecurityConfig;
import dev.zelrah.anticheat.moderation.ModerationAnnouncementConfig;
import dev.zelrah.anticheat.promotion.AntiCheatBroadcastConfig;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.EnumMap;
import java.util.Map;

public final class ConfigurationManager {
    private final JavaPlugin plugin;
    private final CheckSettingsRepository checkSettings;
    private YamlConfiguration messages;
    private RuntimeConfig runtime;

    public ConfigurationManager(JavaPlugin plugin, CheckSettingsRepository checkSettings) {
        this.plugin = plugin;
        this.checkSettings = checkSettings;
    }

    public RuntimeConfig load() {
        for (String resource : List.of("config.yml", "checks.yml", "punishments.yml", "messages.yml", "exemptions.yml")) {
            File file = new File(plugin.getDataFolder(), resource);
            if (!file.isFile()) plugin.saveResource(resource, false);
        }
        YamlConfiguration config = loadYaml("config.yml");
        // Existing installations inherit newly introduced safe defaults without their file being rewritten.
        config.setDefaults(loadBundledYaml("config.yml"));
        YamlConfiguration checks = loadYaml("checks.yml");
        YamlConfiguration punishments = loadYaml("punishments.yml");
        messages = loadYaml("messages.yml");
        // Preserve administrator overrides while making newly introduced message keys immediately
        // available after an upgrade without rewriting the existing file.
        messages.setDefaults(loadBundledYaml("messages.yml"));
        YamlConfiguration exemptionYaml = loadYaml("exemptions.yml");
        readChecks(loadBundledYaml("checks.yml"));
        readChecks(checks);
        PunishmentMode mode = parseMode(config.getString("mode", "SHADOW"));
        DatabaseConfig.Type databaseType = parseDatabaseType(config.getString("database.type", "SQLITE"));
        DatabaseConfig database = new DatabaseConfig(databaseType,
                config.getString("database.host", "127.0.0.1"), boundedInt(config, "database.port", 3306, 1, 65535),
                config.getString("database.database", "zelrahac"), config.getString("database.username", "root"),
                config.getString("database.password", ""), config.getBoolean("database.use-ssl", false));
        runtime = new RuntimeConfig(mode, readPunishmentPlans(punishments), config.getString("webhook.url", ""),
                database, new DatabaseRetentionPolicy(
                        boundedInt(config, "database.retention.violations-days", 30, 1, 3650),
                        boundedInt(config, "database.retention.moderation-days", 180, 1, 3650),
                        boundedInt(config, "database.retention.cleanup-interval-hours", 6, 1, 168),
                        boundedInt(config, "database.retention.batch-size", 500, 50, 5000),
                        boundedInt(config, "database.retention.maximum-deletes-per-run", 10000, 100, 100000),
                        boundedInt(config, "database.retention.maximum-violation-rows", 250000, 1000, 10000000),
                        boundedInt(config, "database.retention.maximum-punishment-rows", 50000, 1000, 1000000)),
                config.getString("bedrock.username-prefix", "."),
                new ExemptionPolicy(
                        boundedInt(exemptionYaml, "windows.join-ms", 2000, 0, 30000),
                        boundedInt(exemptionYaml, "windows.teleport-ms", 1500, 0, 30000),
                        boundedInt(exemptionYaml, "windows.world-change-ms", 2000, 0, 30000),
                        boundedDouble(exemptionYaml, "network.maximum-packet-loss", 0.15, 0, 1),
                        exemptionYaml.getBoolean("bedrock.exempt-incompatible-checks", true)),
                readFirewall(config),
                new CombatLogXConfig(
                        config.getBoolean("integrations.combatlogx.enabled", true),
                        config.getBoolean("integrations.combatlogx.untag-on-administrative-removal", true),
                        config.getBoolean("integrations.combatlogx.show-status-in-profile", true),
                        config.getBoolean("integrations.combatlogx.audit-punishments", true)),
                readChatSecurity(config),
                readModerationAnnouncements(config),
                readAntiCheatBroadcasts(config));
        return runtime;
    }

    private AntiCheatBroadcastConfig readAntiCheatBroadcasts(YamlConfiguration yaml) {
        int minimumMinutes = boundedInt(yaml,
                "anticheat-broadcasts.minimum-interval-minutes", 20, 1, 1440);
        int maximumMinutes = boundedInt(yaml,
                "anticheat-broadcasts.maximum-interval-minutes", 35, 1, 1440);
        if (maximumMinutes < minimumMinutes) {
            plugin.getLogger().warning("Invalid anticheat-broadcast interval; maximum was raised to minimum");
            maximumMinutes = minimumMinutes;
        }
        return new AntiCheatBroadcastConfig(
                yaml.getBoolean("anticheat-broadcasts.enabled", true),
                minimumMinutes * 60_000L,
                maximumMinutes * 60_000L,
                boundedInt(yaml, "anticheat-broadcasts.minimum-online-players", 2, 0, 1000));
    }

    private ModerationAnnouncementConfig readModerationAnnouncements(YamlConfiguration yaml) {
        return new ModerationAnnouncementConfig(
                yaml.getBoolean("moderation.announcements.enabled", true),
                yaml.getBoolean("moderation.announcements.bans", true),
                yaml.getBoolean("moderation.announcements.mutes", true),
                boundedInt(yaml, "moderation.announcements.duplicate-cooldown-seconds", 5, 0, 60) * 1000L,
                yaml.getString("moderation.announcements.automatic-label", "Otomatik Sistem"),
                yaml.getString("moderation.announcements.manual-label", "Yetkili İşlemi"),
                yaml.getString("moderation.announcements.permanent-label", "Kalıcı"));
    }

    private ChatSecurityConfig readChatSecurity(YamlConfiguration yaml) {
        ChatSecurityConfig.Flood flood = new ChatSecurityConfig.Flood(
                boundedInt(yaml, "chat-protection.flood.minimum-interval-millis", 650, 100, 5000),
                boundedInt(yaml, "chat-protection.flood.rapid-burst-allowance", 1, 0, 5),
                boundedInt(yaml, "chat-protection.flood.window-millis", 5000, 1000, 30000),
                boundedInt(yaml, "chat-protection.flood.maximum-messages", 7, 2, 40),
                boundedDouble(yaml, "chat-protection.flood.buffer-threshold", 4.5, 0.5, 100),
                boundedDouble(yaml, "chat-protection.flood.increment", 1.0, 0.1, 20),
                boundedDouble(yaml, "chat-protection.flood.decay-per-second", 0.45, 0, 20),
                boundedInt(yaml, "chat-protection.flood.minimum-incidents", 4, 2, 20));
        ChatSecurityConfig.Spam spam = new ChatSecurityConfig.Spam(
                boundedInt(yaml, "chat-protection.spam.duplicate-window-seconds", 20, 1, 300) * 1000L,
                boundedDouble(yaml, "chat-protection.spam.similarity-threshold", 0.90, 0.65, 1.0),
                boundedInt(yaml, "chat-protection.spam.repeated-character-limit", 10, 4, 64),
                boundedDouble(yaml, "chat-protection.spam.buffer-threshold", 3.5, 0.5, 100),
                boundedDouble(yaml, "chat-protection.spam.increment", 1.0, 0.1, 20),
                boundedDouble(yaml, "chat-protection.spam.decay-per-second", 0.25, 0, 20),
                boundedInt(yaml, "chat-protection.spam.minimum-incidents", 3, 2, 20));
        ChatSecurityConfig.Profanity profanity = new ChatSecurityConfig.Profanity(
                yaml.getBoolean("chat-protection.profanity.enabled", true),
                yaml.getStringList("chat-protection.profanity.words"),
                boundedDouble(yaml, "chat-protection.profanity.buffer-threshold", 4.0, 0.5, 100),
                boundedDouble(yaml, "chat-protection.profanity.increment", 1.5, 0.1, 20),
                boundedDouble(yaml, "chat-protection.profanity.decay-per-second", 0.12, 0, 20),
                boundedInt(yaml, "chat-protection.profanity.minimum-incidents", 3, 2, 20));
        ChatSecurityConfig.Actions actions = new ChatSecurityConfig.Actions(
                yaml.getBoolean("chat-protection.actions.automatic-mute", true),
                boundedInt(yaml, "chat-protection.actions.automatic-mute-seconds", 600, 30, 604800),
                boundedInt(yaml, "chat-protection.actions.warning-cooldown-millis", 1500, 250, 30000),
                boundedInt(yaml, "chat-protection.actions.incident-reset-seconds", 90, 10, 3600) * 1000L,
                yaml.getBoolean("chat-protection.actions.staff-alerts", true),
                migrateBundledMuteReason(yaml.getString("chat-protection.actions.mute-reason",
                        "Tekrarlanan sohbet ihlali: %type%")));
        return new ChatSecurityConfig(yaml.getBoolean("chat-protection.enabled", true),
                yaml.getBoolean("chat-protection.cancel-suspicious-messages", true),
                flood, spam, profanity, actions);
    }

    private PacketFirewallConfig readFirewall(YamlConfiguration yaml) {
        return new PacketFirewallConfig(
                yaml.getBoolean("firewall.enabled", true),
                boundedInt(yaml, "firewall.rates.global-per-second", 900, 100, 10000),
                boundedInt(yaml, "firewall.rates.movement-per-second", 160, 40, 2000),
                boundedInt(yaml, "firewall.rates.combat-per-second", 120, 20, 2000),
                boundedInt(yaml, "firewall.rates.interaction-per-second", 180, 20, 2000),
                boundedInt(yaml, "firewall.rates.inventory-per-second", 160, 20, 2000),
                boundedInt(yaml, "firewall.rates.payload-per-second", 40, 5, 500),
                boundedInt(yaml, "firewall.rates.chat-per-second", 40, 5, 500),
                boundedInt(yaml, "firewall.rates.other-per-second", 500, 50, 5000),
                boundedDouble(yaml, "firewall.rates.burst-multiplier", 1.5, 1.0, 5.0),
                boundedInt(yaml, "firewall.payload.maximum-plugin-message-bytes", 32767, 1024, 1_048_576),
                boundedInt(yaml, "firewall.payload.maximum-book-characters", 50000, 1000, 500000),
                boundedInt(yaml, "firewall.payload.maximum-sign-characters", 2000, 128, 50000),
                boundedInt(yaml, "firewall.payload.maximum-command-characters", 2048, 256, 32767),
                boundedDouble(yaml, "firewall.validation.maximum-coordinate", 3.0E7, 1000, 3.0E7));
    }

    private Map<CheckCategory, PunishmentPlan> readPunishmentPlans(YamlConfiguration yaml) {
        Map<CheckCategory, PunishmentPlan> plans = new EnumMap<>(CheckCategory.class);
        for (CheckCategory category : CheckCategory.values()) {
            String path = "ladders." + category.name().toLowerCase(Locale.ROOT) + '.';
            String command = yaml.getString(path + "command", defaultBanCommand(category));
            command = migrateBundledBanCommand(category, command);
            String kickMessage = yaml.getString(path + "kick-message", defaultKickMessage(category));
            kickMessage = migrateBundledKickMessage(category, kickMessage);
            plans.put(category, new PunishmentPlan(
                    boundedInt(yaml, path + "setback-confidence", 75, 0, 100),
                    boundedDouble(yaml, path + "kick-risk", 90, 1, 100),
                    kickMessage,
                    boundedDouble(yaml, path + "command-risk", 95, 1, 100), command).validated());
        }
        return Map.copyOf(plans);
    }

    static String migrateBundledBanCommand(CheckCategory category, String configured) {
        String oldDefault = switch (category) {
            case MOVEMENT -> "ban %player% Unfair Movement";
            case COMBAT -> "ban %player% Unfair Combat";
            case PLAYER -> "ban %player% Invalid Client Behaviour";
        };
        if (configured.equalsIgnoreCase(oldDefault)
                || configured.equalsIgnoreCase("zelrahac " + oldDefault)) {
            return defaultBanCommand(category);
        }
        return configured;
    }

    static String migrateBundledKickMessage(CheckCategory category, String configured) {
        String oldDefault = switch (category) {
            case MOVEMENT -> "<red>Unfair movement was detected.</red>";
            case COMBAT -> "<red>Unfair combat was detected.</red>";
            case PLAYER -> "<red>Invalid client behaviour was detected.</red>";
        };
        if (configured.equalsIgnoreCase(oldDefault)
                || configured.equalsIgnoreCase("<red>Unfair advantage detected.</red>")) {
            return defaultKickMessage(category);
        }
        return configured;
    }

    static String migrateBundledMuteReason(String configured) {
        if (configured.equalsIgnoreCase("Repeated %type% chat violations")) {
            return "Tekrarlanan sohbet ihlali: %type%";
        }
        return configured;
    }

    private static String defaultBanCommand(CheckCategory category) {
        return switch (category) {
            case MOVEMENT -> "zelrahac ban %player% Haksız Hareket Avantajı";
            case COMBAT -> "zelrahac ban %player% Haksız PvP Avantajı";
            case PLAYER -> "zelrahac ban %player% Geçersiz İstemci Davranışı";
        };
    }

    private static String defaultKickMessage(CheckCategory category) {
        return switch (category) {
            case MOVEMENT -> "<red>Haksız hareket avantajı tespit edildi.</red>";
            case COMBAT -> "<red>Haksız PvP avantajı tespit edildi.</red>";
            case PLAYER -> "<red>Geçersiz istemci davranışı tespit edildi.</red>";
        };
    }

    private void readChecks(YamlConfiguration yaml) {
        ConfigurationSection section = yaml.getConfigurationSection("checks");
        if (section == null) {
            plugin.getLogger().warning("checks.yml has no 'checks' section; safe defaults will be used");
            return;
        }
        for (String key : section.getKeys(false)) {
            String path = "checks." + key + '.';
            CheckSettings settings = new CheckSettings(yaml.getBoolean(path + "enabled", true),
                    yaml.getBoolean(path + "punishable", false), yaml.getBoolean(path + "setback", false),
                    boundedDouble(yaml, path + "threshold", 8, 1, 100),
                    boundedDouble(yaml, path + "buffer", 12, 1, 100),
                    boundedDouble(yaml, path + "decay", 0.08, 0, 10),
                    boundedDouble(yaml, path + "minimum-tps", 18.5, 1, 20),
                    boundedInt(yaml, path + "maximum-ping", 350, 50, 5000));
            checkSettings.put(key, settings);
        }
    }

    private YamlConfiguration loadYaml(String name) {
        File file = new File(plugin.getDataFolder(), name);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        if (!yaml.getKeys(true).isEmpty()) return yaml;
        plugin.getLogger().warning(name + " is empty or invalid; bundled safe values will be used where possible");
        return yaml;
    }

    private YamlConfiguration loadBundledYaml(String name) {
        try (InputStream stream = plugin.getResource(name)) {
            if (stream == null) {
                plugin.getLogger().warning("Bundled " + name + " is missing; generic safe defaults will be used");
                return new YamlConfiguration();
            }
            return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not read bundled " + name + "; generic safe defaults will be used");
            return new YamlConfiguration();
        }
    }

    private double boundedDouble(YamlConfiguration yaml, String path, double fallback, double min, double max) {
        double value = yaml.getDouble(path, fallback);
        if (!Double.isFinite(value) || value < min || value > max) {
            plugin.getLogger().warning("Invalid " + path + "; using " + fallback);
            return fallback;
        }
        return value;
    }

    private int boundedInt(YamlConfiguration yaml, String path, int fallback, int min, int max) {
        int value = yaml.getInt(path, fallback);
        if (value < min || value > max) {
            plugin.getLogger().warning("Invalid " + path + "; using " + fallback);
            return fallback;
        }
        return value;
    }

    private PunishmentMode parseMode(String value) {
        try { return PunishmentMode.valueOf(value.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException exception) { plugin.getLogger().warning("Invalid mode; using SHADOW"); return PunishmentMode.SHADOW; }
    }

    private DatabaseConfig.Type parseDatabaseType(String value) {
        try { return DatabaseConfig.Type.valueOf(value.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException exception) { plugin.getLogger().warning("Invalid database type; using SQLITE"); return DatabaseConfig.Type.SQLITE; }
    }

    public YamlConfiguration messages() { return messages; }
    public RuntimeConfig runtime() { return runtime; }
}
