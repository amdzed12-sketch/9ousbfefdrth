package dev.zmepe.client.client;

import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.PositionMoveRotation;

/** Local-only notices for state changes explicitly sent by the server. */
public final class LocalEventAlerts {
    private static BooleanSupplier activeMacro = () -> false;
    private static long lastTeleportAlarmAt;

    // High latency and a stalled client tick can make ordinary corrections look like teleports.
    private static final int MAX_PING_FOR_TELEPORT_ALARM_MS = 250;
    private static final long MAX_CLIENT_QUEUE_DELAY_FOR_ALARM_NS = 750_000_000L;
    private static final double TELEPORT_DISTANCE_BLOCKS = 4.5;

    private LocalEventAlerts() {}

    /** Connects failsafe alerts to the live module registry. */
    public static void setActiveMacroSupplier(BooleanSupplier supplier) {
        activeMacro = supplier == null ? () -> false : supplier;
    }

    private static boolean shouldMonitor() {
        return activeMacro.getAsBoolean();
    }

    /**
     * Called on the client thread after the packet handler has been queued.
     * queueDelayNanos is the time spent waiting for the client thread, used as a
     * practical client-stall/TPS-lag signal (vanilla clients do not expose server TPS).
     */
    public static void serverPosition(PositionMoveRotation target, long queueDelayNanos) {
        if (!shouldMonitor()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        double dx = target.position().x() - player.getX();
        double dy = target.position().y() - player.getY();
        double dz = target.position().z() - player.getZ();
        double distanceSquared = dx * dx + dy * dy + dz * dz;
        if (distanceSquared >= TELEPORT_DISTANCE_BLOCKS * TELEPORT_DISTANCE_BLOCKS
                && !holdingShovelOrSword(player)) {
            send("Teleport/reposition detected (" + String.format(java.util.Locale.ROOT, "%.1f", Math.sqrt(distanceSquared))
                    + " blocks).");
            if (!isLikelyLag(mc, player, queueDelayNanos)) {
                playTeleportAlarm(mc, player);
            }
        }

        if (rotationChanged(player.getYRot(), target.yRot())
                || rotationChanged(player.getXRot(), target.xRot())) {
            send("Server rotation detected.");
        }
    }

    private static boolean isLikelyLag(Minecraft mc, LocalPlayer player, long queueDelayNanos) {
        if (queueDelayNanos >= MAX_CLIENT_QUEUE_DELAY_FOR_ALARM_NS) return true;
        var connection = mc.getConnection();
        if (connection == null) return false;
        var info = connection.getPlayerInfo(player.getUUID());
        return info != null && info.getLatency() > MAX_PING_FOR_TELEPORT_ALARM_MS;
    }

    private static void playTeleportAlarm(Minecraft mc, LocalPlayer player) {
        long now = System.currentTimeMillis();
        if (now - lastTeleportAlarmAt < 2_000L) return;
        lastTeleportAlarmAt = now;
        // MASTER channel and full volume make this a prominent local warning.
        player.playNotifySound(SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.MASTER, 1.0F, 0.75F);
    }

    public static void serverRotation(float yaw, boolean relativeYaw, float pitch, boolean relativePitch) {
        if (!shouldMonitor()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        float targetYaw = relativeYaw ? player.getYRot() + yaw : yaw;
        float targetPitch = relativePitch ? player.getXRot() + pitch : pitch;
        if (rotationChanged(player.getYRot(), targetYaw)
                || rotationChanged(player.getXRot(), targetPitch)) {
            send("Server rotation detected.");
        }
    }

    public static void serverHotbar(int slot) {
        if (!shouldMonitor()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && slot != player.getInventory().getSelectedSlot()) {
            send("Server changed your selected hotbar slot to " + (slot + 1) + ".");
        }
    }

    private static boolean holdingShovelOrSword(LocalPlayer player) {
        var stack = player.getMainHandItem();
        return stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.SWORDS);
    }

    private static boolean rotationChanged(float before, float after) {
        return Math.abs(wrapDegrees(after - before)) >= 25.0f;
    }

    private static float wrapDegrees(float value) {
        value %= 360.0f;
        if (value >= 180.0f) value -= 360.0f;
        if (value < -180.0f) value += 360.0f;
        return value;
    }

    private static void send(String message) {
        Chat.send(Component.literal("§b[zmepe] §f" + message));
    }

    public static int test(String event) {
        String message = switch (event) {
            case "rotation" -> "Server rotation detected. (TEST)";
            case "teleport" -> "Teleport/reposition detected. (TEST)";
            case "hotbar" -> "Server hotbar change detected. (TEST)";
            default -> null;
        };
        if (message == null) return 0;
        send(message);
        if (event.equals("teleport")) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) playTeleportAlarm(mc, mc.player);
        }
        return 1;
    }
}
