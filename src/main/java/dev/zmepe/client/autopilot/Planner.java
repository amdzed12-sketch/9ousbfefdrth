package dev.zmepe.client.autopilot;

import java.util.Random;

import dev.zmepe.client.analyser.Controls;

/**
 * Decides, tick by tick, what the autopilot presses. Pure logic: it never touches the game, so every rule here
 * is tested with made-up views. The same view and seed always give the same actions.
 *
 * <p>Priorities: mine a block in reach (walking on if it is roughly ahead), else walk toward dirt in sight, else walk
 * in a wide circle looking for more.
 */
public final class Planner {
	static final int STUCK_TICKS = 600; // 30 seconds
	static final int MAX_FALLING_TICKS = 12;
	static final float WALK_WHILE_MINING_DEGREES = 45f;
	static final float WALK_TOWARD_DEGREES = 30f;
	public static final int DEFAULT_SMOOTHNESS = 60;
	private static final float MIN_STEP = 0.5f;
	private static final int JUMP_COOLDOWN_TICKS = 12;
	private static final long NO_TARGET = Long.MIN_VALUE;
	private static final float AIMED_DEGREES = 1.5f;
	private static final int WINDOW_TICKS = 20;
	private static final int CIRCLE_MIN_TICKS = 100;
	private static final int CIRCLE_EXTRA_TICKS = 100;

	private Tuning tuning;
	private final PlannerOptions options;
	private final Random random;

	private int tick;
	private int reactionLeft;
	private long lastTargetKey = NO_TARGET;
	private long lastPositionKey = Long.MIN_VALUE;
	private int stuckTicks;
	private int windowLeft;
	private boolean walking;
	private boolean sprinting;
	private int circleDirection = 1;
	private int circleLeft;
	private int jumpCooldown;
	private float speedFactor;
	private float easeShare;
	private int maxReaction;

	public Planner(Tuning tuning, PlannerOptions options, long seed) {
		this.tuning = tuning;
		this.options = options;
		this.random = new Random(seed);
		this.circleLeft = CIRCLE_MIN_TICKS + random.nextInt(CIRCLE_EXTRA_TICKS);
		setSmoothness(DEFAULT_SMOOTHNESS);
	}

	/**
	 * 0 to 100. Higher is slower and softer: the head turns slower, slows down more as it arrives, and waits a bit
	 * longer on a new block before mining it. At 0 it is quick, at 100 it is calm.
	 */
	public void setSmoothness(int percent) {
		float s = Math.max(0, Math.min(100, percent)) / 100f;
		speedFactor = 3.0f - 2.6f * s;
		easeShare = 0.5f - 0.4f * s;
		maxReaction = 1 + Math.round(s * 5f);
	}

	/** Used when the learned model finishes loading while the autopilot is already running. */
	public void setTuning(Tuning tuning) {
		this.tuning = tuning;
	}

	public Action plan(PlannerView v) {
		tick++;
		if (jumpCooldown > 0) {
			jumpCooldown--;
		}
		if (options.maxTicks() > 0 && tick > options.maxTicks()) {
			return Action.stop("time limit reached");
		}
		if (v.damaged()) {
			return Action.stop("took damage");
		}
		if (v.healthFraction() * 100f < options.stopHealthPercent()) {
			return Action.stop("low health");
		}
		if (v.inLiquid() || v.fallingTicks() >= MAX_FALLING_TICKS) {
			return Action.stop("unsafe spot");
		}
		if (v.nearbyEntities() > 0) {
			return Action.stop("someone is close");
		}
		if (v.screenOpen()) {
			// A menu or inventory is open: do and send nothing until it closes. The timers do not advance.
			tick--;
			return Action.idle();
		}

		long targetKey = v.target() == null ? NO_TARGET : v.target().key();
		if (targetKey != NO_TARGET && targetKey != lastTargetKey) {
			reactionLeft = Math.min(tuning.reactionTicks(), maxReaction);
			stuckTicks = 0;
		}
		if (v.positionKey() != lastPositionKey) {
			stuckTicks = 0;
		} else {
			stuckTicks++;
		}
		lastTargetKey = targetKey;
		lastPositionKey = v.positionKey();
		if (stuckTicks >= STUCK_TICKS) {
			return Action.stop("stuck");
		}

		advanceWalkingWindow();
		int slot = tuning.bestSlot();
		if (v.target() != null) {
			return mine(v, slot);
		}
		if (v.approach() != null) {
			return approach(v, slot);
		}
		return circle(v, slot);
	}

	/** Walking and sprinting are decided once a second from the learned rates. */
	private void advanceWalkingWindow() {
		if (windowLeft <= 0) {
			windowLeft = WINDOW_TICKS;
			walking = random.nextFloat() < tuning.walkRate();
			sprinting = walking && random.nextFloat() < tuning.sprintRate();
		}
		windowLeft--;
	}

	private Action mine(PlannerView v, int slot) {
		Target t = v.target();
		float yawStep = ease(t.yawDelta(), tuning.turnYaw() * speedFactor);
		float pitchStep = ease(t.pitchDelta(), tuning.turnPitch() * speedFactor);
		boolean aimed = t.onTarget()
			|| (Math.abs(t.yawDelta()) < AIMED_DEGREES && Math.abs(t.pitchDelta()) < AIMED_DEGREES);
		int controls = 0;
		if (aimed) {
			if (reactionLeft > 0) {
				reactionLeft--;
			} else if (t.onTarget()) {
				controls |= Controls.ATTACK;
			}
		}
		// Keep walking while mining when the block is roughly ahead; for blocks to the side it stops to turn.
		boolean ahead = Math.abs(t.yawDelta()) <= WALK_WHILE_MINING_DEGREES
			&& Math.abs(t.pitchDelta()) <= WALK_WHILE_MINING_DEGREES;
		if (ahead && walking && !v.dropAhead() && !v.blockedAhead()) {
			controls |= Controls.FORWARD;
		}
		return new Action(controls, yawStep, pitchStep, slot, null);
	}

	private Action approach(PlannerView v, int slot) {
		Approach a = v.approach();
		float yawStep = ease(a.yawDelta(), tuning.turnYaw() * speedFactor);
		float pitchStep = ease(a.pitchDelta(), tuning.turnPitch() * speedFactor);
		int controls = 0;
		if (Math.abs(a.yawDelta()) < WALK_TOWARD_DEGREES && walking && !v.dropAhead()) {
			controls |= Controls.FORWARD;
			if (sprinting) {
				controls |= Controls.SPRINT;
			}
			controls |= jumpIfNeeded(v);
		}
		return new Action(controls, yawStep, pitchStep, slot, null);
	}

	/** Nothing to mine and nothing in sight: walk in a wide circle, changing direction now and then. */
	private Action circle(PlannerView v, int slot) {
		int controls = 0;
		if (walking && !v.dropAhead()) {
			controls |= Controls.FORWARD;
			if (sprinting) {
				controls |= Controls.SPRINT;
			}
			controls |= jumpIfNeeded(v);
		}
		if (--circleLeft <= 0) {
			circleLeft = CIRCLE_MIN_TICKS + random.nextInt(CIRCLE_EXTRA_TICKS);
			circleDirection = -circleDirection;
		}
		float yawStep = circleDirection * Math.min(tuning.turnYaw() * 0.25f, 1.5f);
		return new Action(controls, yawStep, 0f, slot, null);
	}

	private int jumpIfNeeded(PlannerView v) {
		// Only jumps to get over something in the way, and never twice in a row (no jump spam).
		if (v.onGround() && v.blockedAhead() && jumpCooldown == 0) {
			jumpCooldown = JUMP_COOLDOWN_TICKS;
			return Controls.JUMP;
		}
		return 0;
	}

	/** A smooth turn: a share of the remaining angle each tick (fast at first, slowing down as it arrives), never above the limit. */
	private float ease(float delta, float limit) {
		float size = Math.abs(delta);
		float step = Math.min(Math.min(size * easeShare, limit), size);
		if (size > MIN_STEP) {
			step = Math.max(step, MIN_STEP);
		}
		return Math.signum(delta) * Math.min(step, limit);
	}

	private static float clamp(float value, float limit) {
		return Math.max(-limit, Math.min(limit, value));
	}
}
