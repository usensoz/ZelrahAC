package dev.zelrah.anticheat.config;

import dev.zelrah.anticheat.check.CheckCategory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConfigurationManagerLocalizationTest {
    @Test
    void exactEnglishStockValuesMigrateToTurkishDefaults() {
        assertEquals("zelrahac ban %player% Haksız Hareket Avantajı",
                ConfigurationManager.migrateBundledBanCommand(CheckCategory.MOVEMENT,
                        "ban %player% Unfair Movement"));
        assertEquals("<red>Haksız PvP avantajı tespit edildi.</red>",
                ConfigurationManager.migrateBundledKickMessage(CheckCategory.COMBAT,
                        "<red>Unfair combat was detected.</red>"));
        assertEquals("Tekrarlanan sohbet ihlali: %type%",
                ConfigurationManager.migrateBundledMuteReason("Repeated %type% chat violations"));
    }

    @Test
    void namespacedEnglishStockCommandsFromRecentVersionsAlsoMigrate() {
        assertEquals("zelrahac ban %player% Haksız PvP Avantajı",
                ConfigurationManager.migrateBundledBanCommand(CheckCategory.COMBAT,
                        "zelrahac ban %player% Unfair Combat"));
        assertEquals("zelrahac ban %player% Geçersiz İstemci Davranışı",
                ConfigurationManager.migrateBundledBanCommand(CheckCategory.PLAYER,
                        "zelrahac ban %player% Invalid Client Behaviour"));
    }

    @Test
    void administratorCustomizationsRemainUntouched() {
        String command = "litebans:ban %player% Yönetici incelemesi";
        String kick = "<red>Özel sunucu mesajı</red>";
        String mute = "Sohbet kuralları: %type%";

        assertEquals(command, ConfigurationManager.migrateBundledBanCommand(CheckCategory.COMBAT, command));
        assertEquals(kick, ConfigurationManager.migrateBundledKickMessage(CheckCategory.COMBAT, kick));
        assertEquals(mute, ConfigurationManager.migrateBundledMuteReason(mute));
    }
}
