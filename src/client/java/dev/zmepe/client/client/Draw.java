package dev.zmepe.client.client;

import dev.zmepe.client.util.Fade;
import dev.zmepe.client.util.Rounded;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small drawing helpers built only from filled rectangles. */
final class Draw {
	private Draw() {
	}

	/** A filled box with rounded corners. */
	static void roundedFill(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int argb) {
		int runStart = 0;
		int runInset = Rounded.rowInset(0, h, radius);
		for (int row = 1; row <= h; row++) {
			int inset = row < h ? Rounded.rowInset(row, h, radius) : -1;
			if (inset != runInset) {
				g.fill(x + runInset, y + runStart, x + w - runInset, y + row, argb);
				runStart = row;
				runInset = inset;
			}
		}
	}

	/** A 1 pixel line, brightest in the middle and fading to nothing at both ends. */
	static void fadingLine(GuiGraphicsExtractor g, int x, int y, int width, int rgb, int peakAlpha) {
		for (int i = 0; i < width; i++) {
			int alpha = Fade.lineAlpha(i, width, peakAlpha);
			if (alpha > 0) {
				g.fill(x + i, y, x + i + 1, y + 1, (alpha << 24) | rgb);
			}
		}
	}
}
