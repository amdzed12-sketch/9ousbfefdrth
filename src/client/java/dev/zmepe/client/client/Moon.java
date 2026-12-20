package dev.zmepe.client.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Draws the crescent moon logo with plain filled rows, so no texture is needed. */
final class Moon {
	private static final int[][] STARS = {{-3, -2}, {2, -4}, {5, 1}, {-1, 4}, {4, 5}};

	private Moon() {
	}

	/** A crescent that opens to the right, centred on (cx, cy) with outer radius r. */
	static void crescent(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		int bite = Math.max(2, Math.round(r * 0.75f));
		for (int dy = -r; dy <= r; dy++) {
			int half = (int) Math.round(Math.sqrt((double) r * r - (double) dy * dy));
			int left = cx - half;
			int right = Math.min(cx + half, left + bite - 1);
			g.fill(left, cy + dy, right + 1, cy + dy + 1, color);
		}
	}

	/** A few faint stars around a point; spread grows with the moon size. */
	static void stars(GuiGraphicsExtractor g, int cx, int cy, int spread, int color) {
		for (int[] s : STARS) {
			g.fill(cx + s[0] * spread, cy + s[1] * spread, cx + s[0] * spread + 1, cy + s[1] * spread + 1, color);
		}
	}
}
