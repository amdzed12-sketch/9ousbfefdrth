package dev.zmepe.client.autopilot;

/** The block the autopilot wants to mine, seen from the player: how far to turn and whether it is already aimed at. */
public record Target(long key, String blockId, float yawDelta, float pitchDelta, boolean onTarget) {
}
