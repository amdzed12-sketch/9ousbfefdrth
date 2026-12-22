package dev.zmepe.client.visuals;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ZmepeModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** V5-style Garden Pest ESP: loaded outlines plus 15-second UUID/position memory and HUD tracers. */
public final class PestEsp extends ZmepeModule {
    private static final long MEMORY_MS = 15_000L;
    private static final int MAX_TRACERS = 24;
    private final Map<UUID, TrackedPest> tracked = new LinkedHashMap<>();

    public PestEsp() {
        super("pest_esp", ModuleCategory.VISUALS, "Pest ESP",
                "Remembers Garden pest locations and draws red tracers; loaded pests receive an outline.");
    }

    @Override
    protected void onEnable() {
        tracked.clear();
    }

    @Override
    protected void onDisable() {
        restoreAll();
    }

    public void tick(Minecraft mc) {
        if (!isEnabled() || mc.player == null || mc.level == null || Boolean.FALSE.equals(gardenState(mc))) {
            restoreAll();
            return;
        }

        long now = System.currentTimeMillis();
        for (Entity entity : mc.level.getEntitiesOfClass(Entity.class,
                mc.player.getBoundingBox().inflate(192.0), Entity::isAlive)) {
            if (!isPest(entity)) continue;
            UUID id = entity.getUUID();
            TrackedPest pest = tracked.get(id);
            if (pest == null) {
                pest = new TrackedPest(entity, entity.isCurrentlyGlowing());
                tracked.put(id, pest);
            } else if (pest.entity != entity) {
                pest.restore();
                pest = new TrackedPest(entity, entity.isCurrentlyGlowing());
                tracked.put(id, pest);
            }
            pest.x = entity.getX();
            pest.y = entity.getY() + entity.getBbHeight() * 0.5;
            pest.z = entity.getZ();
            pest.entity = entity;
            pest.lastSeenAt = now;
            entity.setGlowingTag(true);
        }

        tracked.entrySet().removeIf(entry -> {
            TrackedPest pest = entry.getValue();
            boolean dead = pest.entity instanceof LivingEntity living && living.getHealth() <= 0.0f;
            if (dead || now - pest.lastSeenAt > MEMORY_MS) {
                pest.restore();
                return true;
            }
            return false;
        });
    }

    /** Draws remembered pest tracers in the HUD, including positions in recently unloaded chunks. */
    public void renderHud(GuiGraphicsExtractor graphics, int screenWidth, int screenHeight) {
        if (!isEnabled() || tracked.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        var eye = mc.player.getEyePosition();
        double yaw = Math.toRadians(mc.player.getYRot());
        double pitch = Math.toRadians(mc.player.getXRot());
        double sinYaw = Math.sin(yaw);
        double cosYaw = Math.cos(yaw);
        double sinPitch = Math.sin(pitch);
        double cosPitch = Math.cos(pitch);
        double focal = screenHeight / (2.0 * Math.tan(Math.toRadians(70.0 / 2.0)));
        double originX = screenWidth / 2.0;
        double originY = screenHeight - 2.0;

        int rendered = 0;
        long now = System.currentTimeMillis();
        for (TrackedPest pest : tracked.values()) {
            if (rendered >= MAX_TRACERS) break;
            if (now - pest.lastSeenAt > MEMORY_MS) continue;
            rendered++;
            double dx = pest.x - eye.x;
            double dy = pest.y - eye.y;
            double dz = pest.z - eye.z;

            double right = dx * cosYaw + dz * sinYaw;
            double up = dx * sinYaw * sinPitch + dy * cosPitch + dz * cosYaw * sinPitch;
            double forward = -dx * sinYaw * cosPitch - dy * sinPitch + dz * cosYaw * cosPitch;
            if (forward <= 0.1) continue;

            double targetX = originX + right / forward * focal;
            double targetY = originY - up / forward * focal;
            if (!Double.isFinite(targetX) || !Double.isFinite(targetY)) continue;
            targetX = Math.max(2, Math.min(screenWidth - 2, targetX));
            targetY = Math.max(2, Math.min(screenHeight - 2, targetY));
            drawLine(graphics, originX, originY, targetX, targetY, 0xFFFF3030);
            graphics.fill((int) targetX - 3, (int) targetY - 3, (int) targetX + 3, (int) targetY + 3, 0xFFFF3030);
        }
    }

    private static void drawLine(GuiGraphicsExtractor graphics, double x0, double y0, double x1, double y1, int color) {
        int steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) / 3.0));
        steps = Math.min(steps, 250);
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            int x = (int) Math.round(x0 + (x1 - x0) * t);
            int y = (int) Math.round(y0 + (y1 - y0) * t);
            graphics.fill(x, y, x + 2, y + 2, color);
        }
    }

    private void restoreAll() {
        tracked.values().forEach(TrackedPest::restore);
        tracked.clear();
    }

    private static boolean isPest(Entity entity) {
        String name = entity.getName().getString();
        return name.contains("Silverfish") || name.contains("Bat");
    }

    /** null means no Area line is available yet; don't erase tracked pests in that case. */
    private static Boolean gardenState(Minecraft mc) {
        var connection=mc.getConnection();
        if(connection==null)return null;
        for(var info:connection.getOnlinePlayers()){
            String line=info.getTabListDisplayName()==null?info.getProfile().name():info.getTabListDisplayName().getString();
            int marker=line.indexOf("Area:");
            if (marker >= 0) {
                String area = stripFormatting(line.substring(marker + 5)).trim();
                // Hypixel tab list reports this as "The Garden", not just "Garden".
                return area.equalsIgnoreCase("Garden") || area.equalsIgnoreCase("The Garden");
            }
        }
        return null;
    }

    private static String stripFormatting(String value) {
        return value.replaceAll("§[0-9A-FK-ORa-fk-or]", "");
    }

    private static final class TrackedPest {
        private Entity entity;
        private final boolean wasGlowing;
        private double x;
        private double y;
        private double z;
        private long lastSeenAt;

        private TrackedPest(Entity entity, boolean wasGlowing) {
            this.entity = entity;
            this.wasGlowing = wasGlowing;
            this.x = entity.getX();
            this.y = entity.getY() + entity.getBbHeight() * 0.5;
            this.z = entity.getZ();
            this.lastSeenAt = System.currentTimeMillis();
        }

        private void restore() {
            entity.setGlowingTag(wasGlowing);
        }
    }
}
