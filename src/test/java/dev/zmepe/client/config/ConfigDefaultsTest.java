package dev.zmepe.client.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ConfigDefaultsTest {
    @Test
    void firstRunGetsDefaults() {
        Map<String, Boolean> modules = new LinkedHashMap<>();
        ConfigDefaults.applyMissingModuleDefaults(modules);
        assertEquals(Boolean.FALSE, modules.get("stats_hud"));
        assertEquals(Boolean.FALSE, modules.get("inventory_hud"));
        assertEquals(Boolean.FALSE, modules.get("music_overlay"));
        assertEquals(Boolean.TRUE, modules.get("scheduler_hud"));
    }

    @Test
    void savedChoicesAreNeverOverwritten() {
        Map<String, Boolean> modules = new LinkedHashMap<>();
        modules.put("stats_hud", true);
        modules.put("inventory_hud", true);
        modules.put("music_overlay", true);
        modules.put("scheduler_hud", false);
        ConfigDefaults.applyMissingModuleDefaults(modules);
        assertEquals(Boolean.TRUE, modules.get("stats_hud"));
        assertEquals(Boolean.TRUE, modules.get("inventory_hud"));
        assertEquals(Boolean.TRUE, modules.get("music_overlay"));
        assertEquals(Boolean.FALSE, modules.get("scheduler_hud"));
    }

    @Test
    void defaultsOnlyFillMissingEntries() {
        Map<String, Boolean> modules = new LinkedHashMap<>();
        modules.put("stats_hud", true);
        ConfigDefaults.applyMissingModuleDefaults(modules);
        assertEquals(Boolean.TRUE, modules.get("stats_hud"));
        assertEquals(Boolean.FALSE, modules.get("inventory_hud"));
        assertEquals(Boolean.FALSE, modules.get("music_overlay"));
        assertEquals(Boolean.TRUE, modules.get("scheduler_hud"));
    }
}
