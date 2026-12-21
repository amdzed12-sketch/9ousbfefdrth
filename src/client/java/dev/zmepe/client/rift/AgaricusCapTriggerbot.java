package dev.zmepe.client.rift;

import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ZmepeModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Port of V5's Agaricus Cap Triggerbot. */
public final class AgaricusCapTriggerbot extends ZmepeModule {
    private long clickReadyAt;

    public AgaricusCapTriggerbot() {
        super("agaricus_cap_triggerbot", ModuleCategory.RIFT,
                "Agaricus Cap Triggerbot",
                "Clicks targeted Agaricus Caps while holding a Wand of Farming in The Rift.");
    }

    @Override
    protected void onEnable() {
        clickReadyAt = 0L;
    }

    @Override
    protected void onDisable() {
        clickReadyAt = 0L;
    }

    /** Called from END_CLIENT_TICK. */
    public void tick(Minecraft mc) {
        if (!isEnabled() || mc.player == null || mc.level == null || mc.gameMode == null) return;
        if (System.currentTimeMillis() < clickReadyAt || !isInRift(mc)) return;
        if (!mc.player.getMainHandItem().getHoverName().getString().contains("Wand of Farming")) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        if (!mc.level.getBlockState(hit.getBlockPos()).is(Blocks.RED_MUSHROOM)) return;

        // Use the ordinary client block-breaking interaction, just like a left click.
        mc.gameMode.startDestroyBlock(hit.getBlockPos(), hit.getDirection());
        mc.gameMode.stopDestroyBlock();
        clickReadyAt = System.currentTimeMillis() + 1_000L;
    }

    private static boolean isInRift(Minecraft mc) {
        var connection = mc.getConnection();
        if (connection == null) return false;
        for (PlayerInfo info : connection.getOnlinePlayers()) {
            String line = info.getTabListDisplayName() == null
                    ? info.getProfile().getName()
                    : info.getTabListDisplayName().getString();
            int marker = line.indexOf("Area:");
            if (marker >= 0) {
                return line.substring(marker + "Area:".length()).trim().equals("The Rift");
            }
        }
        return false;
    }
}
