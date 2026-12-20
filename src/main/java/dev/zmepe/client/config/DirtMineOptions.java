package dev.zmepe.client.config;

/** Options of the Dirt Mine module, saved in config/zmepeclient.json under "dirtMine". Getters clamp to the allowed range. */
public final class DirtMineOptions {
	public double reach = 4.0;
	public int stopHealthPercent = 50;
	public int maxMinutes = 0;
	public int searchRadius = 10;
	public int smoothness = 60;

	public double reachClamped() {
		return Math.max(2.0, Math.min(4.5, Double.isNaN(reach) ? 4.0 : reach));
	}

	public int stopHealthPercentClamped() {
		return Math.max(10, Math.min(90, stopHealthPercent));
	}

	/** Ticks (20 per second) of the run-time limit, or 0 for no limit. */
	public int maxTicks() {
		return Math.max(0, Math.min(600, maxMinutes)) * 60 * 20;
	}

	public int smoothnessClamped() {
		return Math.max(0, Math.min(100, smoothness));
	}

	public int searchRadiusClamped() {
		return Math.max(4, Math.min(16, searchRadius));
	}
}
