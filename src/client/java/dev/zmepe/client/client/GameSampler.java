package dev.zmepe.client.client;

import dev.zmepe.client.analyser.Buckets;
import dev.zmepe.client.analyser.Context;
import dev.zmepe.client.analyser.Controls;
import dev.zmepe.client.analyser.Frame;
import dev.zmepe.client.analyser.GameEvent;
import dev.zmepe.client.analyser.Recorder;
import dev.zmepe.client.analyser.TargetKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Reads the game once per tick and turns it into a {@link Frame}. This is the only place that touches game
 * state for recording, and it only reads. Nothing here changes the game.
 */
final class GameSampler {
	private static final int SCAN_RADIUS = 6;
	private static final int SCAN_SIDE = SCAN_RADIUS * 2 + 1;

	private float lastYaw;
	private float lastPitch;
	private float lastHealth = -1f;
	private boolean hasLastLook;
	private boolean deathReported;

	// The container search checks one horizontal layer of the cube per tick, then keeps the answer.
	private int scanLayer;
	private boolean scanFound;
	private boolean containerNearby;

	void reset() {
		hasLastLook = false;
		lastHealth = -1f;
		deathReported = false;
		scanLayer = 0;
		scanFound = false;
		containerNearby = false;
	}

	/** Null when there is nothing to record this tick. */
	Frame sample(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null) {
			return null;
		}
		float yaw = player.getYRot();
		float pitch = player.getXRot();
		float dYaw = hasLastLook ? wrapDegrees(yaw - lastYaw) : 0f;
		float dPitch = hasLastLook ? pitch - lastPitch : 0f;
		lastYaw = yaw;
		lastPitch = pitch;
		hasLastLook = true;

		int controls = Controls.of(
			mc.options.keyUp.isDown(), mc.options.keyDown.isDown(), mc.options.keyLeft.isDown(),
			mc.options.keyRight.isDown(), mc.options.keyJump.isDown(), mc.options.keyShift.isDown(),
			mc.options.keySprint.isDown(), mc.options.keyAttack.isDown(), mc.options.keyUse.isDown());

		scanOneLayer(mc, player);
		return new Frame(controls, player.getInventory().getSelectedSlot(), dYaw, dPitch,
			context(mc, player));
	}

	/** Damage and death are noticed by comparing health between ticks. */
	void detectEvents(Minecraft mc, Recorder recorder) {
		LocalPlayer player = mc.player;
		if (player == null) {
			return;
		}
		float health = player.getHealth();
		if (lastHealth >= 0f && health < lastHealth) {
			recorder.event(GameEvent.Type.DAMAGE, "", Math.round((lastHealth - health) * 10f), 0);
		}
		lastHealth = health;
		if (!player.isAlive()) {
			if (!deathReported) {
				recorder.event(GameEvent.Type.DEATH, "", 0, 0);
				deathReported = true;
			}
		} else {
			deathReported = false;
		}
	}

	private Context context(Minecraft mc, LocalPlayer player) {
		TargetKind kind = TargetKind.UNKNOWN;
		String target = "";
		int distance = 0;
		HitResult hit = mc.hitResult;
		if (hit != null) {
			distance = Buckets.distance(player.getEyePosition().distanceTo(hit.getLocation()));
			if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
				kind = TargetKind.BLOCK;
				target = id(BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(blockHit.getBlockPos()).getBlock()));
			} else if (hit instanceof EntityHitResult entityHit && hit.getType() == HitResult.Type.ENTITY) {
				kind = TargetKind.ENTITY;
				target = id(BuiltInRegistries.ENTITY_TYPE.getKey(entityHit.getEntity().getType()));
			} else {
				kind = TargetKind.NONE;
			}
		}
		String held = id(BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()));
		Screen current = mc.gui.screen();
		String screen = current == null ? "" : current.getClass().getSimpleName();
		int mode = mc.gameMode == null ? 0 : mc.gameMode.getPlayerMode().getId();
		return new Context(kind, target, distance, held, Buckets.health(player.getHealth(), player.getMaxHealth()),
			screen, containerNearby, mode);
	}

	private void scanOneLayer(Minecraft mc, LocalPlayer player) {
		BlockPos center = player.blockPosition();
		int y = center.getY() - SCAN_RADIUS + scanLayer;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS && !scanFound; dx++) {
			for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
				pos.set(center.getX() + dx, y, center.getZ() + dz);
				if (mc.level.hasChunkAt(pos) && isContainer(mc.level.getBlockState(pos).getBlock())) {
					scanFound = true;
					break;
				}
			}
		}
		scanLayer++;
		if (scanLayer >= SCAN_SIDE) {
			containerNearby = scanFound;
			scanFound = false;
			scanLayer = 0;
		}
	}

	static boolean isContainer(Block block) {
		return block instanceof ChestBlock || block instanceof BarrelBlock || block instanceof ShulkerBoxBlock
			|| block instanceof EnderChestBlock;
	}

	private static String id(Object identifier) {
		return identifier == null ? "" : identifier.toString();
	}

	private static float wrapDegrees(float degrees) {
		float d = degrees % 360f;
		if (d >= 180f) {
			d -= 360f;
		}
		if (d < -180f) {
			d += 360f;
		}
		return d;
	}
}
