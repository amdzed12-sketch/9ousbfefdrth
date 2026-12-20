package dev.zmepe.client.config;

/** Persisted millisecond delay ranges used by farming helpers. */
public final class FarmingDelayOptions {
	public DelayRange visitorDoubleClick = new DelayRange(150, 350);
	public DelayRange visitorAutoSell = new DelayRange(150, 300);
	public DelayRange visitorNext = new DelayRange(250, 750);
	public DelayRange visitorRetry = new DelayRange(250, 750);
	public DelayRange pestRestore = new DelayRange(150, 250);
	public DelayRange sprayonatorAction = new DelayRange(100, 200);
	public DelayRange mousematAction = new DelayRange(100, 200);
	public DelayRange bazaarAction = new DelayRange(250, 750);
	public DelayRange rewarp = new DelayRange(500, 750);
	public DelayRange postSwap = new DelayRange(150, 300);

	public static final class DelayRange {
		public int low;
		public int high;

		public DelayRange() { this(0, 0); }
		public DelayRange(int low, int high) {
			this.low = Math.max(0, low);
			this.high = Math.max(this.low, high);
		}

		public void sanitise(int minimum, int maximum) {
			low = Math.max(minimum, Math.min(maximum, low));
			high = Math.max(low, Math.min(maximum, high));
		}
	}
}
