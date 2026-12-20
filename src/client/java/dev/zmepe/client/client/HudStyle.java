package dev.zmepe.client.client;

import dev.zmepe.client.config.HudStyleOptions;
import dev.zmepe.client.util.RainbowColor;

/** The look of the in-game HUD (not the menu): colour and how faint the boxes are. */
final class HudStyle {
	private static HudStyleOptions options = new HudStyleOptions();
	private static Runnable save = () -> {
	};

	private HudStyle() {
	}

	static void init(HudStyleOptions loaded, Runnable saveConfig) {
		options = loaded;
		save = saveConfig;
	}

	/** The colour to draw with right now: the picked colour, or the moving rainbow in RGB mode. */
	static int rgb() {
		return options.rgb ? RainbowColor.at(System.nanoTime() / 1_000_000_000.0) : options.colorRgb();
	}

	/** The picked colour, ignoring RGB mode. */
	static int baseRgb() {
		return options.colorRgb();
	}

	static boolean rgbMode() {
		return options.rgb;
	}

	static void setRgbMode(boolean on) {
		options.rgb = on;
	}

	/** The HUD colour as ARGB with the given alpha (0 to 255). */
	static int color(int alpha) {
		return (alpha << 24) | rgb();
	}

	static int color() {
		return color(255);
	}

	/** Box behind a HUD element: dark and mostly see-through. */
	static int background() {
		return (options.backgroundAlpha() << 24) | 0x0C0E1A;
	}

	/** Cells inside a box, even fainter. */
	static int cellBackground() {
		return ((options.backgroundAlpha() / 2) << 24) | 0x0C0E1A;
	}

	static boolean colorNumbers() {
		return options.colorNumbers;
	}

	/** Picks a fixed colour (this also turns RGB mode off). */
	static void setRgb(int rgb) {
		options.setColorRgb(rgb);
		options.rgb = false;
	}

	static void commit() {
		save.run();
	}
}
