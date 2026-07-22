package dev.zelrah.anticheat.chat;

import java.util.Locale;

public enum ChatViolationType {
    FLOOD,
    SPAM,
    PROFANITY;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
