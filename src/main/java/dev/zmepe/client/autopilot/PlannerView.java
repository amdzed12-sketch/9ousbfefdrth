package dev.zmepe.client.autopilot;

/**
 * Everything the planner needs to know about this tick, as plain values. {@code target} is a block in reach to mine,
 * {@code approach} is dirt in sight that is out of reach. Either, or both, may be null.
 */
public record PlannerView(Target target, Approach approach, boolean blockedAhead, boolean dropAhead,
		boolean onGround, float healthFraction, boolean damaged, boolean inLiquid, int fallingTicks,
		int nearbyEntities, boolean screenOpen, long positionKey) {
}
