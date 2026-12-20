package dev.zmepe.client.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Lets the player drag HUD elements around. Positions are saved when a drag ends. */
final class HudEditScreen extends Screen {
	private final Screen parent;
	private final HudManager hud;
	private final ColorPicker picker = new ColorPicker();
	private HudModule dragging;
	private HudModule hovered;
	private int grabX;
	private int grabY;

	HudEditScreen(Screen parent, HudManager hud) {
		super(Messages.editHud());
		this.parent = parent;
		this.hud = hud;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.fill(0, 0, width, height, Theme.BACKDROP_LIGHT);

		hovered = dragging != null ? dragging : elementAt(mouseX, mouseY);
		hud.renderEditor(g, font, width, height, hovered);

		Component hint = Messages.editHint();
		g.text(font, hint, (width - font.width(hint)) / 2, 8, Theme.TEXT_DIM, false);
		picker.draw(g, font, width);
	}

	private HudModule elementAt(double mx, double my) {
		var elements = hud.elements();
		for (int i = elements.size() - 1; i >= 0; i--) {
			HudModule module = elements.get(i);
			int x = hud.x(module, font, width);
			int y = hud.y(module, font, height);
			if (mx >= x && mx < x + hud.width(module, font) && my >= y && my < y + hud.height(module, font)) {
				return module;
			}
		}
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0 && picker.mouseClicked(event.x(), event.y(), width, font)) {
			return true;
		}
		if (event.button() == 0) {
			HudModule module = elementAt(event.x(), event.y());
			if (module != null) {
				dragging = module;
				grabX = (int) event.x() - hud.x(module, font, width);
				grabY = (int) event.y() - hud.y(module, font, height);
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (picker.mouseDragged(event.x(), event.y(), width)) {
			return true;
		}
		if (dragging != null) {
			hud.move(dragging, (int) event.x() - grabX, (int) event.y() - grabY, font, width, height);
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	/** Scrolling over an element makes it bigger (up) or smaller (down). */
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		HudModule module = elementAt(mouseX, mouseY);
		if (module != null && scrollY != 0) {
			hud.scroll(module, scrollY > 0 ? 1 : -1);
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (picker.mouseReleased()) {
			return true;
		}
		if (dragging != null) {
			dragging = null;
			hud.commit();
			return true;
		}
		return super.mouseReleased(event);
	}
}
