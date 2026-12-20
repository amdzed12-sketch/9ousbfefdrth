package dev.zmepe.client.autopilot;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What the autopilot learned about how the owner plays one task. Plain numbers taken from the recordings.
 * Fields with no data use cautious defaults, so a low readiness means slow, simple behaviour.
 */
public record SkillModel(String task, float turnYaw, float turnPitch, int reactionTicks, float walkRate,
		float sprintRate, float jumpRate, int bestSlot, int lookFrames, int walkFrames, int miningFrames,
		int toolFrames) {
	public static final int LOOK_TARGET = 6000;
	public static final int WALK_TARGET = 6000;
	public static final int MINING_TARGET = 6000;
	public static final int TOOL_TARGET = 3000;

	public static final float DEFAULT_TURN_YAW = Tuning.DEFAULTS.turnYaw();
	public static final float DEFAULT_TURN_PITCH = Tuning.DEFAULTS.turnPitch();
	public static final int DEFAULT_REACTION_TICKS = Tuning.DEFAULTS.reactionTicks();

	/** Percent (0 to 100) for each skill. */
	public Map<String, Integer> skillPercents() {
		Map<String, Integer> map = new LinkedHashMap<>();
		map.put("looking", percent(lookFrames, LOOK_TARGET));
		map.put("walking", percent(walkFrames, WALK_TARGET));
		map.put("mining", percent(miningFrames, MINING_TARGET));
		map.put("tool use", percent(toolFrames, TOOL_TARGET));
		return map;
	}

	/** How ready the model is, as a whole percent: the average of the four skills. */
	public int readinessPercent() {
		int sum = 0;
		for (int p : skillPercents().values()) {
			sum += p;
		}
		return sum / 4;
	}

	/** The skill with the least data. */
	public String weakestSkill() {
		String weakest = "looking";
		int lowest = Integer.MAX_VALUE;
		for (Map.Entry<String, Integer> e : skillPercents().entrySet()) {
			if (e.getValue() < lowest) {
				lowest = e.getValue();
				weakest = e.getKey();
			}
		}
		return weakest;
	}

	/** True when at least some mining was recorded. */
	public boolean canMine() {
		return miningFrames > 0;
	}

	/**
	 * The built-in defaults moved toward what was learned. Each group of values is weighted by how much was
	 * recorded for its skill: no recordings gives exactly the defaults, full recordings give exactly the owner's style.
	 */
	public Tuning tuning() {
		Tuning d = Tuning.DEFAULTS;
		float look = percent(lookFrames, LOOK_TARGET) / 100f;
		float walk = percent(walkFrames, WALK_TARGET) / 100f;
		float mine = percent(miningFrames, MINING_TARGET) / 100f;
		return new Tuning(
			lerp(d.turnYaw(), turnYaw, look),
			lerp(d.turnPitch(), turnPitch, look),
			Math.round(lerp(d.reactionTicks(), reactionTicks, mine)),
			lerp(d.walkRate(), walkRate, walk),
			lerp(d.sprintRate(), sprintRate, walk),
			lerp(d.jumpRate(), jumpRate, walk),
			miningFrames > 0 ? bestSlot : d.bestSlot());
	}

	/** A model with no recordings. Its tuning is exactly the defaults. */
	public static SkillModel empty(String task) {
		Tuning d = Tuning.DEFAULTS;
		return new SkillModel(task, d.turnYaw(), d.turnPitch(), d.reactionTicks(), d.walkRate(), d.sprintRate(),
			d.jumpRate(), -1, 0, 0, 0, 0);
	}

	private static float lerp(float from, float to, float weight) {
		return from + (to - from) * Math.max(0f, Math.min(1f, weight));
	}

	private static int percent(int frames, int target) {
		return (int) Math.min(100L, (long) frames * 100L / target);
	}
}
