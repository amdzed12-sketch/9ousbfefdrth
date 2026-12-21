package dev.zmepe.client.config;

import java.util.LinkedHashMap;
import java.util.Map;

/** Data saved in config/zmepeclient.json. */
public final class ZmepeConfig {
    public static final int CURRENT_VERSION = 3;

    public int version = CURRENT_VERSION;
    /** Module id to enabled. A missing id means off. */
    public Map<String, Boolean> modules = new LinkedHashMap<>();
    /** Randomized delay ranges used by farming helpers. */
    public FarmingDelayOptions farmingDelays = new FarmingDelayOptions();
    /** Shared farming options and saved rewarp coordinates. */
    public FarmingOptions farming = new FarmingOptions();
    /** Look of the in-game HUD. */
    public HudStyleOptions hudStyle = new HudStyleOptions();
    /** HUD element id to size in percent (50 to 300). */
    public Map<String, Integer> hudScale = new LinkedHashMap<>();
    /** HUD element id to {x, y} in GUI-scaled pixels. */
    public Map<String, int[]> hud = new LinkedHashMap<>();
}
