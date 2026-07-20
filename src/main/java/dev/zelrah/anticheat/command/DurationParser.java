package dev.zelrah.anticheat.command;

import java.time.Duration;

public final class DurationParser {
    private DurationParser() { }

    public static Duration parse(String input) {
        if (input == null || input.length() < 2) return null;
        long value;
        try { value = Long.parseLong(input.substring(0, input.length() - 1)); }
        catch (NumberFormatException exception) { return null; }
        if (value <= 0 || value > 3650) return null;
        return switch (Character.toLowerCase(input.charAt(input.length() - 1))) {
            case 's' -> Duration.ofSeconds(value);
            case 'm' -> Duration.ofMinutes(value);
            case 'h' -> Duration.ofHours(value);
            case 'd' -> Duration.ofDays(value);
            default -> null;
        };
    }
}
