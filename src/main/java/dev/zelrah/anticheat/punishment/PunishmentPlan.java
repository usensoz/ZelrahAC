package dev.zelrah.anticheat.punishment;

public record PunishmentPlan(int setbackConfidence, double kickRisk, String kickMessage,
                             double commandRisk, String command) {
    public PunishmentPlan validated() {
        return new PunishmentPlan(Math.max(0, Math.min(100, setbackConfidence)),
                Math.max(1, Math.min(100, kickRisk)), kickMessage,
                Math.max(1, Math.min(100, commandRisk)), command);
    }
}
