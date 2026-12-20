package dev.zmepe.client.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zmepe.client.config.ConfigMigration;
import dev.zmepe.client.config.HudStyleOptions;
import dev.zmepe.client.config.ZmepeConfig;
import org.junit.jupiter.api.Test;

class HudStyleTest {
	@Test
	void roundedCornersShrinkTowardTheMiddle() {
		assertEquals(2, Rounded.rowInset(0, 20, 4));
		assertEquals(1, Rounded.rowInset(1, 20, 4));
		assertEquals(0, Rounded.rowInset(2, 20, 4));
		assertEquals(0, Rounded.rowInset(10, 20, 4));
		assertEquals(2, Rounded.rowInset(19, 20, 4), "bottom mirrors top");
		assertEquals(1, Rounded.rowInset(0, 6, 4), "small boxes clamp the radius to half their height");
		assertEquals(0, Rounded.rowInset(1, 3, 2), "the middle row of a tiny box is never cut");
		assertEquals(0, Rounded.rowInset(0, 20, 0));
	}

	@Test
	void rgbHsvRoundTrips() {
		for (int rgb : new int[] {0xEEF1FF, 0xFF0000, 0x00FF00, 0x0000FF, 0x000000, 0xFFFFFF, 0x7C84A8}) {
			float[] hsv = HsvColor.fromRgb(rgb);
			assertEquals(rgb, HsvColor.toRgb(hsv[0], hsv[1], hsv[2]), "round trip of " + Integer.toHexString(rgb));
		}
		assertEquals(0xFF0000, HsvColor.toRgb(0f, 1f, 1f));
		assertEquals(0x00FF00, HsvColor.toRgb(120f, 1f, 1f));
		assertEquals(0x0000FF, HsvColor.toRgb(240f, 1f, 1f));
	}

	@Test
	void wheelMapsPositionToHueAndSaturation() {
		assertEquals(0f, HsvColor.wheelToHs(0, 0, 40)[1], 1e-6);
		float[] right = HsvColor.wheelToHs(40, 0, 40);
		assertEquals(0f, right[0], 1e-3);
		assertEquals(1f, right[1], 1e-6);
		assertEquals(90f, HsvColor.wheelToHs(0, 20, 40)[0], 1e-3);
		assertEquals(0.5f, HsvColor.wheelToHs(0, 20, 40)[1], 1e-6);
		assertEquals(null, HsvColor.wheelToHs(41, 0, 40));
		double[] back = HsvColor.hsToWheel(90f, 0.5f, 40);
		assertEquals(0.0, back[0], 1e-6);
		assertEquals(20.0, back[1], 1e-6);
	}

	@Test
	void lineFadesFromTheMiddleToBothEnds() {
		assertEquals(0, Fade.lineAlpha(0, 100, 200));
		assertEquals(0, Fade.lineAlpha(99, 100, 200));
		assertTrue(Fade.lineAlpha(50, 100, 200) >= 198);
		assertEquals(Fade.lineAlpha(10, 100, 200), Fade.lineAlpha(89, 100, 200), "symmetric");
		assertTrue(Fade.lineAlpha(10, 100, 200) < Fade.lineAlpha(30, 100, 200));
		assertEquals(200, Fade.lineAlpha(0, 1, 200));
	}

	@Test
	void styleOptionsFallBackAndClamp() {
		HudStyleOptions o = new HudStyleOptions();
		assertEquals(0xEEF1FF, o.colorRgb());
		o.color = "not a color";
		assertEquals(0xEEF1FF, o.colorRgb());
		o.setColorRgb(0x12AB34);
		assertEquals("#12AB34", o.color);
		assertEquals(0x12AB34, o.colorRgb());
		o.backgroundPercent = 500;
		assertEquals(100, o.backgroundPercentClamped());
		o.backgroundPercent = -3;
		assertEquals(0, o.backgroundPercentClamped());
		o.backgroundPercent = 15;
		assertEquals(38, o.backgroundAlpha());
	}

	@Test
	void legacyStatsModulesAreConverted() {
		ZmepeConfig c = new ZmepeConfig();
		c.modules.put("fps", false);
		c.modules.put("ping", true);
		c.modules.put("tps", false);
		c.modules.put("inventory_hud", true);
		c.hud.put("fps", new int[] {30, 40});
		c.hud.put("ping", new int[] {1, 2});
		ConfigMigration.apply(c);
		assertEquals(Boolean.TRUE, c.modules.get("stats_hud"));
		assertFalse(c.modules.containsKey("fps") || c.modules.containsKey("ping") || c.modules.containsKey("tps"));
		assertEquals(Boolean.TRUE, c.modules.get("inventory_hud"));
		assertEquals(30, c.hud.get("stats_hud")[0]);
		assertFalse(c.hud.containsKey("fps") || c.hud.containsKey("ping"));
		ConfigMigration.apply(c);
		assertEquals(Boolean.TRUE, c.modules.get("stats_hud"), "running twice changes nothing");
	}

	@Test
	void conversionKeepsAnExistingStatsPositionAndStaysOffWhenAllWereOff() {
		ZmepeConfig c = new ZmepeConfig();
		c.modules.put("fps", false);
		c.hud.put("stats_hud", new int[] {7, 8});
		c.hud.put("fps", new int[] {30, 40});
		ConfigMigration.apply(c);
		assertEquals(7, c.hud.get("stats_hud")[0]);
		assertFalse(Boolean.TRUE.equals(c.modules.get("stats_hud")));
	}

	@Test
	void scrollingChangesTheSizeInStepsWithinLimits() {
		assertEquals(110, HudScale.step(100, 1));
		assertEquals(90, HudScale.step(100, -1));
		assertEquals(300, HudScale.step(300, 1));
		assertEquals(50, HudScale.step(50, -3));
		assertEquals(100, HudScale.step(100, 0));
		assertEquals(50, HudScale.clamp(-5));
		assertEquals(150, HudScale.scaled(100, 150));
		assertEquals(1, HudScale.scaled(1, 50));
	}

	@Test
	void rainbowGoesAroundOnceEverySixSeconds() {
		assertEquals(RainbowColor.at(0.0), RainbowColor.at(6.0));
		assertEquals(RainbowColor.at(1.5), RainbowColor.at(7.5));
		assertFalse(RainbowColor.at(0.0) == RainbowColor.at(2.0));
		assertEquals(RainbowColor.at(1.0), RainbowColor.at(-5.0), "negative times wrap too");
		assertFalse(new HudStyleOptions().rgb);
	}
}
