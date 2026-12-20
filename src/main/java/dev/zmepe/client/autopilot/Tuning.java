package dev.zmepe.client.autopilot;

/** The numbers the planner actually uses: built-in defaults blended with what was learned from the owner. */
public record Tuning(float turnYaw, float turnPitch, int reactionTicks, float walkRate, float sprintRate,
		float jumpRate, int bestSlot) {
	public static final Tuning DEFAULTS = new Tuning(4.0f, 3.0f, 6, 0.9f, 0.3f, 0.03f, -1);
}
