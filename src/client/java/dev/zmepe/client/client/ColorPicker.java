package dev.zmepe.client.client;

import dev.zmepe.client.config.HudStyleOptions;
import dev.zmepe.client.util.HsvColor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The colour wheel in the HUD editor: a small round button that opens a wheel (hue and saturation), a brightness
 * strip and a Reset button. It recolours the in-game HUD live and saves when the mouse is released.
 */
final class ColorPicker {
	private static final int BUTTON = 14;
	private static final int BUTTON_MARGIN = 8;
	private static final int PANEL_W = 108;
	private static final int PANEL_H = 128;
	private static final int RADIUS = 40;
	private static final int CELL = 2;
	private static final int STRIP_W = 88;
	private static final int STRIP_H = 8;

	private enum Grab {
		NONE, WHEEL, STRIP
	}

	private boolean open;
	private Grab grab = Grab.NONE;
	private float hue;
	private float sat;
	private float val = 1f;

	private int buttonX(int screenWidth) {
		return screenWidth - BUTTON - BUTTON_MARGIN;
	}

	private int buttonY() {
		return BUTTON_MARGIN;
	}

	private int panelX(int screenWidth) {
		return screenWidth - PANEL_W - BUTTON_MARGIN;
	}

	private int panelY() {
		return BUTTON_MARGIN + BUTTON + 6;
	}

	private int wheelCx(int screenWidth) {
		return panelX(screenWidth) + PANEL_W / 2;
	}

	private int wheelCy() {
		return panelY() + 8 + RADIUS;
	}

	private int stripX(int screenWidth) {
		return panelX(screenWidth) + (PANEL_W - STRIP_W) / 2;
	}

	private int stripY() {
		return wheelCy() + RADIUS + 8;
	}

	private int resetY() {
		return stripY() + STRIP_H + 6;
	}

	private void loadCurrent() {
		float[] hsv = HsvColor.fromRgb(HudStyle.baseRgb());
		hue = hsv[0];
		sat = hsv[1];
		val = hsv[2];
	}

	private void apply() {
		HudStyle.setRgb(HsvColor.toRgb(hue, sat, val));
	}

	private static boolean inside(double x, double y, int left, int top, int w, int h) {
		return x >= left && x < left + w && y >= top && y < top + h;
	}

	void draw(GuiGraphicsExtractor g, Font font, int screenWidth) {
		drawButton(g, screenWidth);
		if (!open) {
			return;
		}
		int px = panelX(screenWidth);
		int py = panelY();
		g.fill(px, py, px + PANEL_W, py + PANEL_H, Theme.PANEL);
		g.outline(px, py, PANEL_W, PANEL_H, Theme.BORDER);

		int cx = wheelCx(screenWidth);
		int cy = wheelCy();
		for (int dy = -RADIUS; dy < RADIUS; dy += CELL) {
			for (int dx = -RADIUS; dx < RADIUS; dx += CELL) {
				float[] hs = HsvColor.wheelToHs(dx + CELL / 2.0, dy + CELL / 2.0, RADIUS);
				if (hs != null) {
					g.fill(cx + dx, cy + dy, cx + dx + CELL, cy + dy + CELL, 0xFF000000 | HsvColor.toRgb(hs[0], hs[1], val));
				}
			}
		}
		double[] marker = HsvColor.hsToWheel(hue, sat, RADIUS);
		g.outline(cx + (int) Math.round(marker[0]) - 2, cy + (int) Math.round(marker[1]) - 2, 5, 5, 0xFFFFFFFF);

		int sx = stripX(screenWidth);
		int sy = stripY();
		for (int i = 0; i < STRIP_W; i++) {
			g.fill(sx + i, sy, sx + i + 1, sy + STRIP_H, 0xFF000000 | HsvColor.toRgb(hue, sat, i / (float) (STRIP_W - 1)));
		}
		int markerX = sx + Math.round(val * (STRIP_W - 1));
		g.outline(markerX - 1, sy - 1, 3, STRIP_H + 2, 0xFFFFFFFF);

		int ry = resetY();
		g.outline(px + 10, ry, 8, 8, Theme.TEXT_DIM);
		if (HudStyle.rgbMode()) {
			g.fill(px + 12, ry + 2, px + 16, ry + 6, HudStyle.color());
		}
		g.text(font, Messages.rgbLabel(), px + 22, ry, Theme.TEXT_DIM, false);
		String reset = Messages.reset();
		g.text(font, reset, px + PANEL_W - 10 - font.width(reset), ry, Theme.TEXT_DIM, false);
	}

	/** A tiny wheel as the button, so it is clear what it does. */
	private void drawButton(GuiGraphicsExtractor g, int screenWidth) {
		int bx = buttonX(screenWidth);
		int by = buttonY();
		double r = BUTTON / 2.0;
		for (int y = 0; y < BUTTON; y += 2) {
			for (int x = 0; x < BUTTON; x += 2) {
				float[] hs = HsvColor.wheelToHs(x + 1 - r, y + 1 - r, r);
				if (hs != null) {
					g.fill(bx + x, by + y, bx + x + 2, by + y + 2, 0xFF000000 | HsvColor.toRgb(hs[0], 1f, 1f));
				}
			}
		}
		if (open) {
			g.outline(bx - 1, by - 1, BUTTON + 2, BUTTON + 2, HudStyle.color());
		}
	}

	/** Returns true when the click was used. */
	boolean mouseClicked(double mx, double my, int screenWidth, Font font) {
		if (inside(mx, my, buttonX(screenWidth), buttonY(), BUTTON, BUTTON)) {
			open = !open;
			if (open) {
				loadCurrent();
			}
			return true;
		}
		if (!open) {
			return false;
		}
		int px = panelX(screenWidth);
		if (!inside(mx, my, px, panelY(), PANEL_W, PANEL_H)) {
			return false;
		}
		int dx = (int) mx - wheelCx(screenWidth);
		int dy = (int) my - wheelCy();
		if (HsvColor.wheelToHs(dx, dy, RADIUS) != null) {
			grab = Grab.WHEEL;
			update(mx, my, screenWidth);
		} else if (inside(mx, my, stripX(screenWidth) - 2, stripY() - 2, STRIP_W + 4, STRIP_H + 4)) {
			grab = Grab.STRIP;
			update(mx, my, screenWidth);
		} else if (my >= resetY() - 2) {
			if (mx < px + PANEL_W / 2) {
				HudStyle.setRgbMode(!HudStyle.rgbMode());
			} else {
				HudStyle.setRgb(HudStyleOptions.DEFAULT_COLOR);
				loadCurrent();
			}
			HudStyle.commit();
		}
		return true;
	}

	boolean mouseDragged(double mx, double my, int screenWidth) {
		if (grab == Grab.NONE) {
			return false;
		}
		update(mx, my, screenWidth);
		return true;
	}

	boolean mouseReleased() {
		if (grab == Grab.NONE) {
			return false;
		}
		grab = Grab.NONE;
		HudStyle.commit();
		return true;
	}

	private void update(double mx, double my, int screenWidth) {
		if (grab == Grab.WHEEL) {
			double dx = mx - wheelCx(screenWidth);
			double dy = my - wheelCy();
			double dist = Math.sqrt(dx * dx + dy * dy);
			if (dist > RADIUS) {
				// Keep the pointer on the edge while dragging outside the wheel.
				dx = dx / dist * RADIUS;
				dy = dy / dist * RADIUS;
			}
			float[] hs = HsvColor.wheelToHs(dx, dy, RADIUS);
			if (hs != null) {
				hue = hs[0];
				sat = hs[1];
			}
		} else if (grab == Grab.STRIP) {
			val = (float) Math.max(0.0, Math.min(1.0, (mx - stripX(screenWidth)) / (STRIP_W - 1)));
		}
		apply();
	}
}
