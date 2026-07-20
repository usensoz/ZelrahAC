package dev.zelrah.anticheat.security;

public enum FirewallReason {
    NONE,
    GLOBAL_RATE,
    CATEGORY_RATE,
    OVERSIZED_PAYLOAD,
    INVALID_POSITION,
    INVALID_ROTATION,
    INVALID_ACTION
}
