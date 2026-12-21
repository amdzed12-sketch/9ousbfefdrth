package dev.zmepe.client.other;

import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ZmepeModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Port of V5's AutoFusionRepeat.
 *
 * While a container GUI is open, click "Repeat Previous Fusion" when present;
 * otherwise click "Fusion". This deliberately only interacts with visible menu
 * slots and does not issue commands or send custom packets.
 */
public final class AutoFusionRepeat extends ZmepeModule {
    public AutoFusionRepeat() {
        super("auto_fusion_repeat", ModuleCategory.MISC,
                "Auto Fusion Repeat",
                "Repeats the previous fusion, then starts the fusion when available.");
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }

    /** Called from END_CLIENT_TICK. */
    public void tick(Minecraft mc) {
        if (!isEnabled() || mc.player == null || mc.gameMode == null) return;
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?>)) return;

        var menu = mc.player.containerMenu;
        int repeatSlot = findNamedSlot(menu.slots, "Repeat Previous Fusion");
        int fusionSlot = findNamedSlot(menu.slots, "Fusion");
        int targetSlot = repeatSlot >= 0 ? repeatSlot : fusionSlot;
        if (targetSlot < 0) return;

        mc.gameMode.handleInventoryMouseClick(
                menu.containerId, targetSlot, 0, ClickType.PICKUP, mc.player);
    }

    private static int findNamedSlot(Iterable<Slot> slots, String expectedName) {
        for (Slot slot : slots) {
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) continue;
            String name = stack.getHoverName().getString();
            if (name.equals(expectedName) || name.contains(expectedName)) {
                return slot.index;
            }
        }
        return -1;
    }
}
