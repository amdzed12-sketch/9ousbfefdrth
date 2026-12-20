package dev.zmepe.client.analyser;

/** Something that happened at a moment in time. {@code a} is a short text, {@code b} and {@code c} are numbers. */
public record GameEvent(Type type, int tick, String a, int b, int c) {
	public enum Type {
		SCREEN_CLICK, BLOCK_BREAK, USE_BLOCK, DAMAGE, DEATH
	}

	public GameEvent {
		a = Context.clip(a);
	}
}
