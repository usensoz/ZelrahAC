package dev.zelrah.anticheat.platform;

import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.data.PlayerSessionManager;

public final class ServerTickMonitor implements Runnable {
    private final PlayerSessionManager sessions;
    private long lastTick;
    private double tps = 20.0;

    public ServerTickMonitor(PlayerSessionManager sessions) {
        this.sessions = sessions;
    }

    @Override
    public void run() {
        long now = System.nanoTime();
        double tickMillis = 50.0;
        if (lastTick != 0) {
            tickMillis = (now - lastTick) / 1_000_000.0;
            double instant = Math.min(20.0, 1_000_000_000.0 / Math.max(1.0, now - lastTick));
            tps = tps * 0.92 + instant * 0.08;
        }
        lastTick = now;
        double measuredTickMillis = tickMillis;
        sessions.forEach(session -> session.latency().setServerTiming(tps, measuredTickMillis, now));
    }

    public double tps() { return tps; }
}
