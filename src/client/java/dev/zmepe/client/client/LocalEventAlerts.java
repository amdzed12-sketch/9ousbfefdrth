package dev.zmepe.client.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Local-only notices for abrupt player-state changes. Messages are system
 * messages on the local client and are never sent as server chat commands.
 */
final class LocalEventAlerts {
    private static double lastX, lastY, lastZ;
    private static float lastYaw, lastPitch;
    private static int lastSlot = -1;
    private static Object lastSelectedItem;
    private static Object lastLevel;
    private static boolean primed;

    private LocalEventAlerts() {}

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            primed = false;
            return;
        }

        var player = mc.player;
        if (!primed || lastLevel != mc.level) {
            sample(player, mc.level);
            return;
        }

        double dx = player.getX() - lastX;
        double dy = player.getY() - lastY;
        double dz = player.getZ() - lastZ;
        if (dx * dx + dy * dy + dz * dz >= 9.0) {
            Chat.send(Component.literal("§b[zmepe] §fTeleport/reposition detected."));
        }

        float yawDelta = Math.abs(wrapDegrees(player.getYRot() - lastYaw));
        float pitchDelta = Math.abs(player.getXRot() - lastPitch);
        if (yawDelta >= 25.0f || pitchDelta >= 25.0f) {
            Chat.send(Component.literal("§b[zmepe] §fRotation change detected."));
        }

        int slot = player.getInventory().getSelectedSlot();
        Object selectedItem = player.getMainHandItem().getItem();
        if (slot != lastSlot || selectedItem != lastSelectedItem) {
            Chat.send(Component.literal("§b[zmepe] §fHotbar changed (selected slot " + (slot + 1) + ")."));
        }
        sample(player, mc.level);
    }

    private static void sample(net.minecraft.client.player.LocalPlayer player, Object level) {
        lastX = player.getX();
        lastY = player.getY();
        lastZ = player.getZ();
        lastYaw = player.getYRot();
        lastPitch = player.getXRot();
        lastSlot = player.getInventory().getSelectedSlot();
        lastSelectedItem = player.getMainHandItem().getItem();
        lastLevel = level;
        primed = true;
    }

    private static float wrapDegrees(float value) {
        value %= 360.0f;
        if (value >= 180.0f) value -= 360.0f;
        if (value < -180.0f) value += 360.0f;
        return value;
    }

    static int test(String event) {
        String message = switch (event) {
            case "rotation" -> "Rotation change detected. (TEST)";
            case "teleport" -> "Teleport/reposition detected. (TEST)";
            case "hotbar" -> "Hotbar selection changed. (TEST)";
            default -> null;
        };
        if (message == null) return 0;
        Chat.send(Component.literal("§b[zmepe] §f" + message));
        return 1;
    }
}
