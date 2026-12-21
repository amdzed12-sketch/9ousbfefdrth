package dev.zmepe.client.farming;

import dev.zmepe.client.config.FarmingOptions;
import dev.zmepe.client.config.ZmepeConfig;

/** Shared farming settings, rewarp points, and persistence. */
public final class FarmingServices {
    private static FarmingDelays delays;
    private static FarmingOptions options;
    private static Runnable save = () -> {};

    private FarmingServices() {}

    public static void initialise(ZmepeConfig config, Runnable saveAction) {
        delays = new FarmingDelays(() -> config.farmingDelays);
        options = config.farming;
        save = saveAction == null ? () -> {} : saveAction;
        options.sanitise();
    }

    public static FarmingDelays delays() {
        if (delays == null) throw new IllegalStateException("FarmingServices has not been initialised");
        return delays;
    }

    public static FarmingOptions options() {
        if (options == null) throw new IllegalStateException("FarmingServices has not been initialised");
        return options;
    }

    public static void save() {
        save.run();
    }
}
