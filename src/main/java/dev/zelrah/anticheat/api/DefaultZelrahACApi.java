package dev.zelrah.anticheat.api;

import dev.zelrah.anticheat.check.Check;
import dev.zelrah.anticheat.check.ViolationListener;
import dev.zelrah.anticheat.check.ViolationService;
import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.data.PlayerSessionManager;
import dev.zelrah.anticheat.exemption.ExemptionManager;
import dev.zelrah.anticheat.integration.combatlogx.CombatLogXIntegration;
import dev.zelrah.anticheat.integration.combatlogx.CombatTagStatus;

import java.time.Duration;
import java.util.Collection;
import java.util.UUID;
import java.util.function.BiPredicate;

public final class DefaultZelrahACApi implements ZelrahACApi {
    private final PlayerSessionManager sessions;
    private final ExemptionManager exemptions;
    private final ViolationService violations;
    private final CombatLogXIntegration combatLogX;

    public DefaultZelrahACApi(PlayerSessionManager sessions, ExemptionManager exemptions, ViolationService violations,
                              CombatLogXIntegration combatLogX) {
        this.sessions = sessions;
        this.exemptions = exemptions;
        this.violations = violations;
        this.combatLogX = combatLogX;
    }

    @Override public PlayerSession session(UUID playerId) { return sessions.get(playerId); }
    @Override public Collection<PlayerSession> sessions() { return sessions.all(); }
    @Override public void exempt(UUID playerId, Duration duration) { exemptions.exempt(playerId, duration); }
    @Override public void registerExemption(String id, BiPredicate<PlayerSession, Check> predicate) { exemptions.register(id, predicate); }
    @Override public void unregisterExemption(String id) { exemptions.unregister(id); }
    @Override public void registerViolationListener(ViolationListener listener) { violations.addListener(listener); }
    @Override public void unregisterViolationListener(ViolationListener listener) { violations.removeListener(listener); }
    @Override public CombatTagStatus combatStatus(UUID playerId) { return combatLogX.status(playerId); }
}
