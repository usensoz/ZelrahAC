package dev.zelrah.anticheat.chat;

public record ChatDecision(int reasonMask, boolean blocked, boolean warning, boolean automaticMute,
                           ChatViolationType primaryType, double buffer, double threshold,
                           int incidents, String excerpt) {
    private static final ChatDecision ALLOW = new ChatDecision(0, false, false, false,
            null, 0.0, 0.0, 0, "");

    public static ChatDecision allow() {
        return ALLOW;
    }

    public boolean suspicious() {
        return reasonMask != 0;
    }

    public boolean includes(ChatViolationType type) {
        return type != null && (reasonMask & (1 << type.ordinal())) != 0;
    }

    public String typeList() {
        if (reasonMask == 0) return "none";
        StringBuilder result = new StringBuilder(24);
        for (ChatViolationType type : ChatViolationType.values()) {
            if (!includes(type)) continue;
            if (!result.isEmpty()) result.append('+');
            result.append(type.key());
        }
        return result.toString();
    }
}
