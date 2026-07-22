package dev.zelrah.anticheat.api;

import dev.zelrah.anticheat.check.ViolationListener;
import dev.zelrah.anticheat.data.PlayerSession;

import java.time.Duration;
import java.util.Collection;
import java.util.UUID;
import java.util.function.BiPredicate;
import dev.zelrah.anticheat.check.Check;
import dev.zelrah.anticheat.integration.combatlogx.CombatTagStatus;

public interface ZelrahACApi {
    PlayerSession session(UUID playerId);
    Collection<PlayerSession> sessions();
    void exempt(UUID playerId, Duration duration);
    void registerExemption(String id, BiPredicate<PlayerSession, Check> predicate);
    void unregisterExemption(String id);
    void registerViolationListener(ViolationListener listener);
    void unregisterViolationListener(ViolationListener listener);
    CombatTagStatus combatStatus(UUID playerId);
}
