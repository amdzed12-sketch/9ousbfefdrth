package dev.zmepe.client.client;

import dev.zmepe.client.autopilot.Approach;
import dev.zmepe.client.autopilot.PlannerView;
import dev.zmepe.client.autopilot.Target;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Turns the game into a {@link PlannerView} for Dirt Mine. It only reads. Targets are dirt or grass blocks within
 * reach that are visible from the eyes and are not under the feet or next to liquids. Dirt in sight but out of reach
 * becomes the approach.
 */
final class WorldView {
	private static final int CANDIDATES = 6;

	private float lastHealth = -1f;
	private int fallingTicks;
	private static final int APPROACH_EVERY = 10;
	private static final int APPROACH_TESTED = 8;

	/** The mining area is a 5 wide, 3 tall oval in front of this heading. */
	private static final double OVAL_HALF_WIDTH = 2.6;
	private static final double OVAL_HALF_HEIGHT = 1.6;
	private static final double OVAL_CENTER_DY = -0.6;

	private float heading;
	private boolean headingSet;
	private BlockPos currentPos;
	private Approach cachedApproach;
	private BlockPos cachedApproachPos;
	private int sinceApproachScan = APPROACH_EVERY;

	void reset() {
		lastHealth = -1f;
		fallingTicks = 0;
		currentPos = null;
		cachedApproach = null;
		cachedApproachPos = null;
		sinceApproachScan = APPROACH_EVERY;
		headingSet = false;
	}

	/** True when the block lies inside the oval in front of the heading (5 wide, 3 tall, within reach). */
	private boolean inOval(Vec3 eye, Vec3 center) {
		double yaw = Math.toRadians(heading);
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double dx = center.x - eye.x;
		double dz = center.z - eye.z;
		double forward = dx * fx + dz * fz;
		double side = dx * -fz + dz * fx;
		double up = center.y - eye.y - OVAL_CENTER_DY;
		if (forward < 0.3) {
			return false;
		}
		double a = side / OVAL_HALF_WIDTH;
		double b = up / OVAL_HALF_HEIGHT;
		return a * a + b * b <= 1.0;
	}

	/** Only dirt and grass blocks are ever targets. */
	private static boolean wanted(BlockState state) {
		return state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK);
	}

	PlannerView build(Minecraft mc, double reach, int searchRadius) {
		LocalPlayer player = mc.player;
		Level level = mc.level;

		float health = player.getHealth();
		boolean damaged = lastHealth >= 0f && health < lastHealth - 0.01f;
		lastHealth = health;
		float healthFraction = player.getMaxHealth() > 0f ? health / player.getMaxHealth() : 0f;

		if (!player.onGround() && player.getDeltaMovement().y < -0.1) {
			fallingTicks++;
		} else {
			fallingTicks = 0;
		}

		int nearby = level.getEntities(player, player.getBoundingBox().inflate(3.0),
			e -> e instanceof LivingEntity living && living.isAlive() && !(e instanceof ArmorStand)).size();

		if (!headingSet) {
			heading = player.getYRot();
			headingSet = true;
		}
		Target target = findTarget(mc, player, level, reach);
		if (target == null) {
			// Nothing left in the oval: the heading follows where the player is walking and looking now.
			heading = player.getYRot();
		}
		Approach approach = target == null ? findApproach(player, level, reach, searchRadius) : null;
		return new PlannerView(target, approach, player.horizontalCollision, dropAhead(player, level),
			player.onGround(), healthFraction, damaged, player.isInWater(), fallingTicks, nearby,
			mc.gui.screen() != null, player.blockPosition().asLong());
	}

	/** Dirt in sight but out of reach. Rescanned every few ticks; the nearest few are tested with a line-of-sight ray. */
	private Approach findApproach(LocalPlayer player, Level level, double reach, int radius) {
		Vec3 eye = player.getEyePosition();
		if (++sinceApproachScan >= APPROACH_EVERY || cachedApproachPos == null) {
			sinceApproachScan = 0;
			cachedApproachPos = scanApproach(player, level, eye, reach, radius);
		}
		if (cachedApproachPos == null) {
			cachedApproach = null;
			return null;
		}
		BlockState state = level.getBlockState(cachedApproachPos);
		if (!wanted(state)) {
			cachedApproachPos = null;
			cachedApproach = null;
			return null;
		}
		Vec3 center = Vec3.atCenterOf(cachedApproachPos);
		double dx = center.x - eye.x;
		double dy = center.y - eye.y;
		double dz = center.z - eye.z;
		float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		cachedApproach = new Approach(cachedApproachPos.asLong(), Mth.wrapDegrees(yaw - player.getYRot()),
			pitch - player.getXRot(), (float) Math.sqrt(dx * dx + dz * dz));
		return cachedApproach;
	}

	private BlockPos scanApproach(LocalPlayer player, Level level, Vec3 eye, double reach, int radius) {
		BlockPos base = player.blockPosition();
		BlockPos[] best = new BlockPos[APPROACH_TESTED];
		double[] dist = new double[APPROACH_TESTED];
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				for (int dy = -2; dy <= 3; dy++) {
					BlockPos pos = base.offset(dx, dy, dz);
					if (!level.hasChunkAt(pos) || !wanted(level.getBlockState(pos))) {
						continue;
					}
					Vec3 center = Vec3.atCenterOf(pos);
					double d = center.distanceTo(eye);
					if (d <= reach || d > radius + 2.0) {
						continue;
					}
					for (int i = 0; i < APPROACH_TESTED; i++) {
						if (best[i] == null || d < dist[i]) {
							for (int j = APPROACH_TESTED - 1; j > i; j--) {
								best[j] = best[j - 1];
								dist[j] = dist[j - 1];
							}
							best[i] = pos.immutable();
							dist[i] = d;
							break;
						}
					}
				}
			}
		}
		for (BlockPos pos : best) {
			if (pos == null) {
				continue;
			}
			BlockHitResult hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(pos), ClipContext.Block.OUTLINE,
				ClipContext.Fluid.NONE, player));
			if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
				return pos;
			}
		}
		return null;
	}

	private Target findTarget(Minecraft mc, LocalPlayer player, Level level, double reach) {
		Vec3 eye = player.getEyePosition();
		Vec3 aim = currentPos == null ? null : aimPoint(player, level, currentPos, reach);
		if (aim == null) {
			currentPos = null;
			currentPos = scan(player, level, eye, reach);
			aim = currentPos == null ? null : aimPoint(player, level, currentPos, reach);
			if (aim == null) {
				currentPos = null;
				return null;
			}
		}
		double dx = aim.x - eye.x;
		double dy = aim.y - eye.y;
		double dz = aim.z - eye.z;
		float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		// Mining whatever dirt or grass the crosshair is on is always fine, so it need not be the exact block aimed at.
		boolean on = mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
			&& wanted(level.getBlockState(hit.getBlockPos()));
		BlockState state = level.getBlockState(currentPos);
		return new Target(currentPos.asLong(), String.valueOf(BuiltInRegistries.BLOCK.getKey(state.getBlock())),
			Mth.wrapDegrees(yaw - player.getYRot()), pitch - player.getXRot(), on);
	}

	/** Picks the candidate that needs the smallest head turn and passes every check. */
	private BlockPos scan(LocalPlayer player, Level level, Vec3 eye, double reach) {
		int radius = (int) Math.ceil(reach);
		BlockPos base = BlockPos.containing(eye);
		BlockPos[] best = new BlockPos[CANDIDATES];
		float[] cost = new float[CANDIDATES];
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dy = -radius; dy <= radius; dy++) {
				for (int dz = -radius; dz <= radius; dz++) {
					BlockPos pos = base.offset(dx, dy, dz);
					Vec3 center = Vec3.atCenterOf(pos);
					if (center.distanceTo(eye) > reach || !inOval(eye, center) || !mineable(player, level, pos)) {
						continue;
					}
					float turn = turnCost(player, eye, center);
					for (int i = 0; i < CANDIDATES; i++) {
						if (best[i] == null || turn < cost[i]) {
							for (int j = CANDIDATES - 1; j > i; j--) {
								best[j] = best[j - 1];
								cost[j] = cost[j - 1];
							}
							best[i] = pos.immutable();
							cost[i] = turn;
							break;
						}
					}
				}
			}
		}
		for (BlockPos pos : best) {
			if (pos != null && aimPoint(player, level, pos, reach) != null) {
				return pos;
			}
		}
		return null;
	}

	private static float turnCost(LocalPlayer player, Vec3 eye, Vec3 target) {
		double dx = target.x - eye.x;
		double dy = target.y - eye.y;
		double dz = target.z - eye.z;
		float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		float yawDelta = Math.abs(Mth.wrapDegrees(yaw - player.getYRot()));
		return yawDelta + Math.abs(pitch - player.getXRot());
	}

	private static boolean mineable(LocalPlayer player, Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!wanted(state) || !state.getFluidState().isEmpty()) {
			return false;
		}
		BlockPos feet = player.blockPosition();
		return !(pos.getX() == feet.getX() && pos.getZ() == feet.getZ() && pos.getY() < feet.getY());
	}

	/** The point on the block's surface to aim at, or null when it is not a valid, visible target. */
	private static Vec3 aimPoint(LocalPlayer player, Level level, BlockPos pos, double reach) {
		if (!mineable(player, level, pos)) {
			return null;
		}
		for (Direction direction : Direction.values()) {
			if (!level.getFluidState(pos.relative(direction)).isEmpty()) {
				return null;
			}
		}
		Vec3 eye = player.getEyePosition();
		BlockHitResult hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(pos), ClipContext.Block.OUTLINE,
			ClipContext.Fluid.NONE, player));
		if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)
			|| hit.getLocation().distanceTo(eye) > reach) {
			return null;
		}
		return hit.getLocation();
	}

	/** True when the ground one step ahead is missing for three blocks down (or is not loaded). */
	private static boolean dropAhead(LocalPlayer player, Level level) {
		double yaw = Math.toRadians(player.getYRot());
		BlockPos ahead = BlockPos.containing(player.getX() - Math.sin(yaw) * 1.2, player.getY(), player.getZ() + Math.cos(yaw) * 1.2);
		for (int down = 0; down <= 3; down++) {
			BlockPos pos = ahead.below(down);
			if (!level.hasChunkAt(pos)) {
				return true;
			}
			if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
				return false;
			}
		}
		return true;
	}
}
