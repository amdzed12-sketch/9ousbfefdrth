package dev.zmepe.client.farming;

import dev.zmepe.client.module.MacroModule;
import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ZmepeModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Port of V5's SDS Staircase Mushroom Macro.
 *
 * The route alternates between holding A and holding S+D. While travelling
 * left, it adds S once backward lane movement is detected. It uses ordinary
 * client key states and player rotation; it does not send custom packets.
 */
public final class SdsStaircaseMushroomMacro extends ZmepeModule implements MacroModule {
    private enum State {
        LEFT, RIGHT
    }

    private static final int INITIAL_DELAY_TICKS = 20;
    private static final int STATIONARY_DELAY_TICKS = 2;
    private static final int SWITCH_DELAY_TICKS = 2;
    private static final float BASE_YAW = -16.0f;
    private static final float PITCH = 6.7f;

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
                "V5-style staircase route: A on the left pass, S+D on the return pass.");
    }

    @Override
    public boolean isMacroRunning() {
        return activelyRunning;
    }

    @Override
    protected void onEnable() {
        activelyRunning = false;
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

        // Match V5's snapYaw(playerYaw, -16) so the route is aligned to the
        // nearest cardinal farm direction while retaining the -16 degree offset.
        targetYaw = snapYaw(player.getYRot(), BASE_YAW);
        player.setYRot(targetYaw);
        player.setYHeadRot(targetYaw);
        player.setYBodyRot(targetYaw);
        player.setXRot(PITCH);
        releaseMovement(mc);
    }

    @Override
    protected void onDisable() {
        activelyRunning = false;
        releaseMovement(Minecraft.getInstance());
        laneChanging = false;
        stationaryTicks = 0;
        ignoreTicks = 0;
    }

    /** Called from END_CLIENT_TICK by the client initializer. */
    public void tick(Minecraft mc) {
        if (!isEnabled()) return;
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            activelyRunning = false;
            releaseMovement(mc);
            return;
        }

        // Do not hold movement keys through menus, inventories, or chat.
        if (mc.gui.screen() != null) {
            activelyRunning = false;
            releaseMovement(mc);
            stationaryTicks = 0;
            updatePosition(player);
            return;
        }

        activelyRunning = true;

        if (ignoreTicks > 0) {
            ignoreTicks--;
            updatePosition(player);
            return;
        }

        if (state == State.LEFT) {
            laneChanging |= isMovingInLaneChangeDirection(player);
        }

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
    }

    private boolean isMovingInLaneChangeDirection(LocalPlayer player) {
        float yaw = (targetYaw * (float) Math.PI) / 180.0f;
        double direction = 1.0; // 's' is backward, matching V5's laneChangeKey.
        double projected = ((player.getX() - previousX) * Math.sin(yaw)
                - (player.getZ() - previousZ) * Math.cos(yaw)) * direction;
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
    }
}
