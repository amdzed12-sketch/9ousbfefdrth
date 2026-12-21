package dev.zmepe.client.config;

/** Converts old saved data to the current layout. Safe to run any number of times. */
public final class ConfigMigration {
    private static final String[] OLD_STATS = {"fps", "ping", "tps"};
    private static final String STATS = "stats_hud";

    private ConfigMigration() {
    }

    /** Converts every old layout to the current one without downgrading newer config files. */
    public static void apply(ZmepeConfig config) {
        stats(config);
        if (config.version < ZmepeConfig.CURRENT_VERSION) {
            if (config.version < 4) {
                config.farming.rewarpEnabled = true;
            }
            config.version = ZmepeConfig.CURRENT_VERSION;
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
