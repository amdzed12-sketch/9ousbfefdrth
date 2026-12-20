package dev.zmepe.client.farming;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

import dev.zmepe.client.config.FarmingDelayOptions;
import dev.zmepe.client.config.FarmingDelayOptions.DelayRange;

/**
 * V5-compatible randomized delay service for farming actions.
 * Values are milliseconds; ticks() rounds up at 20 client ticks per second.
 */
public final class FarmingDelays {
	public enum Action {
		VISITOR_DOUBLE_CLICK,
		VISITOR_AUTO_SELL,
		VISITOR_NEXT,
		VISITOR_RETRY,
		PEST_RESTORE,
		SPRAYONATOR_ACTION,
		MOUSEMAT_ACTION,
		BAZAAR_ACTION,
		REWARP,
		POST_SWAP
	}

	private final Supplier<FarmingDelayOptions> options;

	public FarmingDelays(Supplier<FarmingDelayOptions> options) {
		this.options = Objects.requireNonNull(options, "options");
	}

	public int randomMillis(Action action) {
		DelayRange range = range(action);
		int low = Math.max(0, range.low);
		int high = Math.max(low, range.high);
		return ThreadLocalRandom.current().nextInt(low, high + 1);
	}

	public int randomTicks(Action action) {
		return (randomMillis(action) + 49) / 50;
	}

	private DelayRange range(Action action) {
		FarmingDelayOptions value = Objects.requireNonNull(options.get(), "farming delay options");
		return switch (action) {
			case VISITOR_DOUBLE_CLICK -> value.visitorDoubleClick;
			case VISITOR_AUTO_SELL -> value.visitorAutoSell;
			case VISITOR_NEXT -> value.visitorNext;
			case VISITOR_RETRY -> value.visitorRetry;
			case PEST_RESTORE -> value.pestRestore;
			case SPRAYONATOR_ACTION -> value.sprayonatorAction;
			case MOUSEMAT_ACTION -> value.mousematAction;
			case BAZAAR_ACTION -> value.bazaarAction;
			case REWARP -> value.rewarp;
			case POST_SWAP -> value.postSwap;
		};
	}
}
