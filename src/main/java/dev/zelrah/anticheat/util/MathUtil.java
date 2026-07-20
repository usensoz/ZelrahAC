package dev.zelrah.anticheat.util;

public final class MathUtil {
    private MathUtil() {
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0F;
        if (wrapped >= 180.0F) wrapped -= 360.0F;
        if (wrapped < -180.0F) wrapped += 360.0F;
        return wrapped;
    }

    public static double hypot(double x, double z) {
        return Math.sqrt(x * x + z * z);
    }

    public static double gcd(double a, double b) {
        a = Math.abs(a);
        b = Math.abs(b);
        if (a < 1.0E-7) return b;
        if (b < 1.0E-7) return a;
        for (int i = 0; i < 20 && b > 1.0E-7; i++) {
            double remainder = a % b;
            a = b;
            b = remainder;
        }
        return a;
    }

    public static double mean(double[] values, int length) {
        if (length == 0) return 0.0;
        double sum = 0.0;
        for (int i = 0; i < length; i++) sum += values[i];
        return sum / length;
    }

    public static double variance(double[] values, int length, double mean) {
        if (length < 2) return 0.0;
        double sum = 0.0;
        for (int i = 0; i < length; i++) {
            double delta = values[i] - mean;
            sum += delta * delta;
        }
        return sum / (length - 1);
    }

    public static double kurtosis(double[] values, int length, double mean, double variance) {
        if (length < 4 || variance < 1.0E-9) return 0.0;
        double fourth = 0.0;
        for (int i = 0; i < length; i++) {
            double delta = values[i] - mean;
            fourth += delta * delta * delta * delta;
        }
        return fourth / (length * variance * variance) - 3.0;
    }
}
