package dev.zmepe.client.farming;

import java.util.Collection;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

/** V5-compatible Hypixel loadout selector, using only the visible Loadouts menu. */
public final class FarmingLoadoutHandler {
    private static final int[] LOADOUT_MENU_SLOTS = {14, 15, 16, 23, 24, 25, 32, 33, 34, 41, 42, 43};
    private static final Pattern COOLDOWN = Pattern.compile("^Cooldown:\\s*(?:(\\d+)m\\s*)?(?:(\\d+)s)?$");

    private int currentSlot = -1;
    private int targetSlot = -1;
    private long lastOpenCommandTick = Long.MIN_VALUE;
    private int closeDelayTicks;
    private int postSwapTicks;
    private boolean waitingForClose;

    /** Returns true only once the requested loadout is active and the menu is closed. */
    public boolean select(Minecraft mc, int slot) {
        tick(mc);
        if (slot < 1 || slot > 12 || mc.player == null || mc.gameMode == null) return false;
        var options = FarmingServices.options();
        if (options.farmingLoadoutSlot == 1 && options.pestSpawningLoadoutSlot == 1
                && options.pestKillingLoadoutSlot == 1 && options.visitorLoadoutSlot == 1) return true;
        if (postSwapTicks > 0 || waitingForClose) return false;
        if (currentSlot == slot && targetSlot == -1) return true;

        targetSlot = slot;
        if (!isLoadoutsScreen(mc)) {
            long now = mc.level == null ? 0 : mc.level.getGameTime();
            if (lastOpenCommandTick == Long.MIN_VALUE || now - lastOpenCommandTick >= 80) {
                if (mc.getConnection() != null) {
                    mc.getConnection().sendCommand("loadouts");
                    lastOpenCommandTick = now;
                }
            }
            return false;
        }

        int menuSlot = LOADOUT_MENU_SLOTS[targetSlot - 1];
        var menu = mc.player.containerMenu;
        if (menuSlot >= menu.slots.size()) return false;
        Slot slotView = menu.slots.get(menuSlot);
        if (slotView == null) return false;

        mc.gameMode.handleContainerInput(menu.containerId, menuSlot, 0, ContainerInput.PICKUP, mc.player);
        currentSlot = targetSlot;
        targetSlot = -1;
        waitingForClose = true;
        closeDelayTicks = 5;
        return false;
    }

    /** Advance menu close and V5 post-swap delay. Safe to call once per client tick. */
    public void tick(Minecraft mc) {
        if (waitingForClose) {
            if (closeDelayTicks > 0) closeDelayTicks--;
            if (closeDelayTicks == 0) {
                if (isLoadoutsScreen(mc)) mc.gui.setScreen(null);
                waitingForClose = false;
                postSwapTicks = FarmingServices.delays().randomTicks(FarmingDelays.Action.POST_SWAP);
            }
            return;
        }
        if (postSwapTicks > 0) postSwapTicks--;
    }

    public void reset() {
        currentSlot = -1;
        targetSlot = -1;
        lastOpenCommandTick = Long.MIN_VALUE;
        closeDelayTicks = 0;
        postSwapTicks = 0;
        waitingForClose = false;
    }

    /** V5 chooses the pest-spawning loadout when the pest cooldown is at/below the configured threshold. */
    public static int activeFarmingSlot(Minecraft mc, int pestSpawnThresholdSeconds) {
        int cooldown = getPestCooldownSeconds(mc);
        var options = FarmingServices.options();
        return cooldown <= pestSpawnThresholdSeconds
                ? options.pestSpawningLoadoutSlot : options.farmingLoadoutSlot;
    }

    private static int getPestCooldownSeconds(Minecraft mc) {
        if (mc.getConnection() == null) return 0;
        Collection<PlayerInfo> players = mc.getConnection().getOnlinePlayers();
        boolean inPests = false;
        for (PlayerInfo info : players) {
            String line = info.getTabListDisplayName() == null
                    ? info.getProfile().name()
                    : info.getTabListDisplayName().getString();
            line = stripFormatting(line).trim();
            if (line.contains("Pests:")) {
                inPests = true;
                continue;
            }
            if (!inPests) continue;
            if (line.startsWith("Pest Traps:")) break;
            Matcher matcher = COOLDOWN.matcher(line);
            if (matcher.matches()) {
                int minutes = matcher.group(1) == null ? 0 : Integer.parseInt(matcher.group(1));
                int seconds = matcher.group(2) == null ? 0 : Integer.parseInt(matcher.group(2));
                return minutes * 60 + seconds;
            }
        }
        return 0;
    }

    private static String stripFormatting(String value) {
        return value.replaceAll("§[0-9A-FK-ORa-fk-or]", "");
    }

    private static boolean isLoadoutsScreen(Minecraft mc) {
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) return false;
        String title = stripFormatting(screen.getTitle().getString());
        return title.contains("(1/3) Loadouts");
    }
}
