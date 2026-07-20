package dev.zelrah.anticheat.world;

import dev.zelrah.anticheat.packet.Vec3;

public record BoundingBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
    public static BoundingBox player(Vec3 feet, double expansion) {
        return new BoundingBox(feet.x() - 0.3 - expansion, feet.y() - expansion, feet.z() - 0.3 - expansion,
                feet.x() + 0.3 + expansion, feet.y() + 1.8 + expansion, feet.z() + 0.3 + expansion);
    }

    public BoundingBox expand(double amount) {
        return new BoundingBox(minX - amount, minY - amount, minZ - amount,
                maxX + amount, maxY + amount, maxZ + amount);
    }
}
