package dev.zmepe.client.client;

import java.util.List;

import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ModuleManager;
import dev.zmepe.client.module.ZmepeModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** The zmepeClient menu: a category list on the left, the modules of that category on the right. */
final class ZmepeScreen extends Screen {
	private static final int MAX_WIDTH = 420;
	private static final int MAX_HEIGHT = 250;
	private static final int HEADER = 34;
	private static final int SIDEBAR_WIDTH = 108;
	private static final int ITEM_HEIGHT = 20;
	private static final int ROW_HEIGHT = 40;
	private static final int PAD = 12;
	private static final int BUTTON_X = 6;
	private static final int BUTTON_Y = 6;
	private static final int BUTTON_HEIGHT = 16;

	private final ModuleManager modules;
	private final HudManager hud;
	private final ModuleKeys keys;
	private ZmepeModule listening;
	private ModuleCategory selected = ModuleCategory.values()[0];

	private int px;
	private int py;
	private int pw;
	private int ph;

	ZmepeScreen(ModuleManager modules, HudManager hud, ModuleKeys keys) {
		super(Messages.screenTitle());
		this.modules = modules;
		this.hud = hud;
		this.keys = keys;
	}

	@Override
	protected void init() {
		layout();
		for (ZmepeModule module : modules.all()) {
			if (module instanceof Learnable learnable) {
				learnable.refreshPercent();
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private void layout() {
		pw = Math.min(MAX_WIDTH, width - 20);
		ph = Math.min(MAX_HEIGHT, height - 20);
		px = (width - pw) / 2;
		py = (height - ph) / 2;
	}

	private int sidebarItemY(int index) {
		return py + HEADER + 10 + index * (ITEM_HEIGHT + 2);
	}

	private int contentX() {
		return px + SIDEBAR_WIDTH + PAD;
	}

	private int rowY(int index) {
		return py + HEADER + 34 + index * (ROW_HEIGHT + 4);
	}

	private List<ZmepeModule> modulesOfSelected() {
		return modules.all().stream().filter(m -> m.category() == selected).toList();
	}

	private static final int PILL_HEIGHT = 12;

	private int pillWidth(Learnable learnable) {
		return font.width(Messages.learnPill(learnable.learnPercent())) + 12;
	}

	private int pillX(Learnable learnable, int right) {
		return right - 10 - 26 - 8 - pillWidth(learnable);
	}

	private static int pillY(int rowY) {
		return rowY + 6;
	}

	// Smoothness slider (Dirt Mine): label and track on the row's second line, left of the switch.
	private static final int SLIDER_W = 56;
	private DirtMineModule dragging;

	private int sliderTrackX(int right) {
		return right - 10 - 26 - 8 - SLIDER_W;
	}

	private int sliderLabelX(int right) {
		return sliderTrackX(right) - 6 - font.width(Messages.smoothLabel(100));
	}

	private static int sliderTrackY(int rowY) {
		return rowY + 26;
	}

	private boolean overSlider(double mx, double my, int right, int rowY) {
		return inside(mx, my, sliderTrackX(right) - 3, sliderTrackY(rowY) - 5, SLIDER_W + 6, 14);
	}

	private void setSliderFromMouse(DirtMineModule module, double mx, int right) {
		double t = (mx - sliderTrackX(right)) / SLIDER_W;
		module.setSmoothness((int) Math.round(Math.max(0.0, Math.min(1.0, t)) * 100));
	}

	private static boolean inside(double x, double y, int left, int top, int w, int h) {
		return x >= left && x < left + w && y >= top && y < top + h;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		layout();

		g.fill(0, 0, width, height, Theme.BACKDROP);
		g.fill(px, py, px + pw, py + ph, Theme.PANEL);
		g.outline(px, py, pw, ph, Theme.BORDER);

		drawEditButton(g, mouseX, mouseY);
		drawHeader(g);
		drawSidebar(g, mouseX, mouseY);
		drawContent(g, mouseX, mouseY);
	}

	private int editButtonWidth() {
		return font.width(Messages.editHud()) + 16;
	}

	private void drawEditButton(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int w = editButtonWidth();
		boolean hovered = inside(mouseX, mouseY, BUTTON_X, BUTTON_Y, w, BUTTON_HEIGHT);
		g.fill(BUTTON_X, BUTTON_Y, BUTTON_X + w, BUTTON_Y + BUTTON_HEIGHT, hovered ? Theme.SELECTED : Theme.PANEL);
		g.outline(BUTTON_X, BUTTON_Y, w, BUTTON_HEIGHT, hovered ? Theme.ACCENT : Theme.BORDER);
		g.text(font, Messages.editHud(), BUTTON_X + 8, BUTTON_Y + (BUTTON_HEIGHT - 8) / 2,
			hovered ? Theme.ACCENT : Theme.TEXT_DIM, false);
	}

	private void drawHeader(GuiGraphicsExtractor g) {
		Moon.crescent(g, px + 20, py + HEADER / 2, 8, Theme.ACCENT);
		g.text(font, Messages.screenTitle(), px + 36, py + (HEADER - 8) / 2, Theme.TEXT, false);
		Component hint = Messages.menuHint();
		g.text(font, hint, px + pw - PAD - font.width(hint), py + (HEADER - 8) / 2, Theme.TEXT_FAINT, false);
		g.fill(px, py + HEADER, px + pw, py + HEADER + 1, Theme.DIVIDER);
	}

	private void drawSidebar(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.fill(px + 1, py + HEADER + 1, px + SIDEBAR_WIDTH, py + ph - 1, Theme.SIDEBAR);
		g.fill(px + SIDEBAR_WIDTH, py + HEADER + 1, px + SIDEBAR_WIDTH + 1, py + ph - 1, Theme.DIVIDER);

		ModuleCategory[] categories = ModuleCategory.values();
		for (int i = 0; i < categories.length; i++) {
			int y = sidebarItemY(i);
			boolean isSelected = categories[i] == selected;
			boolean hovered = inside(mouseX, mouseY, px + 6, y, SIDEBAR_WIDTH - 12, ITEM_HEIGHT);
			if (isSelected) {
				g.fill(px + 6, y, px + SIDEBAR_WIDTH - 6, y + ITEM_HEIGHT, Theme.SELECTED);
				g.fill(px + 6, y + 3, px + 8, y + ITEM_HEIGHT - 3, Theme.ACCENT);
			} else if (hovered) {
				g.fill(px + 6, y, px + SIDEBAR_WIDTH - 6, y + ITEM_HEIGHT, Theme.HOVER);
			}
			int color = isSelected ? Theme.TEXT : hovered ? Theme.ACCENT : Theme.TEXT_DIM;
			g.text(font, categories[i].displayName(), px + 18, y + (ITEM_HEIGHT - 8) / 2, color, false);
		}
	}

	private void drawContent(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int x = contentX();
		int right = px + pw - PAD;
		List<ZmepeModule> list = modulesOfSelected();

		g.text(font, selected.displayName(), x, py + HEADER + 12, Theme.ACCENT, false);
		Component count = Messages.categoryCount(list.size());
		g.text(font, count, right - font.width(count), py + HEADER + 12, Theme.TEXT_FAINT, false);

		if (list.isEmpty()) {
			drawEmptyState(g, x, right);
			return;
		}
		for (int i = 0; i < list.size(); i++) {
			drawRow(g, list.get(i), x, right, rowY(i), mouseX, mouseY);
		}
	}

	private void drawEmptyState(GuiGraphicsExtractor g, int left, int right) {
		int cx = (left + right) / 2;
		int cy = py + HEADER + (ph - HEADER) / 2 - 4;
		Moon.stars(g, cx, cy, 6, Theme.STAR);
		Moon.crescent(g, cx, cy, 16, Theme.SWITCH_OFF);
		Component title = Messages.emptyTitle();
		Component hint = Messages.emptyHint(selected.displayName());
		g.text(font, title, cx - font.width(title) / 2, cy + 26, Theme.TEXT_DIM, false);
		g.text(font, hint, cx - font.width(hint) / 2, cy + 40, Theme.TEXT_FAINT, false);
	}

	private void drawRow(GuiGraphicsExtractor g, ZmepeModule module, int left, int right, int y, int mouseX, int mouseY) {
		boolean hovered = inside(mouseX, mouseY, left, y, right - left, ROW_HEIGHT);
		g.fill(left, y, right, y + ROW_HEIGHT, hovered ? Theme.HOVER : Theme.SIDEBAR);
		int textRight = module instanceof DirtMineModule ? sliderLabelX(right) - 8 : right - 10 - 26 - 8;
		g.text(font, module.name(), left + 10, y + 8, Theme.TEXT, false);
		boolean waiting = module == listening;
		String keyText = waiting ? Messages.pressAKey() : keys.keyText(module.id());
		if (!keyText.isEmpty()) {
			String tag = waiting ? keyText : "[" + keyText + "]";
			g.text(font, tag, left + 10 + font.width(module.name()) + 8, y + 8, waiting ? Theme.ACCENT : Theme.TEXT_DIM, false);
		}
		g.text(font, font.plainSubstrByWidth(module.description(), Math.max(10, textRight - (left + 10))), left + 10, y + 23,
			Theme.TEXT_DIM, false);

		if (module instanceof DirtMineModule dirt) {
			int tx = sliderTrackX(right);
			int ty = sliderTrackY(y);
			int filled = SLIDER_W * dirt.smoothness() / 100;
			g.text(font, Messages.smoothLabel(dirt.smoothness()), sliderLabelX(right), ty - 3, Theme.TEXT_DIM, false);
			g.fill(tx, ty, tx + SLIDER_W, ty + 3, Theme.SWITCH_OFF);
			g.fill(tx, ty, tx + filled, ty + 3, Theme.SWITCH_ON);
			g.fill(tx + filled - 2, ty - 3, tx + filled + 2, ty + 6, Theme.KNOB);
		}
		int sw = 26;
		int sh = 12;
		int sx = right - 10 - sw;
		int sy = y + (ROW_HEIGHT - sh) / 2;
		if (module instanceof Learnable learnable) {
			int px0 = pillX(learnable, right);
			int pw0 = pillWidth(learnable);
			boolean learning = learnable.isLearning();
			boolean over = inside(mouseX, mouseY, px0, pillY(y), pw0, PILL_HEIGHT);
			Draw.roundedFill(g, px0, pillY(y), pw0, PILL_HEIGHT, 3, learning ? Theme.SWITCH_ON : over ? Theme.SELECTED : Theme.SWITCH_OFF);
			g.text(font, Messages.learnPill(learnable.learnPercent()), px0 + 6, pillY(y) + (PILL_HEIGHT - 8) / 2 + 1,
				learning ? Theme.KNOB : over ? Theme.ACCENT : Theme.TEXT_DIM, false);
		}
		boolean on = module.isEnabled();
		g.fill(sx, sy, sx + sw, sy + sh, on ? Theme.SWITCH_ON : Theme.SWITCH_OFF);
		int knob = sh - 4;
		int kx = on ? sx + sw - knob - 2 : sx + 2;
		g.fill(kx, sy + 2, kx + knob, sy + 2 + knob, Theme.KNOB);
	}

	/** While a row waits for a key: Esc cancels, Backspace or Delete removes the key, any other key is bound. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (listening != null) {
			int key = event.key();
			if (key == GLFW.GLFW_KEY_ESCAPE) {
				// cancel, bind nothing
			} else if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
				keys.bind(minecraft, listening.id(), InputConstants.UNKNOWN.getValue());
			} else {
				keys.bind(minecraft, listening.id(), key);
			}
			listening = null;
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (dragging != null) {
			setSliderFromMouse(dragging, event.x(), px + pw - PAD);
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging != null) {
			dragging.saveSmoothness();
			dragging = null;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (listening != null) {
			listening = null;
			return true;
		}
		if (event.button() == 1) {
			List<ZmepeModule> list = modulesOfSelected();
			int left = contentX();
			int right = px + pw - PAD;
			for (int i = 0; i < list.size(); i++) {
				if (inside(event.x(), event.y(), left, rowY(i), right - left, ROW_HEIGHT)) {
					listening = list.get(i);
					return true;
				}
			}
		}
		if (event.button() == 0) {
			double mx = event.x();
			double my = event.y();

			List<ZmepeModule> rows = modulesOfSelected();
			for (int i = 0; i < rows.size(); i++) {
				if (rows.get(i) instanceof DirtMineModule dirt && overSlider(mx, my, px + pw - PAD, rowY(i))) {
					dragging = dirt;
					setSliderFromMouse(dirt, mx, px + pw - PAD);
					return true;
				}
			}

			if (inside(mx, my, BUTTON_X, BUTTON_Y, editButtonWidth(), BUTTON_HEIGHT)) {
				minecraft.gui.setScreen(new HudEditScreen(this, hud));
				return true;
			}

			ModuleCategory[] categories = ModuleCategory.values();
			for (int i = 0; i < categories.length; i++) {
				if (inside(mx, my, px + 6, sidebarItemY(i), SIDEBAR_WIDTH - 12, ITEM_HEIGHT)) {
					selected = categories[i];
					return true;
				}
			}

			List<ZmepeModule> list = modulesOfSelected();
			int left = contentX();
			int right = px + pw - PAD;
			for (int i = 0; i < list.size(); i++) {
				if (list.get(i) instanceof Learnable learnable
					&& inside(mx, my, pillX(learnable, right), pillY(rowY(i)), pillWidth(learnable), PILL_HEIGHT)) {
					learnable.toggleLearning();
					return true;
				}
				if (inside(mx, my, left, rowY(i), right - left, ROW_HEIGHT)) {
					modules.setEnabled(list.get(i).id(), !list.get(i).isEnabled());
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}
}
