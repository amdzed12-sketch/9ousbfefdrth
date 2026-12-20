package dev.zmepe.client.util;

/** Counts events (such as frames) and reports how many happen per second, refreshed every window. */
public final class RateCounter {
	private final long windowNanos;
	private long windowStart;
	private int count;
	private int rate;
	private boolean started;

	public RateCounter(long windowNanos) {
		this.windowNanos = windowNanos;
	}

	public void reset() {
		started = false;
		count = 0;
		rate = 0;
	}

	/** Call once per event with a monotonic clock in nanoseconds. */
	public void event(long nowNanos) {
		if (!started) {
			started = true;
			windowStart = nowNanos;
		}
		count++;
		long elapsed = nowNanos - windowStart;
		if (elapsed >= windowNanos) {
			rate = (int) Math.round(count * 1_000_000_000.0 / elapsed);
			count = 0;
			windowStart = nowNanos;
		}
	}

	public int rate() {
		return rate;
	}
}
