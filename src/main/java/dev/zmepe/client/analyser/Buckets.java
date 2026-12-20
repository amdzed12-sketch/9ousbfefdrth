package dev.zmepe.client.analyser;

/** Turns exact numbers into small buckets, so profiles stay small and do not leak exact values. */
public final class Buckets {
	private Buckets() {
	}

	/** 0 (dead or nearly) to 3 (full health). */
	public static int health(float health, float max) {
		if (!(max > 0f) || !(health > 0f)) {
			return 0;
		}
		return Math.min(3, (int) (health / max * 4f));
	}

	/** Distance in half blocks, 0 to 127. */
	public static int distance(double blocks) {
		if (!(blocks > 0d)) {
			return 0;
		}
		return (int) Math.min(127d, blocks * 2d);
	}
}
