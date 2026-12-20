package dev.zmepe.client.analyser;

import java.util.ArrayList;
import java.util.List;

/**
 * Cuts a stream of frames into episodes. A new episode starts when the situation changes and stays changed for
 * {@code confirmTicks} ticks; a shorter change is treated as a blip and stays in the old episode.
 */
public final class EpisodeBuilder {
	private final int confirmTicks;
	private final int maxFrames;

	private final List<Episode> completed = new ArrayList<>();
	private final List<GameEvent> earlyEvents = new ArrayList<>();
	private final List<Frame> pending = new ArrayList<>();

	private EpisodeKey currentKey;
	private List<Frame> currentFrames;
	private List<GameEvent> currentEvents;
	private EpisodeKey candidateKey;
	private String task = "";
	private String currentTask = "";

	public EpisodeBuilder(int confirmTicks, int maxFrames) {
		this.confirmTicks = Math.max(1, confirmTicks);
		this.maxFrames = Math.max(1, maxFrames);
	}

	public void frame(Frame frame) {
		EpisodeKey key = EpisodeKey.of(frame.context());
		if (currentKey == null) {
			startCurrent(key, new ArrayList<>());
			currentFrames.add(frame);
		} else if (key.equals(currentKey)) {
			mergePending();
			currentFrames.add(frame);
		} else {
			if (!pending.isEmpty() && !key.equals(candidateKey)) {
				mergePending();
			}
			candidateKey = key;
			pending.add(frame);
			if (pending.size() >= confirmTicks) {
				emitCurrent();
				List<Frame> moved = new ArrayList<>(pending);
				pending.clear();
				startCurrent(candidateKey, moved);
				candidateKey = null;
			}
		}
		if (pending.isEmpty() && currentFrames.size() >= maxFrames) {
			emitCurrent();
		}
	}

	/** Ends the running episode so labels never mix, then labels new episodes with {@code newTask}. */
	public void setTask(String newTask) {
		mergePending();
		emitCurrent();
		task = newTask == null ? "" : newTask;
	}

	public void event(GameEvent event) {
		if (currentEvents == null) {
			if (earlyEvents.size() < 100) {
				earlyEvents.add(event);
			}
		} else {
			currentEvents.add(event);
		}
	}

	/** Frames not yet part of a finished episode. */
	public int openFrames() {
		return (currentFrames == null ? 0 : currentFrames.size()) + pending.size();
	}

	/** Episodes finished so far. They are removed from the builder. */
	public List<Episode> takeCompleted() {
		List<Episode> out = new ArrayList<>(completed);
		completed.clear();
		return out;
	}

	/** Ends the open episode too and returns everything finished. */
	public List<Episode> finishAll() {
		mergePending();
		emitCurrent();
		return takeCompleted();
	}

	private void mergePending() {
		if (!pending.isEmpty()) {
			currentFrames.addAll(pending);
			pending.clear();
		}
		candidateKey = null;
	}

	private void startCurrent(EpisodeKey key, List<Frame> frames) {
		currentKey = key;
		currentTask = task;
		currentFrames = frames;
		currentEvents = new ArrayList<>(earlyEvents);
		earlyEvents.clear();
	}

	private void emitCurrent() {
		if (currentKey != null && !currentFrames.isEmpty()) {
			completed.add(new Episode(currentKey, currentTask, currentFrames, currentEvents));
		}
		currentKey = null;
		currentFrames = null;
		currentEvents = null;
	}
}
