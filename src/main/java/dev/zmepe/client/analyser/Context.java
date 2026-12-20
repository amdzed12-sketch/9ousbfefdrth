package dev.zmepe.client.analyser;

/** The situation in one tick. Strings are short registry ids or screen class names, never chat text. */
public record Context(TargetKind kind, String targetId, int distance, String heldItem, int health, String screen,
		boolean containerNearby, int gameMode) {
	static final int MAX_TEXT = 100;

	public Context {
		kind = kind == null ? TargetKind.UNKNOWN : kind;
		targetId = clip(targetId);
		heldItem = clip(heldItem);
		screen = clip(screen);
		distance = Math.max(0, Math.min(127, distance));
		health = Math.max(0, Math.min(3, health));
	}

	static String clip(String s) {
		if (s == null) {
			return "";
		}
		return s.length() <= MAX_TEXT ? s : s.substring(0, MAX_TEXT);
	}
}
