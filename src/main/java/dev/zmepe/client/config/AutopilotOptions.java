package dev.zmepe.client.config;

/** Old autopilot options. Only read from old config files and converted to {@link DirtMineOptions} on load. */
public final class AutopilotOptions {
	/** Which labelled recordings to play. Empty means none chosen. */
	public String task = "";
	public double reach = 4.0;
	public int stopHealthPercent = 50;
	public int maxMinutes = 0;

	public double reachClamped() {
		return Math.max(2.0, Math.min(4.5, Double.isNaN(reach) ? 4.0 : reach));
	}

	public int stopHealthPercentClamped() {
		return Math.max(10, Math.min(90, stopHealthPercent));
	}

	/** Ticks (20 per second) of the run-time limit, or 0 for no limit. */
	public int maxTicks() {
		int minutes = Math.max(0, Math.min(600, maxMinutes));
		return minutes * 60 * 20;
	}
}
