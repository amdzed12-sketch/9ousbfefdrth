package dev.zmepe.client.config;

import java.util.Map;

/** Applies first-run module defaults without overwriting the player's saved choices. */
public final class ConfigDefaults {
    private ConfigDefaults() {}

    public static void applyMissingModuleDefaults(Map<String, Boolean> modules) {
        modules.putIfAbsent("stats_hud", false);
        modules.putIfAbsent("inventory_hud", false);
        modules.putIfAbsent("music_overlay", false);
        modules.putIfAbsent("scheduler_hud", true);
    }
}
