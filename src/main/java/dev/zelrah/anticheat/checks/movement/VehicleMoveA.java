package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class VehicleMoveA extends AbstractCheck {
    public VehicleMoveA() { super("VehicleMove", "A", CheckCategory.MOVEMENT, "Abusive vehicle displacement"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (frame.kind() != PacketKind.VEHICLE_MOVE || c.session().recentlyTeleported(2000)) return pass();
        return c.movement().horizontal() > 2.8 || Math.abs(c.movement().vertical()) > 1.5
                ? fail(1.2, 88, CheckUtil.values("horizontal", c.movement().horizontal(), "vertical", c.movement().vertical())) : pass();
    }
}
