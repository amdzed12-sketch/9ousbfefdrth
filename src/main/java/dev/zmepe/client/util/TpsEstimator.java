package dev.zmepe.client.util;

import java.util.ArrayDeque;
import java.util.OptionalDouble;

/**
 * Estimates the server tick rate from the world time the client receives.
 *
 * <p>The client advances its own world time by one per tick and snaps to the server's value whenever the
 * server sends an update. So over a window, (change in world time) / (real seconds) is the server's tick rate.
 * Feed it one sample per client tick. It never reports more than 20.
 */
public final class TpsEstimator {
	private static final long CHECKPOINT_NANOS = 1_000_000_000L;
	private static final long MIN_SPAN_NANOS = 2_000_000_000L;
	private static final int MAX_CHECKPOINTS = 11;
	private static final long MAX_TICK_JUMP = 200; // a bigger change in one tick means a new world, not lag
	private static final double NORMAL_TPS = 20.0;

	private final ArrayDeque<long[]> checkpoints = new ArrayDeque<>();
	private long lastGameTime;
	private boolean hasLast;

	public void reset() {
		checkpoints.clear();
		hasLast = false;
	}

	/** Call once per client tick with the current world time and a monotonic clock in nanoseconds. */
	public void sample(long gameTime, long nowNanos) {
		if (hasLast && Math.abs(gameTime - lastGameTime) > MAX_TICK_JUMP) {
			reset();
		}
		lastGameTime = gameTime;
		hasLast = true;

		long[] newest = checkpoints.peekLast();
		if (newest == null || nowNanos - newest[1] >= CHECKPOINT_NANOS) {
			checkpoints.addLast(new long[] {gameTime, nowNanos});
			while (checkpoints.size() > MAX_CHECKPOINTS) {
				checkpoints.removeFirst();
			}
		}
	}

	/** Empty until about two seconds of samples exist. */
	public OptionalDouble tps() {
		if (checkpoints.size() < 2) {
			return OptionalDouble.empty();
		}
		long[] oldest = checkpoints.peekFirst();
		long[] newest = checkpoints.peekLast();
		long span = newest[1] - oldest[1];
		if (span < MIN_SPAN_NANOS) {
			return OptionalDouble.empty();
		}
		double tps = (newest[0] - oldest[0]) * 1_000_000_000.0 / span;
		return OptionalDouble.of(Math.max(0.0, Math.min(NORMAL_TPS, tps)));
	}
}
