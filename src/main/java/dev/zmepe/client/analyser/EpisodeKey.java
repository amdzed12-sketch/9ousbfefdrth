package dev.zmepe.client.analyser;

/** What defines an episode. When this changes for long enough, a new episode starts. */
public record EpisodeKey(TargetKind kind, String targetId, String screen, String heldItem) {
	public static EpisodeKey of(Context c) {
		return new EpisodeKey(c.kind(), c.targetId(), c.screen(), c.heldItem());
	}
}
