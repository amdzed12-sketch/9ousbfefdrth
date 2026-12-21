package dev.zmepe.client.farming;

import dev.zmepe.client.config.FarmingOptions;
import dev.zmepe.client.module.MacroModule;
import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ZmepeModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** Port of V5's SDS Staircase Mushroom Macro, including shared start/end rewarp points. */
public final class SdsStaircaseMushroomMacro extends ZmepeModule implements MacroModule {
    private enum State { LEFT, RIGHT }

    private static final int INITIAL_DELAY_TICKS = 20;
    private static final int STATIONARY_DELAY_TICKS = 2;
    private static final int SWITCH_DELAY_TICKS = 2;
    private static final float BASE_YAW = -16.0f;
    private static final float PITCH = 6.7f;
    private static final long REWARP_RETRY_MS = 10_000L;
    private static final int MAX_REWARP_ATTEMPTS = 3;

    private State state = State.LEFT;
    private boolean laneChanging;
    private int ignoreTicks;
    private int stationaryTicks;
    private double previousX;
    private double previousZ;
    private float targetYaw;
    private boolean activelyRunning;
    private boolean waitingForRewarp;
    private boolean rewarpFailed;
    private int rewarpAttempts;
    private long nextWarpAt;

    public SdsStaircaseMushroomMacro() {
        super("sds_mushroom_macro", ModuleCategory.FARMING,
                "SDS Staircase Mushroom Macro",
                "V5-style staircase route with optional saved-point Garden rewarp.");
    }

    @Override
    public boolean isMacroRunning() {
        return activelyRunning;
    }

    @Override
    protected void onEnable() {
        activelyRunning = false;
        waitingForRewarp = false;
        rewarpFailed = false;
        rewarpAttempts = 0;
        FarmingOptions options = FarmingServices.options();
        if (options.rewarpEnabled && (!valid(options.rewarpStart) || !valid(options.rewarpEnd))) {
            throw new IllegalStateException("Set Rewarp Start (Garden arrival) and Rewarp End (farm endpoint) first.");
        }
        if (options.rewarpEnabled && distance(options.rewarpStart, options.rewarpEnd) <= options.rewarpTriggerRadius * 2.0) {
            throw new IllegalStateException("Rewarp Start and End are too close. Save two separate positions.");
        }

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
        player.setYRot(targetYaw);
        player.setYHeadRot(targetYaw);
        player.setYBodyRot(targetYaw);
        player.setXRot(PITCH);
        releaseMovement(mc);
    }

    @Override
    protected void onDisable() {
        activelyRunning = false;
        waitingForRewarp = false;
        rewarpFailed = false;
        rewarpAttempts = 0;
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
        if (mc.gui.screen() != null) {
            activelyRunning = false;
            releaseMovement(mc);
            stationaryTicks = 0;
            updatePosition(player);
            return;
        }

        activelyRunning = !rewarpFailed;
        if (rewarpFailed) {
            releaseMovement(mc);
            return;
        }

        FarmingOptions options = FarmingServices.options();
        if (options.rewarpEnabled) {
            if (waitingForRewarp) {
                tickRewarp(mc, player, options);
                return;
            }
            if (near(player.getX(), player.getY(), player.getZ(), options.rewarpEnd, options.rewarpTriggerRadius)) {
                waitingForRewarp = true;
                rewarpAttempts = 0;
                nextWarpAt = 0L;
                releaseMovement(mc);
                tickRewarp(mc, player, options);
                return;
            }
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

    private void tickRewarp(Minecraft mc, LocalPlayer player, FarmingOptions options) {
        releaseMovement(mc);
        if (near(player.getX(), player.getY(), player.getZ(), options.rewarpStart, options.rewarpTriggerRadius)) {
            waitingForRewarp = false;
            rewarpAttempts = 0;
            state = State.LEFT;
            laneChanging = false;
            stationaryTicks = 0;
            ignoreTicks = INITIAL_DELAY_TICKS;
            updatePosition(player);
            player.sendSystemMessage(Component.literal("§b[zmepe] §aBack at Rewarp Start; farming resumed."));
            return;
        }
        long now = System.currentTimeMillis();
        if (now < nextWarpAt) return;
        if (rewarpAttempts >= MAX_REWARP_ATTEMPTS) {
            rewarpFailed = true;
            activelyRunning = false;
            player.sendSystemMessage(Component.literal("§b[zmepe] §cRewarp failed after 3 attempts. Macro paused; check your saved points."));
            return;
        }
        if (mc.getConnection() == null) return;
        mc.getConnection().sendCommand("warp garden");
        rewarpAttempts++;
        nextWarpAt = now + REWARP_RETRY_MS;
        player.sendSystemMessage(Component.literal("§b[zmepe] §fWarping to Garden (attempt " + rewarpAttempts + "/" + MAX_REWARP_ATTEMPTS + ")."));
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
        double projected = (player.getX() - previousX) * Math.sin(yaw)
                - (player.getZ() - previousZ) * Math.cos(yaw);
        return projected > 0.01;
    }

    private void updatePosition(LocalPlayer player) {
        previousX = player.getX();
        previousZ = player.getZ();
    }

    private static boolean valid(FarmingOptions.Point point) {
        return point != null && Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z);
    }

    private static double distance(FarmingOptions.Point a, FarmingOptions.Point b) {
        return Math.sqrt(Math.pow(a.x - b.x, 2) + Math.pow(a.y - b.y, 2) + Math.pow(a.z - b.z, 2));
    }

    private static boolean near(double x, double y, double z, FarmingOptions.Point point, double radius) {
        if (!valid(point)) return false;
        double dx = x - point.x;
        double dy = y - point.y;
        double dz = z - point.z;
        return dx * dx + dy * dy + dz * dz <= radius * radius;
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
