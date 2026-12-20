package dev.zmepe.client.util;

/** The slowly changing "RGB" HUD colour. */
public final class RainbowColor {
	public static final double SECONDS_PER_LOOP = 6.0;

	private RainbowColor() {
	}

	/** A bright colour (0xRRGGBB) that goes around the colour wheel once every {@link #SECONDS_PER_LOOP} seconds. */
	public static int at(double seconds) {
		double hue = (seconds / SECONDS_PER_LOOP % 1.0 + 1.0) % 1.0 * 360.0;
		return HsvColor.toRgb((float) hue, 0.7f, 1.0f);
	}
}
