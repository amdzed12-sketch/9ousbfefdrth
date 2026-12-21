package dev.zmepe.client.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ModuleManager;
import dev.zmepe.client.module.ZmepeModule;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Movable HUD panel showing elapsed time for each enabled module. */
final class SchedulerHud extends HudModule {
    private final ModuleManager modules;
    private final Map<String, Long> startedAt = new HashMap<>();
    private final Map<String, Long> accumulated = new HashMap<>();

    SchedulerHud(ModuleManager modules) {
        super("scheduler_hud", ModuleCategory.MISC, "Scheduler",
                "Shows how long each enabled macro/module has been running.", 6, 150);
        this.modules = modules;
    }

    void tick() {
        long now = System.nanoTime();
        for (ZmepeModule module : modules.all()) {
            String id = module.id();
            if (module.isEnabled()) {
                startedAt.putIfAbsent(id, now);
            } else {
                Long start = startedAt.remove(id);
                if (start != null) accumulated.merge(id, now - start, Long::sum);
            }
        }
    }

    boolean hasActiveModules() {
        return modules.all().stream().anyMatch(m -> !(m instanceof HudModule) && m.isEnabled());
    }

    private long elapsed(ZmepeModule module) {
        long total = accumulated.getOrDefault(module.id(), 0L);
        Long start = startedAt.get(module.id());
        if (start != null) total += System.nanoTime() - start;
        return total;
    }

    private List<ZmepeModule> visibleModules() {
        return modules.all().stream().filter(m -> !m.id().equals("scheduler_hud") && (m.isEnabled() || elapsed(m) > 0)).toList();
    }

    @Override
    int width(Font font) {
        int widest = font.width("Scheduler");
        for (ZmepeModule module : visibleModules()) {
            widest = Math.max(widest, font.width(module.name() + "  " + format(elapsed(module))));
        }
        return widest + 12;
    }

    @Override
    int height(Font font) {
        return 18 + Math.max(1, visibleModules().size()) * 12;
    }

    @Override
    void draw(GuiGraphicsExtractor g, Font font, int x, int y) {
        List<ZmepeModule> visible = visibleModules();
        int w = width(font), h = height(font);
        Draw.roundedFill(g, x, y, w, h, 4, HudStyle.background());
        g.text(font, "Scheduler", x + 6, y + 4, HudStyle.color(), true);
        int rowY = y + 17;
        if (visible.isEmpty()) {
            g.text(font, "No active macros", x + 6, rowY, Theme.TEXT_DIM, false);
            return;
        }
        for (ZmepeModule module : visible) {
            String line = module.name() + "  " + format(elapsed(module)) + (module.isEnabled() ? "  ON" : "  off");
            g.text(font, line, x + 6, rowY, module.isEnabled() ? Theme.TEXT : Theme.TEXT_DIM, false);
            rowY += 12;
        }
    }

    private static String format(long nanos) {
        long seconds = Math.max(0, nanos) / 1_000_000_000L;
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        return hours > 0 ? String.format("%d:%02d:%02d", hours, minutes, secs)
                : String.format("%02d:%02d", minutes, secs);
    }
}
