package dev.zmepe.client.visuals;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ZmepeModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.Entity;

/**
 * Client-side Pest ESP. V5 identifies Garden pests by their Silverfish/Bat entity names.
 * This port marks loaded pest entities with the vanilla glowing outline and restores
 * their previous outline state when disabled.
 */
public final class PestEsp extends ZmepeModule {
    private final Map<UUID, TrackedPest> tracked = new LinkedHashMap<>();

    public PestEsp() {
        super("pest_esp", ModuleCategory.VISUALS, "Pest ESP",
                "Highlights loaded Garden pests (Silverfish and Bats) with an outline.");
    }

    @Override
    protected void onEnable() {
        tracked.clear();
    }

    @Override
    protected void onDisable() {
        tracked.values().forEach(TrackedPest::restore);
        tracked.clear();
    }

    public void tick(Minecraft mc) {
        if (!isEnabled() || mc.player == null || mc.level == null || !isInGarden(mc)) {
            if (!isEnabled()) tracked.values().forEach(TrackedPest::restore);
            tracked.clear();
            return;
        }

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!entity.isAlive() || !isPest(entity)) continue;
            UUID id = entity.getUUID();
            TrackedPest pest = tracked.get(id);
            if (pest == null || pest.entity != entity) {
                pest = new TrackedPest(entity, entity.isCurrentlyGlowing());
                tracked.put(id, pest);
            }
            entity.setGlowingTag(true);
            pest.lastSeenTick = mc.level.getGameTime();
        }

        long now = mc.level.getGameTime();
        tracked.entrySet().removeIf(entry -> {
            TrackedPest pest = entry.getValue();
            if (!pest.entity.isAlive() || now - pest.lastSeenTick > 40) {
                pest.restore();
                return true;
            }
            return false;
        });
    }

    private static boolean isPest(Entity entity) {
        String name = entity.getName().getString();
        return name.contains("Silverfish") || name.contains("Bat");
    }

    private static boolean isInGarden(Minecraft mc) {
        var connection = mc.getConnection();
        if (connection == null) return false;
        for (PlayerInfo info : connection.getOnlinePlayers()) {
            String line = info.getTabListDisplayName() == null
                    ? info.getProfile().name()
                    : info.getTabListDisplayName().getString();
            int marker = line.indexOf("Area:");
            if (marker >= 0) return line.substring(marker + "Area:".length()).trim().equals("Garden");
        }
        return false;
    }

    private static final class TrackedPest {
        private final Entity entity;
        private final boolean wasGlowing;
        private long lastSeenTick;

        private TrackedPest(Entity entity, boolean wasGlowing) {
            this.entity = entity;
            this.wasGlowing = wasGlowing;
        }

        private void restore() {
            entity.setGlowingTag(wasGlowing);
        }
    }
}
