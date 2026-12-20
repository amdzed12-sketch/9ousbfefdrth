package dev.zmepe.client.autopilot;

/** What to do this tick: which controls to hold, how far to turn, which hotbar slot, or why to stop. */
public record Action(int controls, float yawStep, float pitchStep, int hotbarSlot, String stopReason) {
	public static Action stop(String reason) {
		return new Action(0, 0f, 0f, -1, reason);
	}

	/** Do nothing this tick (no keys, no turning), and do not stop. */
	public static Action idle() {
		return new Action(0, 0f, 0f, -1, null);
	}

	public boolean isStop() {
		return stopReason != null;
	}
}
