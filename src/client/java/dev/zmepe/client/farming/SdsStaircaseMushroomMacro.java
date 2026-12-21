package dev.zmepe.client.farming;

import dev.zmepe.client.module.MacroModule;
import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ZmepeModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** V5 SDS Staircase Mushroom Macro with shared rewarp and loadout handling. */
public final class SdsStaircaseMushroomMacro extends ZmepeModule implements MacroModule {
    private enum State { LEFT, RIGHT }

    private static final int INITIAL_DELAY_TICKS = 20;
    private static final int STATIONARY_DELAY_TICKS = 2;
    private static final int SWITCH_DELAY_TICKS = 2;
    private static final float BASE_YAW = -16.0f;
    private static final float PITCH = 6.7f;

    private final FarmingAutomationController automation = new FarmingAutomationController();
    private final FarmingRewarpController rewarp = new FarmingRewarpController("sds_mushroom_macro");
    private State state = State.LEFT;
    private boolean laneChanging;
    private int ignoreTicks;
    private int stationaryTicks;
    private double previousX;
    private double previousZ;
    private float targetYaw;
    private boolean activelyRunning;

    public SdsStaircaseMushroomMacro() {
        super("sds_mushroom_macro", ModuleCategory.FARMING,
                "SDS Staircase Mushroom Macro",
                "V5 staircase route with shared Garden rewarp and loadout switching.");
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
            throw new IllegalStateException("Join a world before enabling the SDS Mushroom Macro.");
        }

        state = State.LEFT;
        laneChanging = false;
        ignoreTicks = INITIAL_DELAY_TICKS;
        stationaryTicks = 0;
        previousX = player.getX();
        previousZ = player.getZ();

        targetYaw = snapYaw(player.getYRot(), BASE_YAW);
        automation.rotateTo(mc, player, targetYaw, PITCH);
        releaseMovement(mc);
    }

    @Override
    protected void onDisable() {
        activelyRunning = false;
        rewarp.reset();
        automation.reset();
        releaseMovement(Minecraft.getInstance());
        laneChanging = false;
        stationaryTicks = 0;
        ignoreTicks = 0;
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
            stationaryTicks = 0;
            updatePosition(player);
            return;
        }

        activelyRunning = !rewarp.isFailed();
        if (rewarp.tick(mc, player, () -> {
            state = State.LEFT;
            laneChanging = false;
            stationaryTicks = 0;
            ignoreTicks = INITIAL_DELAY_TICKS;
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

        if (state == State.LEFT) laneChanging |= isMovingInLaneChangeDirection(player);
        boolean stationary = player.getX() == previousX && player.getZ() == previousZ;
        updatePosition(player);
        stationaryTicks = stationary ? stationaryTicks + 1 : 0;
        if (stationaryTicks >= STATIONARY_DELAY_TICKS) {
            state = state == State.LEFT ? State.RIGHT : State.LEFT;
            laneChanging = false;
            stationaryTicks = 0;
            ignoreTicks = SWITCH_DELAY_TICKS;
        }
        applyMovement(mc);
    }

    private void applyMovement(Minecraft mc) {
        releaseMovement(mc);
        if (state == State.LEFT) {
            mc.options.keyLeft.setDown(true);
            if (laneChanging) mc.options.keyDown.setDown(true);
        } else {
            mc.options.keyDown.setDown(true);
            mc.options.keyRight.setDown(true);
        }
        mc.options.keyAttack.setDown(true);
    }

    private boolean isMovingInLaneChangeDirection(LocalPlayer player) {
        float yaw = (targetYaw * (float) Math.PI) / 180.0f;
        double projected = (player.getX() - previousX) * Math.sin(yaw)
                - (player.getZ() - previousZ) * Math.cos(yaw);
        return projected > 0.01;
    }

    private void updatePosition(LocalPlayer player) {
        previousX = player.getX();
        previousZ = player.getZ();
    }

    private static float snapYaw(float startingYaw, float macroYaw) {
        return Math.round((startingYaw - macroYaw) / 90.0f) * 90.0f + macroYaw;
    }

    private static void releaseMovement(Minecraft mc) {
        mc.options.keyLeft.setDown(false);
        mc.options.keyRight.setDown(false);
        mc.options.keyDown.setDown(false);
        mc.options.keyAttack.setDown(false);
    }
}
