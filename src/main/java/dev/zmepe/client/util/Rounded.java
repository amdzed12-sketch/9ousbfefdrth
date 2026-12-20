package dev.zmepe.client.util;

/** Shape of rounded corners for boxes drawn from filled rectangles. */
public final class Rounded {
	private Rounded() {
	}

	/**
	 * How many pixels to cut from the left and right of {@code row} (0 is the top row) of a box that is
	 * {@code height} rows tall. A pixel is kept when its centre lies inside the corner circle.
	 */
	public static int rowInset(int row, int height, int radius) {
		int r = Math.max(0, Math.min(radius, height / 2));
		int d = Math.min(row, height - 1 - row);
		if (r == 0 || d >= r) {
			return 0;
		}
		double dy = d + 0.5 - r;
		double reach = Math.sqrt(Math.max(0.0, (double) r * r - dy * dy));
		return (int) Math.max(0, Math.ceil(r - reach - 0.5));
	}
}
