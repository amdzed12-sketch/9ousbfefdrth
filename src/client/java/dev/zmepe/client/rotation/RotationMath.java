
package dev.zmepe.client.rotation;

/**
 * Shared Minecraft rotation calculations.
 *
 * Uses Minecraft's yaw/pitch convention:
 * yaw   = horizontal direction
 * pitch = vertical direction
 *
 * This class contains no player-input or camera manipulation.
 */
public final class RotationMath {

    private RotationMath() {
    }

    public record Angles(float yaw, float pitch) {
    }

    /**
     * Calculates the yaw and pitch needed to look from one point to another.
     */
    public static Angles lookAt(
            double fromX, double fromY, double fromZ,
            double toX, double toY, double toZ) {

        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;

        double horizontal = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) Math.toDegrees(
                Math.atan2(dz, dx)) - 90.0f;

        float pitch = (float) -Math.toDegrees(
                Math.atan2(dy, horizontal));

        return new Angles(
                wrapDegrees(yaw),
                clampPitch(pitch)
        );
    }

    /**
     * Calculates the shortest yaw difference.
     */
    public static float yawDifference(float current, float target) {
        return wrapDegrees(target - current);
    }

    /**
     * Wraps an angle into [-180, 180).
     */
    public static float wrapDegrees(float degrees) {
        float result = degrees % 360.0f;

        if (result >= 180.0f) {
            result -= 360.0f;
        }

        if (result < -180.0f) {
            result += 360.0f;
        }

        return result;
    }

    /**
     * Restricts pitch to Minecraft's normal camera limits.
     */
    public static float clampPitch(float pitch) {
        return Math.max(-90.0f, Math.min(90.0f, pitch));
    }

    /**
     * Moves an angle toward a target by a maximum angular step.
     */
    public static float approachAngle(
            float current,
            float target,
            float maxStep) {

        float difference = yawDifference(current, target);
        float step = Math.max(0.0f, maxStep);

        return wrapDegrees(
                current + Math.max(-step, Math.min(step, difference))
        );
    }

    /**
     * Moves a normal numeric value toward its target.
     */
    public static float approach(
            float current,
            float target,
            float maxStep) {

        float step = Math.max(0.0f, maxStep);
        float difference = target - current;

        return current + Math.max(
                -step,
                Math.min(step, difference)
        );
    }
}
