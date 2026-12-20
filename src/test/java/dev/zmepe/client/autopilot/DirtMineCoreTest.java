package dev.zmepe.client.autopilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import dev.zmepe.client.analyser.Context;
import dev.zmepe.client.analyser.Controls;
import dev.zmepe.client.analyser.Episode;
import dev.zmepe.client.analyser.EpisodeKey;
import dev.zmepe.client.analyser.Frame;
import dev.zmepe.client.analyser.TargetKind;
import dev.zmepe.client.config.AutopilotOptions;
import dev.zmepe.client.config.ConfigMigration;
import dev.zmepe.client.config.ZmepeConfig;
import org.junit.jupiter.api.Test;

class DirtMineCoreTest {
	static Context ctx(TargetKind kind) {
		return new Context(kind, kind == TargetKind.BLOCK ? "minecraft:dirt" : "", 4, "minecraft:iron_shovel", 3, "", false, 0);
	}

	static Episode episode(String task, int frames, int controls, float yaw, float pitch, int slot, TargetKind kind) {
		List<Frame> list = new ArrayList<>();
		for (int i = 0; i < frames; i++) {
			list.add(new Frame(controls, slot, yaw, pitch, ctx(kind)));
		}
		return new Episode(new EpisodeKey(kind, "minecraft:dirt", "", "minecraft:iron_shovel"), task, list, new ArrayList<>());
	}

	static int pct(SkillModel m, String skill) {
		return m.skillPercents().get(skill).intValue();
	}

	/** Always walking, never sprinting or jumping on its own, so tests are easy to read. */
	static Tuning tuning() {
		return new Tuning(4f, 3f, 3, 1f, 0f, 0f, 2);
	}

	static PlannerView view(Target target, Approach approach) {
		return new PlannerView(target, approach, false, false, true, 1f, false, false, 0, 0, false, 1L);
	}

	static PlannerView view(Target target) {
		return view(target, null);
	}

	static PlannerView at(PlannerView v, long position) {
		return new PlannerView(v.target(), v.approach(), v.blockedAhead(), v.dropAhead(), v.onGround(), v.healthFraction(),
			v.damaged(), v.inLiquid(), v.fallingTicks(), v.nearbyEntities(), v.screenOpen(), position);
	}

	static PlannerView with(boolean blocked, boolean drop, float health, boolean damaged, boolean liquid, int falling,
			int entities, boolean screen) {
		return new PlannerView(null, null, blocked, drop, true, health, damaged, liquid, falling, entities, screen, 1L);
	}

	static Planner planner() {
		Planner p = new Planner(tuning(), new PlannerOptions(50, 0), 7L);
		p.setSmoothness(0);
		return p;
	}

	@Test
	void readinessIsTheAverageOfFourSkills() {
		List<Episode> eps = List.of(episode("dirt", 6000, Controls.ATTACK, 2f, 1f, 2, TargetKind.BLOCK));
		SkillModel m = ModelBuilder.build("dirt", eps);
		assertEquals(100, pct(m, "looking"));
		assertEquals(0, pct(m, "walking"));
		assertEquals(100, pct(m, "mining"));
		assertEquals(100, pct(m, "tool use"));
		assertEquals(75, m.readinessPercent());
		assertEquals("walking", m.weakestSkill());
	}

	@Test
	void onlyTheNamedTaskIsUsedIgnoringCase() {
		List<Episode> eps = List.of(
			episode("stone", 1000, Controls.ATTACK, 2f, 1f, 5, TargetKind.BLOCK),
			episode("", 1000, Controls.ATTACK, 2f, 1f, 6, TargetKind.BLOCK),
			episode("DIRT", 500, Controls.ATTACK, 2f, 1f, 2, TargetKind.BLOCK));
		SkillModel m = ModelBuilder.build("dirt", eps);
		assertEquals(500, m.miningFrames());
		assertEquals(2, m.bestSlot());
		assertFalse(ModelBuilder.build("nothing", eps).canMine());
	}

	@Test
	void noRecordingsGivesExactlyTheDefaults() {
		assertEquals(Tuning.DEFAULTS, SkillModel.empty("dirt").tuning());
		assertEquals(Tuning.DEFAULTS, ModelBuilder.build("dirt", List.of()).tuning());
		assertEquals(0, SkillModel.empty("dirt").readinessPercent());
	}

	@Test
	void learnedValuesFadeInWithTheAmountRecorded() {
		float learnedYaw = 10f;
		SkillModel half = ModelBuilder.build("dirt", List.of(episode("dirt", 3000, Controls.ATTACK, learnedYaw, 1f, 4, TargetKind.BLOCK)));
		float expected = Tuning.DEFAULTS.turnYaw() + (learnedYaw - Tuning.DEFAULTS.turnYaw()) * 0.5f;
		assertEquals(expected, half.tuning().turnYaw(), 1e-4);
		assertEquals(4, half.tuning().bestSlot());
		SkillModel full = ModelBuilder.build("dirt", List.of(episode("dirt", 6000, Controls.ATTACK, learnedYaw, 1f, 4, TargetKind.BLOCK)));
		assertEquals(learnedYaw, full.tuning().turnYaw(), 1e-4);
	}

	@Test
	void walkingHabitsOnlyChangeWhenWalkingWasRecorded() {
		SkillModel miningOnly = ModelBuilder.build("dirt", List.of(episode("dirt", 6000, Controls.ATTACK, 2f, 1f, 2, TargetKind.BLOCK)));
		assertEquals(Tuning.DEFAULTS.walkRate(), miningOnly.tuning().walkRate(), 1e-6);
		assertEquals(Tuning.DEFAULTS.sprintRate(), miningOnly.tuning().sprintRate(), 1e-6);
		SkillModel walker = ModelBuilder.build("dirt", List.of(episode("dirt", 6000, Controls.FORWARD | Controls.SPRINT, 0f, 0f, 0, TargetKind.NONE)));
		assertEquals(1f, walker.tuning().sprintRate(), 1e-6);
	}

	@Test
	void turnsAreLimitedToTheLearnedSpeed() {
		Action a = planner().plan(view(new Target(1, "minecraft:dirt", 90f, -30f, false)));
		assertEquals(12f, a.yawStep(), 1e-6);
		assertEquals(-9f, a.pitchStep(), 1e-6);
		assertEquals(0, a.controls() & Controls.ATTACK);
		assertEquals(0, a.controls() & Controls.FORWARD, "a block far to the side: stop and turn first");
		assertEquals(2, a.hotbarSlot());
	}

	@Test
	void attackWaitsForAimAndReactionDelay() {
		Planner p = planner();
		Target on = new Target(1, "minecraft:dirt", 0f, 0f, true);
		for (int i = 0; i < 1; i++) {
			assertEquals(0, p.plan(view(on)).controls() & Controls.ATTACK, "reaction tick " + i);
		}
		assertTrue((p.plan(view(on)).controls() & Controls.ATTACK) != 0);
		Planner q = planner();
		Target near = new Target(1, "minecraft:dirt", 0.5f, 0.5f, false);
		for (int i = 0; i < 10; i++) {
			assertEquals(0, q.plan(view(near)).controls() & Controls.ATTACK, "never attacks while the crosshair is off the block");
		}
	}

	@Test
	void turnsAreSmoothAndNeverJumpStraightToTheTarget() {
		Planner p = planner();
		float last = 99f;
		for (int i = 0; i < 6; i++) {
			float step = p.plan(view(new Target(1, "minecraft:dirt", 8f, 0f, false))).yawStep();
			assertTrue(step > 0f && step <= 8f, "step " + step);
			last = step;
		}
		assertTrue(last < 8f);
		assertEquals(1.5f, planner().plan(view(new Target(1, "minecraft:dirt", 3f, 0f, false))).yawStep(), 1e-6);
	}

	@Test
	void screenTimeDoesNotCountTowardsStuckOrTimeLimit() {
		Planner p = planner();
		for (int i = 0; i < 2000; i++) {
			assertEquals(false, p.plan(with(false, false, 1f, false, false, 0, 0, true)).isStop());
		}
	}

	@Test
	void smoothnessSlowsTheTurnDown() {
		float quick = planner().plan(view(new Target(1, "minecraft:dirt", 90f, 0f, false))).yawStep();
		Planner calm = planner();
		calm.setSmoothness(100);
		float slow = calm.plan(view(new Target(1, "minecraft:dirt", 90f, 0f, false))).yawStep();
		assertTrue(slow < quick / 2, "calm " + slow + " quick " + quick);
		assertTrue(slow > 0f);
	}

	@Test
	void doesNotSpamJumpWhileBlocked() {
		Planner p = planner();
		int jumps = 0;
		for (int i = 0; i < 60; i++) {
			PlannerView v = new PlannerView(null, null, true, false, true, 1f, false, false, 0, 0, false, i);
			if ((p.plan(v).controls() & Controls.JUMP) != 0) {
				jumps++;
			}
		}
		assertTrue(jumps >= 1 && jumps <= 5, "jumps " + jumps);
	}

	@Test
	void doesNotWalkIntoAWallWhileMining() {
		PlannerView v = new PlannerView(new Target(1, "minecraft:dirt", 0f, 0f, true), null, true, false, true, 1f,
			false, false, 0, 0, false, 1L);
		Action a = planner().plan(v);
		assertEquals(0, a.controls() & Controls.FORWARD);
		assertEquals(0, a.controls() & Controls.JUMP);
	}

	@Test
	void aNewTargetRestartsTheReactionDelay() {
		Planner p = planner();
		for (int i = 0; i < 5; i++) {
			p.plan(view(new Target(1, "minecraft:dirt", 0f, 0f, true)));
		}
		assertEquals(0, p.plan(view(new Target(2, "minecraft:dirt", 0f, 0f, true))).controls() & Controls.ATTACK);
	}

	@Test
	void keepsWalkingWhileMiningABlockRoughlyAhead() {
		Planner p = planner();
		Action ahead = p.plan(at(view(new Target(1, "minecraft:dirt", 20f, 10f, true)), 1));
		assertTrue((ahead.controls() & Controls.FORWARD) != 0, "walks while mining ahead");
		PlannerView drop = new PlannerView(new Target(1, "minecraft:dirt", 0f, 0f, true), null, false, true, true, 1f,
			false, false, 0, 0, false, 2L);
		assertEquals(0, planner().plan(drop).controls() & Controls.FORWARD, "but never toward a drop");
	}

	@Test
	void walksTowardDirtInSightAndTurnsFirstWhenItIsOffToTheSide() {
		Approach side = new Approach(1, 80f, 0f, 8f);
		Action turn = planner().plan(view(null, side));
		assertEquals(12f, turn.yawStep(), 1e-6);
		assertEquals(0, turn.controls() & Controls.FORWARD, "turns before walking");
		Approach ahead = new Approach(1, 5f, 0f, 8f);
		assertTrue((planner().plan(view(null, ahead)).controls() & Controls.FORWARD) != 0);
		PlannerView blocked = new PlannerView(null, ahead, true, false, true, 1f, false, false, 0, 0, false, 1L);
		assertTrue((planner().plan(blocked).controls() & Controls.JUMP) != 0, "jumps up a step");
	}

	@Test
	void miningBeatsApproaching() {
		Action a = planner().plan(view(new Target(1, "minecraft:dirt", 0f, 0f, true), new Approach(2, 80f, 0f, 8f)));
		assertEquals(0f, a.yawStep(), 1e-6, "it aims at the block in reach, not the far one");
	}

	@Test
	void withNothingInSightItWalksInACircleAndSometimesChangesDirection() {
		Planner p = planner();
		float first = p.plan(at(view(null), 1)).yawStep();
		assertTrue(first != 0f);
		boolean flipped = false;
		for (int i = 0; i < 400; i++) {
			Action a = p.plan(at(view(null), 2 + i));
			assertTrue(Math.abs(a.yawStep()) <= 1.5f, "gentle turns only");
			if (Math.signum(a.yawStep()) != Math.signum(first)) {
				flipped = true;
			}
		}
		assertTrue(flipped, "changes direction now and then");
		assertTrue((planner().plan(view(null)).controls() & Controls.FORWARD) != 0);
	}

	@Test
	void neverWalksOverADropWhileCircling() {
		Planner p = planner();
		for (int i = 0; i < 40; i++) {
			PlannerView drop = new PlannerView(null, null, false, true, true, 1f, false, false, 0, 0, false, 10L + i);
			assertEquals(0, p.plan(drop).controls() & Controls.FORWARD);
		}
	}

	@Test
	void everyStopConditionStops() {
		assertFalse(planner().plan(view(null)).isStop());
		assertEquals("took damage", planner().plan(with(false, false, 1f, true, false, 0, 0, false)).stopReason());
		assertEquals("low health", planner().plan(with(false, false, 0.4f, false, false, 0, 0, false)).stopReason());
		assertEquals("unsafe spot", planner().plan(with(false, false, 1f, false, true, 0, 0, false)).stopReason());
		assertEquals("unsafe spot", planner().plan(with(false, false, 1f, false, false, 12, 0, false)).stopReason());
		assertEquals("someone is close", planner().plan(with(false, false, 1f, false, false, 0, 1, false)).stopReason());
		Action paused = planner().plan(with(false, false, 1f, false, false, 0, 0, true));
		assertEquals(false, paused.isStop(), "a open screen pauses, it does not stop");
		assertEquals(0, paused.controls());
		assertEquals(0f, paused.yawStep(), 1e-6);
		assertEquals(0, Action.stop("x").controls());
	}

	@Test
	void stopsWhenStuckForThirtySeconds() {
		Planner p = planner();
		Action last = null;
		for (int i = 0; i < Planner.STUCK_TICKS + 2 && (last == null || !last.isStop()); i++) {
			last = p.plan(view(null));
		}
		assertEquals("stuck", last.stopReason());
		Planner moving = planner();
		for (int i = 0; i < 2000; i++) {
			assertFalse(moving.plan(at(view(null), i)).isStop());
		}
	}

	@Test
	void timeLimitStops() {
		Planner p = new Planner(tuning(), new PlannerOptions(50, 5), 1L);
		Action a = null;
		for (int i = 0; i < 6; i++) {
			a = p.plan(at(view(null), i));
		}
		assertEquals("time limit reached", a.stopReason());
	}

	@Test
	void newTuningTakesEffectImmediately() {
		Planner p = planner();
		p.setTuning(new Tuning(9f, 3f, 3, 1f, 0f, 0f, 5));
		Action a = p.plan(view(new Target(1, "minecraft:dirt", 90f, 0f, false)));
		assertEquals(27f, a.yawStep(), 1e-6);
		assertEquals(5, a.hotbarSlot());
	}

	@Test
	void sameSeedGivesSameActions() {
		Planner a = planner();
		Planner b = planner();
		for (int i = 0; i < 300; i++) {
			PlannerView v = at(view(null), i);
			assertEquals(a.plan(v), b.plan(v));
		}
	}

	@Test
	void oldAutopilotConfigIsConverted() {
		ZmepeConfig c = new ZmepeConfig();
		c.modules.put("player_analyser", true);
		c.modules.put("autopilot", true);
		c.modules.put("inventory_hud", true);
		c.autopilot = new AutopilotOptions();
		c.autopilot.reach = 3.5;
		c.autopilot.stopHealthPercent = 70;
		c.autopilot.maxMinutes = 12;
		ConfigMigration.apply(c);
		assertFalse(c.modules.containsKey("player_analyser") || c.modules.containsKey("autopilot"));
		assertEquals(Boolean.TRUE, c.modules.get("inventory_hud"));
		assertEquals(3.5, c.dirtMine.reachClamped(), 1e-9);
		assertEquals(70, c.dirtMine.stopHealthPercentClamped());
		assertEquals(12 * 60 * 20, c.dirtMine.maxTicks());
		assertEquals(null, c.autopilot);
		ConfigMigration.apply(c);
		assertEquals(70, c.dirtMine.stopHealthPercentClamped());
	}

	@Test
	void dirtMineOptionsAreClamped() {
		ZmepeConfig c = new ZmepeConfig();
		c.dirtMine.searchRadius = 99;
		c.dirtMine.reach = 99;
		assertEquals(16, c.dirtMine.searchRadiusClamped());
		assertEquals(4.5, c.dirtMine.reachClamped(), 1e-9);
		c.dirtMine.searchRadius = 0;
		assertEquals(4, c.dirtMine.searchRadiusClamped());
	}
}
