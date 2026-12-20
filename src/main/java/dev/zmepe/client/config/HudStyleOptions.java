package dev.zmepe.client.config;

/** Look of the in-game HUD, saved in config/zmepeclient.json. Getters never fail on odd saved values. */
public final class HudStyleOptions {
	public static final int DEFAULT_COLOR = 0xEEF1FF;

	/** HUD colour as "#RRGGBB". */
	public String color = "#EEF1FF";
	public boolean colorNumbers = true;

	/** When on, the HUD colour slowly cycles through all colours instead of using {@link #color}. */
	public boolean rgb = false;
	public int backgroundPercent = 15;

	public int colorRgb() {
		try {
			String s = color == null ? "" : color.trim();
			if (s.startsWith("#") && s.length() == 7) {
				return Integer.parseInt(s.substring(1), 16);
			}
		} catch (NumberFormatException ignored) {
			// falls through to the default
		}
		return DEFAULT_COLOR;
	}

	public void setColorRgb(int rgb) {
		color = String.format("#%06X", rgb & 0xFFFFFF);
	}

	public int backgroundPercentClamped() {
		return Math.max(0, Math.min(100, backgroundPercent));
	}

	/** 0 to 255. */
	public int backgroundAlpha() {
		return Math.round(backgroundPercentClamped() * 255f / 100f);
	}
}
