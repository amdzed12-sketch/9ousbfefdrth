package dev.zmepe.client.autopilot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import dev.zmepe.client.analyser.Controls;
import dev.zmepe.client.analyser.Episode;
import dev.zmepe.client.analyser.Frame;
import dev.zmepe.client.analyser.TargetKind;

/** Learns a {@link SkillModel} from the recorded episodes of one task. No game classes. */
public final class ModelBuilder {
	/** Only the newest frames of the task are used, so the model stays quick to build. */
	public static final int MAX_FRAMES = 500_000;
	private static final int MOVE_KEYS = Controls.FORWARD | Controls.BACK | Controls.LEFT | Controls.RIGHT;
	private static final float TURN_THRESHOLD = 0.5f;
	private static final float LOOK_THRESHOLD = 0.01f;

	private ModelBuilder() {
	}

	/** {@code episodes} must be oldest first. Episodes of other tasks, and unlabelled ones, are ignored. */
	public static SkillModel build(String task, List<Episode> episodes) {
		List<Episode> mine = select(task, episodes);

		int lookFrames = 0;
		int walkFrames = 0;
		int miningFrames = 0;
		int toolFrames = 0;
		int quietFrames = 0;
		int forwardFrames = 0;
		int sprintFrames = 0;
		int jumpFrames = 0;
		int[] slotCounts = new int[9];
		List<Float> yawTurns = new ArrayList<>();
		List<Float> pitchTurns = new ArrayList<>();
		List<Integer> reactions = new ArrayList<>();

		for (Episode e : mine) {
			int firstAttack = -1;
			int index = 0;
			for (Frame f : e.frames()) {
				boolean attack = (f.controls() & Controls.ATTACK) != 0;
				float yaw = Math.abs(f.yawDelta());
				float pitch = Math.abs(f.pitchDelta());
				if (yaw > LOOK_THRESHOLD || pitch > LOOK_THRESHOLD) {
					lookFrames++;
				}
				if (yaw > TURN_THRESHOLD) {
					yawTurns.add(yaw);
				}
				if (pitch > TURN_THRESHOLD) {
					pitchTurns.add(pitch);
				}
				if (attack && f.context().kind() == TargetKind.BLOCK) {
					miningFrames++;
					if (!f.context().heldItem().isEmpty() && !f.context().heldItem().equals("minecraft:air")) {
						toolFrames++;
					}
					if (f.hotbar() >= 0 && f.hotbar() < 9) {
						slotCounts[f.hotbar()]++;
					}
					if (firstAttack < 0) {
						firstAttack = index;
					}
				}
				if (!attack) {
					quietFrames++;
					if ((f.controls() & MOVE_KEYS) != 0) {
						walkFrames++;
					}
					if ((f.controls() & Controls.FORWARD) != 0) {
						forwardFrames++;
						if ((f.controls() & Controls.SPRINT) != 0) {
							sprintFrames++;
						}
						if ((f.controls() & Controls.JUMP) != 0) {
							jumpFrames++;
						}
					}
				}
				index++;
			}
			if (firstAttack >= 0) {
				reactions.add(firstAttack);
			}
		}

		float turnYaw = yawTurns.isEmpty() ? SkillModel.DEFAULT_TURN_YAW : clamp(median(yawTurns), 1f, 20f);
		float turnPitch = pitchTurns.isEmpty() ? SkillModel.DEFAULT_TURN_PITCH : clamp(median(pitchTurns), 1f, 20f);
		int reaction = reactions.isEmpty() ? SkillModel.DEFAULT_REACTION_TICKS
			: (int) Math.max(2, Math.min(20, Math.round(medianInt(reactions))));
		float walkRate = quietFrames == 0 ? 0.9f : forwardFrames / (float) quietFrames;
		float sprintRate = forwardFrames == 0 ? 0f : sprintFrames / (float) forwardFrames;
		float jumpRate = forwardFrames == 0 ? 0f : Math.min(0.2f, jumpFrames / (float) forwardFrames);
		return new SkillModel(task, turnYaw, turnPitch, reaction, walkRate, sprintRate, jumpRate,
			bestSlot(slotCounts), lookFrames, walkFrames, miningFrames, toolFrames);
	}

	private static List<Episode> select(String task, List<Episode> episodes) {
		List<Episode> picked = new ArrayList<>();
		if (task == null || task.isBlank()) {
			return picked;
		}
		long frames = 0;
		for (int i = episodes.size() - 1; i >= 0; i--) {
			Episode e = episodes.get(i);
			if (task.equalsIgnoreCase(e.task())) {
				if (frames + e.frames().size() > MAX_FRAMES && !picked.isEmpty()) {
					break;
				}
				frames += e.frames().size();
				picked.add(0, e);
			}
		}
		return picked;
	}

	private static int bestSlot(int[] counts) {
		int best = -1;
		int most = 0;
		for (int i = 0; i < counts.length; i++) {
			if (counts[i] > most) {
				most = counts[i];
				best = i;
			}
		}
		return best;
	}

	private static float median(List<Float> values) {
		float[] sorted = new float[values.size()];
		for (int i = 0; i < sorted.length; i++) {
			sorted[i] = values.get(i);
		}
		Arrays.sort(sorted);
		return sorted[sorted.length / 2];
	}

	private static double medianInt(List<Integer> values) {
		int[] sorted = values.stream().mapToInt(Integer::intValue).sorted().toArray();
		return sorted[sorted.length / 2];
	}

	private static float clamp(float v, float min, float max) {
		return Math.max(min, Math.min(max, v));
	}
}
