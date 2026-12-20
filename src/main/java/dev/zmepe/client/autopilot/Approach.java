package dev.zmepe.client.autopilot;

/** Dirt the player can see but not yet reach: how far to turn toward it and how far away it is (in blocks). */
public record Approach(long key, float yawDelta, float pitchDelta, float distance) {
}
