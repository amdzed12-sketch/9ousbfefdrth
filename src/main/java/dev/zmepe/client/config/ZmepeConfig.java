package dev.zmepe.client.config;

import java.util.LinkedHashMap;
import java.util.Map;

/** Data saved in config/zmepeclient.json. Module options will be added per module as they are specified. */
public final class ZmepeConfig {
	public static final int CURRENT_VERSION = 1;

	public int version = CURRENT_VERSION;

	/** Module id to enabled. A missing id means off. */
	public Map<String, Boolean> modules = new LinkedHashMap<>();

	/** Options of the player_analyser module. */
	public AnalyserOptions analyser = new AnalyserOptions();

	/** Options of the Dirt Mine module. */
	public DirtMineOptions dirtMine = new DirtMineOptions();

	/** Old autopilot options, read once and converted. Null in new files. */
	public AutopilotOptions autopilot;

	/** Look of the in-game HUD. */
	public HudStyleOptions hudStyle = new HudStyleOptions();

	/** HUD element id to size in percent (50 to 300). A missing id means 100. */
	public Map<String, Integer> hudScale = new LinkedHashMap<>();

	/** HUD element id to {x, y} in GUI-scaled pixels. A missing id means the element's default position. */
	public Map<String, int[]> hud = new LinkedHashMap<>();
}
