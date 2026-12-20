package dev.zmepe.client.util;

/** Size of a HUD element, in whole percent. */
public final class HudScale {
	public static final int MIN = 50;
	public static final int MAX = 300;
	public static final int DEFAULT = 100;
	public static final int STEP = 10;

	private HudScale() {
	}

	public static int clamp(int percent) {
		return Math.max(MIN, Math.min(MAX, percent));
	}

	/** One scroll notch: {@code direction} above 0 makes it bigger, below 0 smaller. */
	public static int step(int percent, int direction) {
		if (direction == 0) {
			return clamp(percent);
		}
		return clamp(clamp(percent) + (direction > 0 ? STEP : -STEP));
	}

	public static int scaled(int size, int percent) {
		return Math.max(1, Math.round(size * clamp(percent) / 100f));
	}
}
