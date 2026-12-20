package dev.zmepe.client.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Shows the 27 main inventory slots, with the 9 hotbar slots underneath. */
final class InventoryHud extends HudModule {
	private static final int SLOT = 18;
	private static final int COLUMNS = 9;
	private static final int MAIN_ROWS = 3;
	private static final int FIRST_MAIN_SLOT = 9;
	private static final int PAD = 3;
	private static final int GAP = 5;

	InventoryHud() {
		super("inventory_hud", Messages.INVENTORY_NAME, Messages.INVENTORY_DESCRIPTION, 6, 64);
	}

	@Override
	int width(Font font) {
		return PAD * 2 + COLUMNS * SLOT;
	}

	@Override
	int height(Font font) {
		return PAD * 2 + MAIN_ROWS * SLOT + GAP + SLOT;
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, int x, int y) {
		Draw.roundedFill(g, x, y, width(font), height(font), 4, HudStyle.background());
		// The line sits in the gap between the inventory rows and the hotbar, so the two parts are clearly separate.
		Draw.fadingLine(g, x + 4, y + PAD + MAIN_ROWS * SLOT + GAP / 2, width(font) - 8, HudStyle.rgb(), 0xCC);

		Inventory inventory = Minecraft.getInstance().player == null ? null : Minecraft.getInstance().player.getInventory();
		for (int row = 0; row < MAIN_ROWS; row++) {
			for (int col = 0; col < COLUMNS; col++) {
				drawSlot(g, font, inventory, FIRST_MAIN_SLOT + row * COLUMNS + col, x + PAD + col * SLOT, y + PAD + row * SLOT);
			}
		}
		int hotbarY = y + PAD + MAIN_ROWS * SLOT + GAP;
		for (int col = 0; col < COLUMNS; col++) {
			drawSlot(g, font, inventory, col, x + PAD + col * SLOT, hotbarY);
		}
	}

	private static void drawSlot(GuiGraphicsExtractor g, Font font, Inventory inventory, int index, int x, int y) {
		Draw.roundedFill(g, x + 1, y + 1, SLOT - 2, SLOT - 2, 2, HudStyle.cellBackground());
		if (inventory == null) {
			return;
		}
		ItemStack stack = inventory.getItem(index);
		if (stack.isEmpty()) {
			return;
		}
		g.item(stack, x + 1, y + 1);
		if (stack.getCount() > 1) {
			String count = String.valueOf(stack.getCount());
			g.text(font, count, x + SLOT - 1 - font.width(count), y + SLOT - 9, Theme.TEXT, true);
		}
	}
}
