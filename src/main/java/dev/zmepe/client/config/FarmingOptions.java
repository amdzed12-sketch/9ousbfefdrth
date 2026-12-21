package dev.zmepe.client.config;

import java.util.LinkedHashMap;
import java.util.Map;

/** Persistent shared settings used by every farming macro. */
public final class FarmingOptions {
    public boolean rewarpEnabled = true;
    public double rewarpTriggerRadius = 2.0;

    /** Legacy shared points retained for migration/fallback from early Java builds. */
    public Point rewarpStart;
    public Point rewarpEnd;

    /** V5 stores Start/End independently for each farming macro. */
    public String selectedRewarpMacro = "sds_mushroom_macro";
    public Map<String, RewarpPoints> macroRewarpPoints = new LinkedHashMap<>();

    public boolean useMousemat = false;
    public boolean useSprayonator = false;
    public boolean killNearbyPests = false;

    public int farmingLoadoutSlot = 1;
    public int pestSpawningLoadoutSlot = 1;
    public int pestKillingLoadoutSlot = 1;
    public int visitorLoadoutSlot = 1;
    public int pestSpawnSwapCooldown = 140;

    public RewarpPoints pointsFor(String macroId) {
        if (macroRewarpPoints == null) macroRewarpPoints = new LinkedHashMap<>();
        return macroRewarpPoints.computeIfAbsent(macroId, ignored -> new RewarpPoints());
    }

    public void sanitise() {
        rewarpTriggerRadius = clamp(rewarpTriggerRadius, 0.5, 5.0);
        farmingLoadoutSlot = clamp(farmingLoadoutSlot, 1, 12);
        pestSpawningLoadoutSlot = clamp(pestSpawningLoadoutSlot, 1, 12);
        pestKillingLoadoutSlot = clamp(pestKillingLoadoutSlot, 1, 12);
        visitorLoadoutSlot = clamp(visitorLoadoutSlot, 1, 12);
        pestSpawnSwapCooldown = clamp(pestSpawnSwapCooldown, 0, 300);
        if (!valid(rewarpStart)) rewarpStart = null;
        if (!valid(rewarpEnd)) rewarpEnd = null;
        if (macroRewarpPoints == null) macroRewarpPoints = new LinkedHashMap<>();
        macroRewarpPoints.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        for (RewarpPoints points : macroRewarpPoints.values()) {
            if (!valid(points.start)) points.start = null;
            if (!valid(points.end)) points.end = null;
        }
        if (!"sds_mushroom_macro".equals(selectedRewarpMacro)
                && !"vertical_crop_macro".equals(selectedRewarpMacro)) {
            selectedRewarpMacro = "sds_mushroom_macro";
        }
    }

    private static boolean valid(Point point) {
        return point != null && Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : min;
    }

    public static final class RewarpPoints {
        public Point start;
        public Point end;
    }

    public static final class Point {
        public double x;
        public double y;
        public double z;

        public Point() {}

        public Point(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }
}
