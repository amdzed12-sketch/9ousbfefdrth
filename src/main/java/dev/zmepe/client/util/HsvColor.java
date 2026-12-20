package dev.zmepe.client.util;

/** Colour maths for the colour wheel. Colours are 0xRRGGBB; hue is in degrees, saturation and value 0 to 1. */
public final class HsvColor {
	private HsvColor() {
	}

	public static int toRgb(float hue, float sat, float val) {
		float h = ((hue % 360f) + 360f) % 360f / 60f;
		float s = Math.max(0f, Math.min(1f, sat));
		float v = Math.max(0f, Math.min(1f, val));
		int i = (int) Math.floor(h);
		float f = h - i;
		float p = v * (1f - s);
		float q = v * (1f - s * f);
		float t = v * (1f - s * (1f - f));
		float r;
		float g;
		float b;
		switch (i % 6) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return (Math.round(r * 255f) << 16) | (Math.round(g * 255f) << 8) | Math.round(b * 255f);
	}

	/** Returns {hue, saturation, value}. */
	public static float[] fromRgb(int rgb) {
		float r = ((rgb >> 16) & 0xFF) / 255f;
		float g = ((rgb >> 8) & 0xFF) / 255f;
		float b = (rgb & 0xFF) / 255f;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float d = max - min;
		float h;
		if (d == 0f) {
			h = 0f;
		} else if (max == r) {
			h = 60f * (((g - b) / d) % 6f);
		} else if (max == g) {
			h = 60f * ((b - r) / d + 2f);
		} else {
			h = 60f * ((r - g) / d + 4f);
		}
		if (h < 0f) {
			h += 360f;
		}
		return new float[] {h, max == 0f ? 0f : d / max, max};
	}

	/** A point on the wheel (offset from the centre, y down) to {hue, saturation}, or null outside the wheel. */
	public static float[] wheelToHs(double dx, double dy, double radius) {
		double dist = Math.sqrt(dx * dx + dy * dy);
		if (dist > radius || radius <= 0) {
			return null;
		}
		double angle = Math.toDegrees(Math.atan2(dy, dx));
		if (angle < 0) {
			angle += 360.0;
		}
		return new float[] {(float) angle, (float) (dist / radius)};
	}

	/** The wheel position {dx, dy} of a hue and saturation. */
	public static double[] hsToWheel(float hue, float sat, double radius) {
		double angle = Math.toRadians(hue);
		return new double[] {Math.cos(angle) * sat * radius, Math.sin(angle) * sat * radius};
	}
}
