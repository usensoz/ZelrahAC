package dev.zelrah.anticheat.moderation;

public record ModerationAnnouncementConfig(boolean enabled, boolean announceBans,
                                           boolean announceMutes, long duplicateCooldownMillis,
                                           String automaticLabel, String manualLabel,
                                           String permanentLabel) {
    public ModerationAnnouncementConfig {
        automaticLabel = normalize(automaticLabel, "Otomatik Sistem");
        manualLabel = normalize(manualLabel, "Yetkili İşlemi");
        permanentLabel = normalize(permanentLabel, "Kalıcı");
    }

    public static ModerationAnnouncementConfig disabled() {
        return new ModerationAnnouncementConfig(false, false, false, 5_000,
                "Otomatik Sistem", "Yetkili İşlemi", "Kalıcı");
    }

    private static String normalize(String value, String fallback) {
        if (value == null || value.isBlank()) return fallback;
        String trimmed = value.trim();
        return trimmed.length() <= 64 ? trimmed : trimmed.substring(0, 64);
    }
}
