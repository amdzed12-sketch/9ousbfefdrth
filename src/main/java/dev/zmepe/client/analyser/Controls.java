package dev.zmepe.client.analyser;

/** Which controls were held in one tick, as bits. Not key codes, so it does not depend on key bindings. */
public final class Controls {
	public static final int FORWARD = 1;
	public static final int BACK = 1 << 1;
	public static final int LEFT = 1 << 2;
	public static final int RIGHT = 1 << 3;
	public static final int JUMP = 1 << 4;
	public static final int SNEAK = 1 << 5;
	public static final int SPRINT = 1 << 6;
	public static final int ATTACK = 1 << 7;
	public static final int USE = 1 << 8;

	private Controls() {
	}

	public static int of(boolean forward, boolean back, boolean left, boolean right, boolean jump, boolean sneak,
			boolean sprint, boolean attack, boolean use) {
		int bits = 0;
		bits |= forward ? FORWARD : 0;
		bits |= back ? BACK : 0;
		bits |= left ? LEFT : 0;
		bits |= right ? RIGHT : 0;
		bits |= jump ? JUMP : 0;
		bits |= sneak ? SNEAK : 0;
		bits |= sprint ? SPRINT : 0;
		bits |= attack ? ATTACK : 0;
		bits |= use ? USE : 0;
		return bits;
	}
}
