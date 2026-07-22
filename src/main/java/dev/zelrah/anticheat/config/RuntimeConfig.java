package dev.zelrah.anticheat.config;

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
import java.util.Map;

public record RuntimeConfig(PunishmentMode mode, Map<CheckCategory, PunishmentPlan> punishmentPlans,
                            String webhookUrl, DatabaseConfig database, DatabaseRetentionPolicy retention, String bedrockPrefix,
                            ExemptionPolicy exemptionPolicy, PacketFirewallConfig firewall,
                            CombatLogXConfig combatLogX, ChatSecurityConfig chatSecurity,
                            ModerationAnnouncementConfig moderationAnnouncements,
                            AntiCheatBroadcastConfig antiCheatBroadcasts) {
}
