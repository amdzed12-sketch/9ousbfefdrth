package dev.zmepe.client.client;

import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ZmepeModule;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A module that draws a movable box on the in-game HUD. Positions are stored by {@link HudManager}. */
abstract class HudModule extends ZmepeModule {
	private final int defaultX;
	private final int defaultY;

	protected HudModule(String id, String name, String description, int defaultX, int defaultY) {
		this(id, ModuleCategory.MISC, name, description, defaultX, defaultY);
	}

	protected HudModule(String id, ModuleCategory category, String name, String description, int defaultX, int defaultY) {
		super(id, category, name, description);
		this.defaultX = defaultX;
		this.defaultY = defaultY;
	}

	final int defaultX() {
		return defaultX;
	}

	final int defaultY() {
		return defaultY;
	}

	abstract int width(Font font);

	abstract int height(Font font);

	/** Draws the element with its top-left corner at (x, y). Must not change any state. */
	abstract void draw(GuiGraphicsExtractor g, Font font, int x, int y);

	/** Called once per rendered frame while the module is on and the HUD is drawn. */
	void onFrame() {
	}

	@Override
	protected void onEnable() {
	}

	@Override
	protected void onDisable() {
	}
}
