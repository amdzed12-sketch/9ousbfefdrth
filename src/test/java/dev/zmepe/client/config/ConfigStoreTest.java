package dev.zmepe.client.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.helpers.NOPLogger;

class ConfigStoreTest {
    @TempDir
    Path dir;

    private ConfigStore store() {
        return new ConfigStore(dir.resolve("sub/zmepeclient.json"), NOPLogger.NOP_LOGGER);
    }

    @Test
    void missingFileGivesDefaults() {
        ZmepeConfig config = store().load();
        assertTrue(config.modules.isEmpty());
        assertTrue(config.farming.rewarpEnabled);
    }

    @Test
    void saveThenLoadRoundTripsAndLeavesNoTempFile() {
        ConfigStore store = store();
        ZmepeConfig config = new ZmepeConfig();
        config.modules.put("one", true);
        assertTrue(store.save(config));
        assertTrue(store.load().modules.get("one"));
        assertFalse(Files.exists(dir.resolve("sub/zmepeclient.json.tmp")));
    }

    @Test
    void brokenFileIsKeptAndDefaultsAreUsed() throws IOException {
        ConfigStore store = store();
        Files.createDirectories(dir.resolve("sub"));
        Files.writeString(dir.resolve("sub/zmepeclient.json"), "{ not json");
        assertTrue(store.load().modules.isEmpty());
        assertTrue(Files.exists(dir.resolve("sub/zmepeclient.json.broken")));
    }

    @Test
    void missingModulesKeyIsHandledAndOldConfigsAreMigrated() throws IOException {
        ConfigStore store = store();
        Files.createDirectories(dir.resolve("sub"));
        Files.writeString(dir.resolve("sub/zmepeclient.json"), "{\"version\":1}");
        ZmepeConfig config = store.load();
        assertNotNull(config.modules);
        assertNotNull(config.hud);
        assertEquals(ZmepeConfig.CURRENT_VERSION, config.version);
        assertTrue(config.farming.rewarpEnabled);
    }

    @Test
    void hudPositionsRoundTrip() {
        ConfigStore store = store();
        ZmepeConfig config = new ZmepeConfig();
        config.hud.put("inventory_hud", new int[] {12, 34});
        assertTrue(store.save(config));
        int[] position = store.load().hud.get("inventory_hud");
        assertEquals(12, position[0]);
        assertEquals(34, position[1]);
    }

    @Test
    void oldFpsPingTpsEntriesBecomeTheStatsBarOnLoad() {
        ConfigStore store = store();
        ZmepeConfig config = new ZmepeConfig();
        config.modules.put("ping", true);
        config.hud.put("fps", new int[] {12, 34});
        assertTrue(store.save(config));
        ZmepeConfig loaded = store.load();
        assertEquals(Boolean.TRUE, loaded.modules.get("stats_hud"));
        assertFalse(loaded.modules.containsKey("ping"));
        assertFalse(loaded.hud.containsKey("fps"));
        assertEquals(12, loaded.hud.get("stats_hud")[0]);
    }
}
