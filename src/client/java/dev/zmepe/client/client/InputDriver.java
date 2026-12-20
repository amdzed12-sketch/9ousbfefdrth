package dev.zmepe.client.client;

import dev.zmepe.client.analyser.Controls;
import dev.zmepe.client.autopilot.Action;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * Presses the game's own control keys and turns the player, the way a keyboard and mouse would. It remembers which
 * keys it pressed and always lets them go again. It never releases keys the owner is holding.
 */
final class InputDriver {
	private int held;

	void apply(Minecraft mc, Action action) {
		set(mc.options.keyUp, Controls.FORWARD, action.controls());
		set(mc.options.keyDown, Controls.BACK, action.controls());
		set(mc.options.keyLeft, Controls.LEFT, action.controls());
		set(mc.options.keyRight, Controls.RIGHT, action.controls());
		set(mc.options.keyJump, Controls.JUMP, action.controls());
		set(mc.options.keyShift, Controls.SNEAK, action.controls());
		set(mc.options.keySprint, Controls.SPRINT, action.controls());
		set(mc.options.keyAttack, Controls.ATTACK, action.controls());
		set(mc.options.keyUse, Controls.USE, action.controls());

		LocalPlayer player = mc.player;
		if (player != null) {
			player.setYRot(player.getYRot() + action.yawStep());
			player.setXRot(Mth.clamp(player.getXRot() + action.pitchStep(), -90f, 90f));
			Inventory inventory = player.getInventory();
			int slot = action.hotbarSlot();
			if (slot >= 0 && slot < 9 && inventory.getSelectedSlot() != slot) {
				inventory.setSelectedSlot(slot);
			}
		}
	}

	/** Lets go of every key this driver pressed. Safe to call any number of times. */
	void releaseAll(Minecraft mc) {
		if (held == 0) {
			return;
		}
		release(mc.options.keyUp, Controls.FORWARD);
		release(mc.options.keyDown, Controls.BACK);
		release(mc.options.keyLeft, Controls.LEFT);
		release(mc.options.keyRight, Controls.RIGHT);
		release(mc.options.keyJump, Controls.JUMP);
		release(mc.options.keyShift, Controls.SNEAK);
		release(mc.options.keySprint, Controls.SPRINT);
		release(mc.options.keyAttack, Controls.ATTACK);
		release(mc.options.keyUse, Controls.USE);
		held = 0;
	}

	private void set(KeyMapping key, int bit, int controls) {
		if ((controls & bit) != 0) {
			key.setDown(true);
			held |= bit;
		} else if ((held & bit) != 0) {
			key.setDown(false);
			held &= ~bit;
		}
	}

	private void release(KeyMapping key, int bit) {
		if ((held & bit) != 0) {
			key.setDown(false);
		}
	}
}
