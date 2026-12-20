package dev.zmepe.client.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StatColorsTest {
	@Test
	void pingBands() {
		assertEquals(0x55FF55, StatColors.pingRgb(10));
		assertEquals(0x00AA00, StatColors.pingRgb(50));
		assertEquals(0xFFFF55, StatColors.pingRgb(100));
		assertEquals(0xFFAA00, StatColors.pingRgb(149));
		assertEquals(0xFF5555, StatColors.pingRgb(250));
	}

	@Test
	void tpsBands() {
		assertEquals(0x00AA00, StatColors.tpsRgb(20.0));
		assertEquals(0x55FF55, StatColors.tpsRgb(19.5));
		assertEquals(0xFFAA00, StatColors.tpsRgb(18.0));
		assertEquals(0xFF5555, StatColors.tpsRgb(15.0));
		assertEquals(0xAA0000, StatColors.tpsRgb(5.0));
	}
}
