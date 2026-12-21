package dev.zmepe.client.client;

import java.util.Locale;
import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.PositionMoveRotation;

/** Local-only notices for state changes explicitly sent by the server. */
public final class LocalEventAlerts {
    private static BooleanSupplier activeMacro = () -> false;

    private LocalEventAlerts() {}

    /** Connects failsafe alerts to the live module registry. */
    public static void setActiveMacroSupplier(BooleanSupplier supplier) {
        activeMacro = supplier == null ? () -> false : supplier;
    }

    private static boolean shouldMonitor() {
        return activeMacro.getAsBoolean();
    }

    public static void serverPosition(PositionMoveRotation target) {
        if (!shouldMonitor()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        double dx = target.position().x() - player.getX();
        double dy = target.position().y() - player.getY();
        double dz = target.position().z() - player.getZ();
        if (dx * dx + dy * dy + dz * dz >= 9.0 && !holdingShovelOrSword(player)) {
            send("Teleport/reposition detected.");
        }

        if (rotationChanged(player.getYRot(), target.yRot())
                || rotationChanged(player.getXRot(), target.xRot())) {
            send("Server rotation detected.");
        }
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
        return 1;
    }
}
