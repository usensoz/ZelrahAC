package dev.zelrah.anticheat.check;

public record CheckInfo(String name, String type, CheckCategory category, String description) {
    public String key() {
        return name.toLowerCase() + "-" + type.toLowerCase();
    }
}
