package dev.zmepe.client.config;

/** Converts old saved data to the current layout. Safe to run any number of times. */
public final class ConfigMigration {
	private static final String[] OLD_STATS = {"fps", "ping", "tps"};
	private static final String STATS = "stats_hud";

	private ConfigMigration() {
	}

	/** Old modules that no longer exist. Their saved on/off state is dropped. */
	private static final String[] REMOVED = {"player_analyser", "autopilot"};

	/** Converts every old layout to the current one. */
	public static void apply(ZmepeConfig config) {
		stats(config);
		dirtMine(config);
	}

	/** The Autopilot became Dirt Mine: its numbers carry over, the task name is gone. */
	private static void dirtMine(ZmepeConfig config) {
		for (String id : REMOVED) {
			config.modules.remove(id);
		}
		if (config.autopilot != null) {
			if (config.dirtMine == null) {
				config.dirtMine = new DirtMineOptions();
			}
			config.dirtMine.reach = config.autopilot.reach;
			config.dirtMine.stopHealthPercent = config.autopilot.stopHealthPercent;
			config.dirtMine.maxMinutes = config.autopilot.maxMinutes;
			config.autopilot = null;
		}
	}

	/** The separate fps, ping and tps modules became one Stats bar. */
	private static void stats(ZmepeConfig config) {
		boolean anyOn = false;
		boolean found = false;
		for (String id : OLD_STATS) {
			if (config.modules.containsKey(id)) {
				found = true;
				anyOn |= Boolean.TRUE.equals(config.modules.remove(id));
			}
		}
		if (found && anyOn) {
			config.modules.put(STATS, true);
		}
		int[] fpsPosition = config.hud.get("fps");
		for (String id : OLD_STATS) {
			config.hud.remove(id);
		}
		if (fpsPosition != null && !config.hud.containsKey(STATS)) {
			config.hud.put(STATS, fpsPosition);
		}
	}
}
