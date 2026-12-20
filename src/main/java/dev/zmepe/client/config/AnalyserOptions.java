package dev.zmepe.client.config;

/** Options of the player_analyser module, saved in config/zmepeclient.json. Getters clamp to the allowed range. */
public final class AnalyserOptions {
	public int maxProfileMb = 50;
	public boolean recordScreenClicks = true;
	public int autosaveSeconds = 60;


	public long maxProfileBytes() {
		return clamp(maxProfileMb, 5, 500) * 1024L * 1024L;
	}

	public int autosaveSecondsClamped() {
		return clamp(autosaveSeconds, 10, 600);
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
