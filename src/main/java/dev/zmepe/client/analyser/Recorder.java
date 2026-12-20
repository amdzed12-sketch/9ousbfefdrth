package dev.zmepe.client.analyser;

import java.util.ArrayList;
import java.util.List;

/** Game-independent recording state. Everything is bounded: when too much waits to be saved, the oldest goes first. */
public final class Recorder {
	private final EpisodeBuilder builder;
	private final int maxPendingFrames;
	private final List<Episode> finished = new ArrayList<>();
	private int finishedFrames;
	private int tick;

	public Recorder(int confirmTicks, int maxEpisodeFrames, int maxPendingFrames) {
		this.builder = new EpisodeBuilder(confirmTicks, maxEpisodeFrames);
		this.maxPendingFrames = Math.max(1, maxPendingFrames);
	}

	public void frame(Frame frame) {
		tick++;
		builder.frame(frame);
		drain();
		while (finishedFrames + builder.openFrames() > maxPendingFrames && !finished.isEmpty()) {
			finishedFrames -= finished.remove(0).frames().size();
		}
	}

	/** Labels what is recorded from now on. The running episode ends first. */
	public void setTask(String task) {
		builder.setTask(task);
		drain();
	}

	public void event(GameEvent.Type type, String a, int b, int c) {
		builder.event(new GameEvent(type, tick, a, b, c));
	}

	/** Episodes ready to be saved. With {@code includeOpen} the running episode is ended and included. */
	public List<Episode> takeFinished(boolean includeOpen) {
		if (includeOpen) {
			finished.addAll(builder.finishAll());
		} else {
			drain();
		}
		List<Episode> out = new ArrayList<>(finished);
		finished.clear();
		finishedFrames = 0;
		return out;
	}

	public int pendingFrames() {
		return finishedFrames + builder.openFrames();
	}

	private void drain() {
		for (Episode e : builder.takeCompleted()) {
			finished.add(e);
			finishedFrames += e.frames().size();
		}
	}
}
