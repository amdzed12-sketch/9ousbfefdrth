package dev.zmepe.client.farming;

import dev.zmepe.client.config.FarmingOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** Shared Start/End rewarp cycle, with V5-style per-macro saved positions. */
public final class FarmingRewarpController {
    private static final long RETRY_INTERVAL_MS = 10_000L;
    private static final int MAX_ATTEMPTS = 3;

    private final String macroId;
    private boolean active;
    private boolean failed;
    private int attempts;
    private long nextWarpAt;

    public FarmingRewarpController(String macroId) {
        this.macroId = macroId;
    }

    public void validateBeforeStart() {
        FarmingOptions options = FarmingServices.options();
        if (!options.rewarpEnabled) return;
        FarmingOptions.RewarpPoints points = points(options);
        if (!valid(points.start) || !valid(points.end)) {
            throw new IllegalStateException("Set both Rewarp Start and Rewarp End for this macro in Farming Settings first.");
        }
        if (distance(points.start, points.end) <= options.rewarpTriggerRadius * 2.0) {
            throw new IllegalStateException("This macro's Rewarp Start/End overlap. Save two separate positions.");
        }
    }

    /** Returns true while rewarping or on the tick it completes/fails. Caller releases movement while true. */
    public boolean tick(Minecraft mc, LocalPlayer player, Runnable onResume) {
        if (failed) return true;
        FarmingOptions options = FarmingServices.options();
        if (!active && !options.rewarpEnabled) return false;
        FarmingOptions.RewarpPoints points = points(options);

        if (!active && near(player, points.end, options.rewarpTriggerRadius)) {
            active = true;
            attempts = 0;
            nextWarpAt = 0L;
        }
        if (!active) return false;

        if (near(player, points.start, options.rewarpTriggerRadius)) {
            active = false;
            attempts = 0;
            nextWarpAt = 0L;
            player.sendSystemMessage(Component.literal("§b[zmepe] §aBack at this macro's Rewarp Start; farming resumed."));
            onResume.run();
            return true;
        }

        long now = System.currentTimeMillis();
        if (now < nextWarpAt) return true;
        if (attempts >= MAX_ATTEMPTS) {
            failed = true;
            player.sendSystemMessage(Component.literal("§b[zmepe] §cRewarp failed after 3 attempts. Macro paused; check this macro's saved points."));
            return true;
        }
        if (mc.getConnection() == null) return true;

        mc.getConnection().sendCommand("warp garden");
        attempts++;
        nextWarpAt = now + RETRY_INTERVAL_MS;
        player.sendSystemMessage(Component.literal("§b[zmepe] §fWarping to Garden (attempt " + attempts + "/" + MAX_ATTEMPTS + ")."));
        return true;
    }

    private FarmingOptions.RewarpPoints points(FarmingOptions options) {
        FarmingOptions.RewarpPoints configured = options.pointsFor(macroId);
        // Preserve saved points from the first Java rewarp implementation during migration.
        if (configured.start == null) configured.start = options.rewarpStart;
        if (configured.end == null) configured.end = options.rewarpEnd;
        return configured;
    }

    public boolean isFailed() {
        return failed;
    }

    public void reset() {
        active = false;
        failed = false;
        attempts = 0;
        nextWarpAt = 0L;
    }

    private static boolean near(LocalPlayer player, FarmingOptions.Point point, double radius) {
        if (!valid(point)) return false;
        double dx = player.getX() - point.x;
        double dy = player.getY() - point.y;
        double dz = player.getZ() - point.z;
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    private static boolean valid(FarmingOptions.Point point) {
        return point != null && Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z);
    }

    private static double distance(FarmingOptions.Point a, FarmingOptions.Point b) {
        return Math.sqrt(Math.pow(a.x - b.x, 2) + Math.pow(a.y - b.y, 2) + Math.pow(a.z - b.z, 2));
    }
}
