package dev.zelrah.anticheat.check;

import java.util.List;

@FunctionalInterface
public interface CheckFactory {
    List<Check> createChecks();
}
