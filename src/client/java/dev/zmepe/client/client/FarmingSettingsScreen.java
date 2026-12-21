package dev.zmepe.client.client;

import dev.zmepe.client.config.FarmingOptions;
import dev.zmepe.client.farming.FarmingServices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Compact in-menu editor for shared farming, rewarp, and loadout settings. */
final class FarmingSettingsScreen extends Screen {
    private static final int WIDTH = 420;
    private static final int HEIGHT = 310;
    private static final int ROW_HEIGHT = 20;
    private static final int HEADER = 38;

    private final Screen parent;
    private int px;
    private int py;
    private int pw;
    private int ph;

    FarmingSettingsScreen(Screen parent) {
        super(Component.literal("Farming Settings"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        layout();
    }

    private void layout() {
        pw = Math.min(WIDTH, width - 20);
        ph = Math.min(HEIGHT, height - 20);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
    }

    private int rowY(int index) {
        return py + HEADER + 4 + index * ROW_HEIGHT;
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
        g.text(font, "Farming Settings", px + 14, py + 13, Theme.ACCENT, false);
        g.text(font, "Shared by all farming macros", px + pw - 160, py + 13, Theme.TEXT_FAINT, false);
        g.fill(px + 1, py + HEADER - 1, px + pw - 1, py + HEADER, Theme.DIVIDER);

        FarmingOptions o = FarmingServices.options();
        drawToggle(g, mouseX, mouseY, 0, "Garden Rewarp", o.rewarpEnabled);
        drawAction(g, mouseX, mouseY, 1, "Rewarp Start (Garden arrival)", "Set here");
        drawAction(g, mouseX, mouseY, 2, "Rewarp End (farm endpoint)", "Set here");
        drawStepper(g, mouseX, mouseY, 3, "Rewarp Trigger Radius", String.format(java.util.Locale.ROOT, "%.1f blocks", o.rewarpTriggerRadius));
        drawToggle(g, mouseX, mouseY, 4, "Use Squeaky Mousemat", o.useMousemat);
        drawToggle(g, mouseX, mouseY, 5, "Use Sprayonator While Farming", o.useSprayonator);
        drawToggle(g, mouseX, mouseY, 6, "Kill Nearby Pests While Farming", o.killNearbyPests);
        drawStepper(g, mouseX, mouseY, 7, "Farming Loadout Slot", Integer.toString(o.farmingLoadoutSlot));
        drawStepper(g, mouseX, mouseY, 8, "Pest Spawning Loadout Slot", Integer.toString(o.pestSpawningLoadoutSlot));
        drawStepper(g, mouseX, mouseY, 9, "Pest Killing Loadout Slot", Integer.toString(o.pestKillingLoadoutSlot));
        drawStepper(g, mouseX, mouseY, 10, "Visitor Loadout Slot", Integer.toString(o.visitorLoadoutSlot));
        drawStepper(g, mouseX, mouseY, 11, "Pest Spawn Swap Cooldown", o.pestSpawnSwapCooldown + " seconds");

        g.text(font, "Set Start where /warp garden returns you; set End at the farm's rewarp edge.",
                px + 12, py + ph - 14, Theme.TEXT_FAINT, false);
    }

    private void drawToggle(GuiGraphicsExtractor g, int mx, int my, int index, String label, boolean value) {
        int y = rowY(index);
        drawRow(g, mx, my, y, label);
        drawButton(g, mx, my, px + pw - 78, y + 1, 66, 17, value ? "ON" : "OFF", value);
    }

    private void drawAction(GuiGraphicsExtractor g, int mx, int my, int index, String label, String action) {
        int y = rowY(index);
        drawRow(g, mx, my, y, label);
        drawButton(g, mx, my, px + pw - 78, y + 1, 66, 17, action, false);
    }

    private void drawStepper(GuiGraphicsExtractor g, int mx, int my, int index, String label, String value) {
        int y = rowY(index);
        drawRow(g, mx, my, y, label);
        int right = px + pw - 12;
        drawButton(g, mx, my, right - 88, y + 1, 20, 17, "-", false);
        g.text(font, value, right - 64 - font.width(value) / 2, y + 5, Theme.TEXT, false);
        drawButton(g, mx, my, right - 20, y + 1, 20, 17, "+", false);
    }

    private void drawRow(GuiGraphicsExtractor g, int mx, int my, int y, String label) {
        boolean hovered = inside(mx, my, px + 8, y, pw - 16, ROW_HEIGHT);
        g.fill(px + 8, y, px + pw - 8, y + ROW_HEIGHT, hovered ? Theme.HOVER : Theme.SIDEBAR);
        g.text(font, label, px + 14, y + 6, Theme.TEXT, false);
    }

    private void drawButton(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean active) {
        boolean hovered = inside(mx, my, x, y, w, h);
        int background = active ? Theme.SELECTED : hovered ? Theme.HOVER : Theme.PANEL;
        g.fill(x, y, x + w, y + h, background);
        g.outline(x, y, w, h, active ? Theme.ACCENT : hovered ? Theme.TEXT_DIM : Theme.BORDER);
        g.text(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2,
                active ? Theme.ACCENT : Theme.TEXT_DIM, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        double mx = event.x();
        double my = event.y();
        FarmingOptions o = FarmingServices.options();

        if (hitToggle(mx, my, 0)) {
            if (!o.rewarpEnabled && (o.rewarpStart == null || o.rewarpEnd == null)) {
                message("Set both Rewarp Start and Rewarp End before enabling Garden Rewarp.");
                return true;
            }
            o.rewarpEnabled = !o.rewarpEnabled;
            save();
            return true;
        }
        if (hitAction(mx, my, 1)) return savePoint(true);
        if (hitAction(mx, my, 2)) return savePoint(false);
        if (hitStepper(mx, my, 3)) {
            o.rewarpTriggerRadius = clamp(o.rewarpTriggerRadius + stepDirection(mx), 0.5, 5.0);
            save();
            return true;
        }
        if (hitToggle(mx, my, 4)) { o.useMousemat = !o.useMousemat; save(); return true; }
        if (hitToggle(mx, my, 5)) { o.useSprayonator = !o.useSprayonator; save(); return true; }
        if (hitToggle(mx, my, 6)) { o.killNearbyPests = !o.killNearbyPests; save(); return true; }
        if (hitStepper(mx, my, 7)) { o.farmingLoadoutSlot = clamp(o.farmingLoadoutSlot + stepDirection(mx), 1, 12); save(); return true; }
        if (hitStepper(mx, my, 8)) { o.pestSpawningLoadoutSlot = clamp(o.pestSpawningLoadoutSlot + stepDirection(mx), 1, 12); save(); return true; }
        if (hitStepper(mx, my, 9)) { o.pestKillingLoadoutSlot = clamp(o.pestKillingLoadoutSlot + stepDirection(mx), 1, 12); save(); return true; }
        if (hitStepper(mx, my, 10)) { o.visitorLoadoutSlot = clamp(o.visitorLoadoutSlot + stepDirection(mx), 1, 12); save(); return true; }
        if (hitStepper(mx, my, 11)) { o.pestSpawnSwapCooldown = clamp(o.pestSpawnSwapCooldown + stepDirection(mx) * 5, 0, 300); save(); return true; }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean savePoint(boolean start) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            message("Join the Garden before saving a rewarp point.");
            return true;
        }
        FarmingOptions options = FarmingServices.options();
        FarmingOptions.Point point = new FarmingOptions.Point(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        if (start) options.rewarpStart = point;
        else options.rewarpEnd = point;
        save();
        message(start ? "Rewarp Start saved at your current position." : "Rewarp End saved at your current position.");
        return true;
    }

    private boolean hitToggle(double x, double y, int row) {
        return inside(x, y, px + pw - 78, rowY(row) + 1, 66, 17);
    }

    private boolean hitAction(double x, double y, int row) {
        return hitToggle(x, y, row);
    }

    private boolean hitStepper(double x, double y, int row) {
        return inside(x, y, px + pw - 100, rowY(row), 90, ROW_HEIGHT);
    }

    private int stepDirection(double x) {
        return x < px + pw - 56 ? -1 : 1;
    }

    private void save() {
        FarmingServices.options().sanitise();
        FarmingServices.save();
    }

    private void message(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal("§b[zmepe] §f" + text));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
    }
}
