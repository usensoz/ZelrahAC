package dev.zelrah.anticheat.check;

@FunctionalInterface
public interface ViolationListener {
    void onViolation(Violation violation);
}
