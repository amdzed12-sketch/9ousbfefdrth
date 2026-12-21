package dev.zmepe.client.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;

/** Loads and saves config atomically. */
public final class ConfigStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path path;
    private final Logger logger;

    public ConfigStore(Path path, Logger logger) {
        this.path = path;
        this.logger = logger;
    }

    public ZmepeConfig load() {
        if (!Files.exists(path)) return new ZmepeConfig();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            ZmepeConfig config = GSON.fromJson(reader, ZmepeConfig.class);
            if (config == null) throw new IOException("empty config file");
            if (config.farmingDelays == null) config.farmingDelays = new FarmingDelayOptions();
            config.farmingDelays.sanitise();
            if (config.farming == null) config.farming = new FarmingOptions();
            config.farming.sanitise();
            if (config.modules == null) config.modules = new LinkedHashMap<>();
            if (config.hudScale == null) config.hudScale = new LinkedHashMap<>();
            if (config.hudStyle == null) config.hudStyle = new HudStyleOptions();
            if (config.hud == null) config.hud = new LinkedHashMap<>();
            ConfigMigration.apply(config);
            if (config.version > ZmepeConfig.CURRENT_VERSION) {
                logger.warn("Config version {} is newer than supported {}", config.version, ZmepeConfig.CURRENT_VERSION);
            }
            return config;
        } catch (Exception e) {
            logger.error("Could not read {}; using defaults and keeping a copy of the broken file", path, e);
            moveAside();
            return new ZmepeConfig();
        }
    }

    public boolean save(ZmepeConfig config) {
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        try {
            Files.createDirectories(path.toAbsolutePath().getParent());
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                GSON.toJson(config, writer);
            }
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            logger.error("Could not save {}", path, e);
            return false;
        }
    }

    private void moveAside() {
        try {
            Files.move(path, path.resolveSibling(path.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            logger.error("Could not move the broken config aside", e);
        }
    }
}
