package dev.zmepe.client.farming;

import dev.zmepe.client.module.MacroModule;
import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ZmepeModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** V5 Vertical Crop Macro: A/D S-shape route, shared loadouts and shared Garden rewarp. */
public final class VerticalCropMacro extends ZmepeModule implements MacroModule {
    private enum State { LEFT, RIGHT }

    private static final int INITIAL_DELAY_TICKS = 20;
    private static final int SWITCH_DELAY_TICKS = 5;
    private static final int MIN_LANE_DELAY_TICKS = 2;
    private static final int MAX_LANE_DELAY_TICKS = 6;

    private final FarmingAutomationController automation = new FarmingAutomationController();
    private final FarmingRewarpController rewarp = new FarmingRewarpController("vertical_crop_macro");
    private State state = State.LEFT;
    private int ignoreTicks;
    private int stationaryTicks;
    private int requiredStationaryTicks = MIN_LANE_DELAY_TICKS;
    private double previousX;
    private double previousZ;
    private float targetYaw;
    private boolean activelyRunning;

    public VerticalCropMacro() {
        super("vertical_crop_macro", ModuleCategory.FARMING, "Vertical Crop Macro",
                "V5 A/D vertical S-shape route with shared Garden rewarp and loadout switching.");
    }

    @Override
    public boolean isMacroRunning() {
        return activelyRunning;
    }

    @Override
    protected void onEnable() {
        activelyRunning = false;
        rewarp.reset();
        rewarp.validateBeforeStart();
        automation.reset();

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            throw new IllegalStateException("Join a world before enabling Vertical Crop Macro.");
        }

        state = State.LEFT;
        ignoreTicks = INITIAL_DELAY_TICKS;
        stationaryTicks = 0;
        previousX = player.getX();
        previousZ = player.getZ();
        requiredStationaryTicks = randomLaneDelay();

        targetYaw = snapYaw(player.getYRot());
        automation.rotateTo(mc, player, targetYaw, 0.0f);
        releaseMovement(mc);
    }

    @Override
    protected void onDisable() {
        activelyRunning = false;
        rewarp.reset();
        automation.reset();
        releaseMovement(Minecraft.getInstance());
    }

    public void tick(Minecraft mc) {
        if (!isEnabled()) return;
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            activelyRunning = false;
            releaseMovement(mc);
            return;
        }
        if (automation.tick(mc, player)) {
            activelyRunning = true;
            releaseMovement(mc);
            return;
        }
        if (mc.gui.screen() != null) {
            activelyRunning = false;
            releaseMovement(mc);
            updatePosition(player);
            stationaryTicks = 0;
            return;
        }

        activelyRunning = !rewarp.isFailed();
        if (rewarp.tick(mc, player, () -> {
            state = State.LEFT;
            ignoreTicks = INITIAL_DELAY_TICKS;
            stationaryTicks = 0;
            updatePosition(player);
        })) {
            activelyRunning = !rewarp.isFailed();
            releaseMovement(mc);
            return;
        }

        if (!automation.selectFarmingLoadout(mc)) {
            releaseMovement(mc);
            return;
        }

        if (automation.trySprayonator(mc, player)) {
            releaseMovement(mc);
            return;
        }

        if (ignoreTicks > 0) {
            ignoreTicks--;
            updatePosition(player);
            return;
        }

        boolean stationary = player.getX() == previousX && player.getZ() == previousZ;
        updatePosition(player);
        stationaryTicks = stationary ? stationaryTicks + 1 : 0;
        if (stationaryTicks >= requiredStationaryTicks) {
            state = state == State.LEFT ? State.RIGHT : State.LEFT;
            stationaryTicks = 0;
            requiredStationaryTicks = randomLaneDelay();
            ignoreTicks = SWITCH_DELAY_TICKS;
        }
        applyMovement(mc);
    }

    private void applyMovement(Minecraft mc) {
        releaseMovement(mc);
        if (state == State.LEFT) mc.options.keyLeft.setDown(true);
        else mc.options.keyRight.setDown(true);
        mc.options.keyAttack.setDown(true);
    }

    private void updatePosition(LocalPlayer player) {
        previousX = player.getX();
        previousZ = player.getZ();
    }

    private int randomLaneDelay() {
        return MIN_LANE_DELAY_TICKS + (int) (Math.random() * (MAX_LANE_DELAY_TICKS - MIN_LANE_DELAY_TICKS + 1));
    }

    private float snapYaw(float startingYaw) {
        return Math.round(startingYaw / 90.0f) * 90.0f;
    }

    private static void releaseMovement(Minecraft mc) {
        mc.options.keyLeft.setDown(false);
        mc.options.keyRight.setDown(false);
        mc.options.keyDown.setDown(false);
        mc.options.keyAttack.setDown(false);
    }
}
