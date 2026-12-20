package dev.zmepe.client.analyser;

import java.util.List;

/** A stretch of play in one situation, for example mining, or one chest being opened. {@code task} is the owner's label, or "". */
public record Episode(EpisodeKey key, String task, List<Frame> frames, List<GameEvent> events) {
	public boolean isNoise() {
		return events.isEmpty() && frames.size() < 40;
	}
}
