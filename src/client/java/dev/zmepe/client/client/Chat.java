package dev.zmepe.client.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Puts a line into the player's own chat window. Only reads and writes local chat; nothing is sent to a server. */
final class Chat {
    private Chat() {
    }

    static void send(Component message) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player != null) {
                mc.player.sendSystemMessage(message);
            }
        });
    }
}
