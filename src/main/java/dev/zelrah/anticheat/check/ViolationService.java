package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.data.PlayerSession;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ViolationService {
    private final List<ViolationListener> listeners = new CopyOnWriteArrayList<>();

    public void addListener(ViolationListener listener) {
        listeners.add(listener);
    }

    public void removeListener(ViolationListener listener) {
        listeners.remove(listener);
    }

    public void publish(PlayerSession session, Check check, CheckResult result, double buffer, double vl) {
        if (session.services().exemptions().isExempt(session, check)) return;
        double bonus = session.correlation().record(check.info().category(), check.info().key(), System.nanoTime());
        double risk = session.risk().record(check.info().category(), result.confidence(), result.weight(), bonus);
        Violation violation = new Violation(session.playerId(), session.playerName(), check.info(), vl, buffer,
                result.confidence(), risk, result.evidence(), Instant.now());
        session.services().evidence().capture(session, violation);
        for (ViolationListener listener : listeners) listener.onViolation(violation);
    }
}
