package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class AutoClickerC extends AbstractCheck {
    public AutoClickerC() {
        super("AutoClicker", "C", CheckCategory.COMBAT,
                "Repeating multi-interval click pattern");
    }

    @Override
    protected CheckResult evaluate(PacketFrame frame, CheckContext context) {
        if (!CheckUtil.combat(frame) || context.combat().intervalSamples() < 48
                || context.combat().cps() < 7.0 || context.combat().cps() > 20.0
                || !CheckUtil.stableCombatNetwork(context, 85.0, 0.08)) return pass();
        boolean periodic = context.combat().intervalPatternScore() > 0.88
                && context.combat().intervalEntropy() < 0.48
                && context.combat().intervalStdDev() > 1.5
                && context.combat().intervalStdDev() < 28.0;
        return periodic ? fail(0.40, 60,
                CheckUtil.values("pattern", context.combat().intervalPatternScore(),
                        "entropy", context.combat().intervalEntropy())) : pass();
    }
}
