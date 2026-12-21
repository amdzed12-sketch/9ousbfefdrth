package dev.zmepe.client.client;

import java.util.List;
import java.util.function.BiConsumer;

import dev.zmepe.client.config.ZmepeConfig;
import dev.zmepe.client.util.HudScale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Draws the HUD modules and remembers where the player put them and how big they are. */
final class HudManager {
	private final List<HudModule> elements;
	private final ZmepeConfig config;
	private final Runnable save;

	HudManager(List<HudModule> elements, ZmepeConfig config, Runnable save) {
		this.elements = List.copyOf(elements);
		this.config = config;
		this.save = save;
	}

	List<HudModule> elements() {
		return elements;
	}

	int scalePercent(HudModule module) {
		Integer stored = config.hudScale.get(module.id());
		return stored == null ? HudScale.DEFAULT : HudScale.clamp(stored);
	}

	/** Width on screen, including the element's size setting. */
	int width(HudModule module, Font font) {
		return HudScale.scaled(module.width(font), scalePercent(module));
	}

	int height(HudModule module, Font font) {
		return HudScale.scaled(module.height(font), scalePercent(module));
	}

	/** One scroll notch over an element: up makes it bigger, down smaller. Saved right away. */
	void scroll(HudModule module, int direction) {
		config.hudScale.put(module.id(), HudScale.step(scalePercent(module), direction));
		save.run();
	}

	int x(HudModule module, Font font, int screenWidth) {
		int[] stored = config.hud.get(module.id());
		int x = stored != null && stored.length == 2 ? stored[0] : module.defaultX();
		return clamp(x, 0, screenWidth - width(module, font));
	}

	int y(HudModule module, Font font, int screenHeight) {
		int[] stored = config.hud.get(module.id());
		int y = stored != null && stored.length == 2 ? stored[1] : module.defaultY();
		return clamp(y, 0, screenHeight - height(module, font));
	}

	/** Moves an element in memory. Call {@link #commit()} when the drag ends to save it. */
	void move(HudModule module, int x, int y, Font font, int screenWidth, int screenHeight) {
		config.hud.put(module.id(), new int[] {
			clamp(x, 0, screenWidth - width(module, font)),
			clamp(y, 0, screenHeight - height(module, font))
		});
	}

	void commit() {
		save.run();
	}

	/** The in-game HUD: only modules that are switched on. */
	void render(GuiGraphicsExtractor g, Font font, int screenWidth, int screenHeight) {
		for (HudModule module : elements) {
			if (module.isEnabled() && (!(module instanceof SchedulerHud scheduler) || scheduler.hasActiveModules())) {
				module.onFrame();
				drawScaled(g, module, x(module, font, screenWidth), y(module, font, screenHeight),
					(dx, dy) -> module.draw(g, font, dx, dy));
			}
		}
	}

	/** The editor view: switched-off modules show as a faint outline with their name. */
	void renderEditor(GuiGraphicsExtractor g, Font font, int screenWidth, int screenHeight, HudModule highlighted) {
		for (HudModule module : elements) {
			int x = x(module, font, screenWidth);
			int y = y(module, font, screenHeight);
			if (module.isEnabled()) {
				drawScaled(g, module, x, y, (dx, dy) -> module.draw(g, font, dx, dy));
			} else {
				drawScaled(g, module, x, y, (dx, dy) -> {
					g.fill(dx, dy, dx + module.width(font), dy + module.height(font), Theme.HUD_BACKGROUND);
					g.text(font, Messages.disabledHint(module.name()), dx + 5, dy + 4, Theme.TEXT_FAINT, false);
				});
			}
			g.outline(x - 1, y - 1, width(module, font) + 2, height(module, font) + 2,
				module == highlighted ? HudStyle.color() : Theme.TEXT_FAINT);
		}
	}

	/** Runs {@code body} with the element's top-left corner at (x, y), scaled to its size setting. */
	private void drawScaled(GuiGraphicsExtractor g, HudModule module, int x, int y, BiConsumer<Integer, Integer> body) {
		int percent = scalePercent(module);
		if (percent == HudScale.DEFAULT) {
			body.accept(x, y);
			return;
		}
		float scale = percent / 100f;
		g.pose().pushMatrix();
		g.pose().translate((float) x, (float) y);
		g.pose().scale(scale, scale);
		body.accept(0, 0);
		g.pose().popMatrix();
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(Math.max(min, max), value));
	}
}
