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

	public void sanitise() {
		visitorDoubleClick = safe(visitorDoubleClick, 150, 350);
		visitorAutoSell = safe(visitorAutoSell, 150, 300);
		visitorNext = safe(visitorNext, 250, 750);
		visitorRetry = safe(visitorRetry, 250, 750);
		pestRestore = safe(pestRestore, 150, 250);
		sprayonatorAction = safe(sprayonatorAction, 100, 200);
		mousematAction = safe(mousematAction, 100, 200);
		bazaarAction = safe(bazaarAction, 250, 750);
		rewarp = safe(rewarp, 500, 750);
		postSwap = safe(postSwap, 150, 300);
	}

	private static DelayRange safe(DelayRange value, int defaultLow, int defaultHigh) {
		if (value == null) value = new DelayRange(defaultLow, defaultHigh);
		value.sanitise(50, 1000);
		return value;
	}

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
