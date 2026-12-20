package dev.zmepe.client.util;

/** Values for a line that is strongest in the middle and fades to nothing at both ends. */
public final class Fade {
	private Fade() {
	}

	/** Alpha (0 to {@code peak}) of pixel {@code index} in a line {@code width} pixels long. */
	public static int lineAlpha(int index, int width, int peak) {
		if (width <= 1) {
			return peak;
		}
		double x = (double) index / (width - 1);
		double t = 1.0 - Math.abs(2.0 * x - 1.0);
		double smooth = t * t * (3.0 - 2.0 * t);
		return (int) Math.round(peak * smooth);
	}
}
