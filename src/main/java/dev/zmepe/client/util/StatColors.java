package dev.zmepe.client.util;

/**
 * Colours for the ping and TPS readouts, as 0xRRGGBB.
 *
 * <p>The thresholds and colours are adapted from V5 (https://github.com/V5-Client/V5, GPL-3.0),
 * file utils/player/ServerInfo.js. See NOTICE.md.
 */
public final class StatColors {
	private StatColors() {
	}

	public static int pingRgb(int pingMillis) {
		if (pingMillis < 50) {
			return 0x55FF55;
		}
		if (pingMillis < 100) {
			return 0x00AA00;
		}
		if (pingMillis < 149) {
			return 0xFFFF55;
		}
		if (pingMillis < 249) {
			return 0xFFAA00;
		}
		return 0xFF5555;
	}

	public static int tpsRgb(double tps) {
		if (tps > 19.8) {
			return 0x00AA00;
		}
		if (tps > 19) {
			return 0x55FF55;
		}
		if (tps > 17.5) {
			return 0xFFAA00;
		}
		if (tps > 12) {
			return 0xFF5555;
		}
		return 0xAA0000;
	}
}
