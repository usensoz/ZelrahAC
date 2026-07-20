package dev.zelrah.anticheat.world;

import dev.zelrah.anticheat.packet.Vec3;

public final class RayTraceEngine {
    public double intersectDistance(Vec3 origin, Vec3 direction, BoundingBox box, double maximumDistance) {
        double length = Math.sqrt(direction.lengthSquared());
        if (length < 1.0E-9) return Double.POSITIVE_INFINITY;
        double dx = direction.x() / length;
        double dy = direction.y() / length;
        double dz = direction.z() / length;
        double tMin = 0.0;
        double tMax = maximumDistance;

        double[] result = intersectAxis(origin.x(), dx, box.minX(), box.maxX(), tMin, tMax);
        if (result == null) return Double.POSITIVE_INFINITY;
        tMin = result[0]; tMax = result[1];
        result = intersectAxis(origin.y(), dy, box.minY(), box.maxY(), tMin, tMax);
        if (result == null) return Double.POSITIVE_INFINITY;
        tMin = result[0]; tMax = result[1];
        result = intersectAxis(origin.z(), dz, box.minZ(), box.maxZ(), tMin, tMax);
        return result == null ? Double.POSITIVE_INFINITY : result[0];
    }

    private static double[] intersectAxis(double origin, double direction, double min, double max,
                                          double currentMin, double currentMax) {
        if (Math.abs(direction) < 1.0E-9) return origin >= min && origin <= max ? new double[]{currentMin, currentMax} : null;
        double first = (min - origin) / direction;
        double second = (max - origin) / direction;
        if (first > second) {
            double swap = first; first = second; second = swap;
        }
        double nextMin = Math.max(currentMin, first);
        double nextMax = Math.min(currentMax, second);
        return nextMin <= nextMax ? new double[]{nextMin, nextMax} : null;
    }

    public Vec3 lookVector(float yaw, float pitch) {
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(-pitch);
        double cosPitch = Math.cos(pitchRadians);
        return new Vec3(-Math.sin(yawRadians) * cosPitch, Math.sin(pitchRadians), Math.cos(yawRadians) * cosPitch);
    }
}
