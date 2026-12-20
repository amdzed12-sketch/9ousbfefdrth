package dev.zmepe.client.farming;

import dev.zmepe.client.config.ZmepeConfig;

/** Shared farming services wired to the live client configuration. */
public final class FarmingServices {
	private static FarmingDelays delays;

	private FarmingServices() {}

	public static void initialise(ZmepeConfig config) {
		delays = new FarmingDelays(() -> config.farmingDelays);
	}

	public static FarmingDelays delays() {
		if (delays == null) {
			throw new IllegalStateException("FarmingServices has not been initialised");
		}
		return delays;
	}
}
