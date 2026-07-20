package dev.zelrah.anticheat.config;

import dev.zelrah.anticheat.punishment.PunishmentMode;
import dev.zelrah.anticheat.storage.DatabaseConfig;
import dev.zelrah.anticheat.exemption.ExemptionPolicy;
import dev.zelrah.anticheat.check.CheckCategory;
import dev.zelrah.anticheat.punishment.PunishmentPlan;
import dev.zelrah.anticheat.security.PacketFirewallConfig;
import java.util.Map;

public record RuntimeConfig(PunishmentMode mode, Map<CheckCategory, PunishmentPlan> punishmentPlans,
                            String webhookUrl, DatabaseConfig database, String bedrockPrefix,
                            ExemptionPolicy exemptionPolicy, PacketFirewallConfig firewall) {
}
