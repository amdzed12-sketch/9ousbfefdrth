package dev.zmepe.client.farming;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.zmepe.client.config.FarmingDelayOptions;

class FarmingDelaysTest {
	@Test
	void samplesWithinConfiguredInclusiveRange() {
		FarmingDelayOptions options = new FarmingDelayOptions();
		options.rewarp.low = 500;
		options.rewarp.high = 750;
		FarmingDelays delays = new FarmingDelays(() -> options);

		for (int i = 0; i < 500; i++) {
			int delay = delays.randomMillis(FarmingDelays.Action.REWARP);
			assertTrue(delay >= 500 && delay <= 750);
		}
	}

	@Test
	void roundsMillisecondsUpToClientTicks() {
		FarmingDelayOptions options = new FarmingDelayOptions();
		options.postSwap.low = 151;
		options.postSwap.high = 151;
		FarmingDelays delays = new FarmingDelays(() -> options);

		assertTrue(delays.randomTicks(FarmingDelays.Action.POST_SWAP) == 4);
	}
}
