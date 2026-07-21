package dev.zelrah.anticheat.config;

import dev.zelrah.anticheat.check.CheckSettings;
import dev.zelrah.anticheat.punishment.PunishmentMode;
import dev.zelrah.anticheat.storage.DatabaseConfig;
import dev.zelrah.anticheat.storage.DatabaseRetentionPolicy;
import dev.zelrah.anticheat.exemption.ExemptionPolicy;
import dev.zelrah.anticheat.check.CheckCategory;
import dev.zelrah.anticheat.punishment.PunishmentPlan;
import dev.zelrah.anticheat.security.PacketFirewallConfig;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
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
        YamlConfiguration checks = loadYaml("checks.yml");
        YamlConfiguration punishments = loadYaml("punishments.yml");
        messages = loadYaml("messages.yml");
        YamlConfiguration exemptionYaml = loadYaml("exemptions.yml");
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
                readFirewall(config));
        return runtime;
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
            plans.put(category, new PunishmentPlan(
                    boundedInt(yaml, path + "setback-confidence", 75, 0, 100),
                    boundedDouble(yaml, path + "kick-risk", 90, 1, 100),
                    yaml.getString(path + "kick-message", "<red>Unfair advantage detected.</red>"),
                    boundedDouble(yaml, path + "command-risk", 95, 1, 100),
                    yaml.getString(path + "command", "ban %player% Unfair Advantage")).validated());
        }
        return Map.copyOf(plans);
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
