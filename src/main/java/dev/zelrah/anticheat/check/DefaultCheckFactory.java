package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.checks.combat.*;
import dev.zelrah.anticheat.checks.movement.*;
import dev.zelrah.anticheat.checks.player.*;
import dev.zelrah.anticheat.config.CheckSettingsRepository;

import java.util.ArrayList;
import java.util.List;

public final class DefaultCheckFactory implements CheckFactory {
    private final CheckSettingsRepository settings;

    public DefaultCheckFactory(CheckSettingsRepository settings) {
        this.settings = settings;
    }

    @Override
    public List<Check> createChecks() {
        List<Check> checks = new ArrayList<>(56);
        checks.add(new SpeedA()); checks.add(new SpeedB());
        checks.add(new FlyA()); checks.add(new FlyB());
        checks.add(new AirJumpA()); checks.add(new NoFallA()); checks.add(new JesusA());
        checks.add(new StepA()); checks.add(new SpiderA()); checks.add(new PhaseA()); checks.add(new GlideA());
        checks.add(new FastClimbA()); checks.add(new StrafeA()); checks.add(new InvalidMoveA());
        checks.add(new GroundSpoofA()); checks.add(new VehicleMoveA()); checks.add(new ElytraA());

        checks.add(new KillAuraA()); checks.add(new KillAuraB());
        checks.add(new AimAssistA()); checks.add(new AimAssistB()); checks.add(new AimbotA());
        checks.add(new ReachA()); checks.add(new ReachB()); checks.add(new HitBoxA()); checks.add(new CriticalsA());
        checks.add(new AutoClickerA()); checks.add(new AutoClickerB()); checks.add(new AutoClickerC());
        checks.add(new MultiAuraA()); checks.add(new BackTrackA());
        checks.add(new NoSwingA()); checks.add(new KeepSprintA()); checks.add(new VelocityA());
        checks.add(new AntiKnockbackA()); checks.add(new FastBowA());

        checks.add(new BadPacketsA()); checks.add(new TimerA()); checks.add(new BlinkA()); checks.add(new PingSpoofA());
        checks.add(new InventoryMoveA()); checks.add(new FastUseA()); checks.add(new FastPlaceA());
        checks.add(new FastBreakA()); checks.add(new ScaffoldA()); checks.add(new TowerA());
        checks.add(new NoSlowA()); checks.add(new RegenA()); checks.add(new ImpossibleActionsA());

        for (int i = 0; i < checks.size(); i++) {
            Check check = checks.get(i);
            check.settings(settings.get(check.info().key()));
        }
        return List.copyOf(checks);
    }
}
