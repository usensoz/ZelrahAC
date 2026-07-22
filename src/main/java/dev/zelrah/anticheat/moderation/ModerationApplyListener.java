package dev.zelrah.anticheat.moderation;

@FunctionalInterface
public interface ModerationApplyListener {
    void onApplied(ModerationEntry entry);
}
