package dev.zmepe.client.mixin;

import dev.zmepe.client.client.LocalEventAlerts;
import dev.zmepe.client.client.ServerPingTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.world.entity.PositionMoveRotation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
    @Inject(method = "handleMovePlayer", at = @At("HEAD"))
    private void zmepe$onServerPosition(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        long receivedAt = System.nanoTime();
        // Packet handlers may enter on Netty before vanilla schedules them on the client thread.
        // Do not inspect player state or emit chat from the networking thread.
        mc.execute(() -> {
            long queueDelayNanos = Math.max(0L, System.nanoTime() - receivedAt);
            var player = mc.player;
            if (player == null) return;
            PositionMoveRotation target = PositionMoveRotation.calculateAbsolute(
                    PositionMoveRotation.of(player), packet.change(), packet.relatives());
            LocalEventAlerts.serverPosition(target, queueDelayNanos);
        });
    }

    @Inject(method = "handleRotatePlayer", at = @At("HEAD"))
    private void zmepe$onServerRotation(ClientboundPlayerRotationPacket packet, CallbackInfo ci) {
        Minecraft.getInstance().execute(() -> LocalEventAlerts.serverRotation(
                packet.yRot(), packet.relativeY(), packet.xRot(), packet.relativeX()));
    }

    @Inject(method = "handleSetHeldSlot", at = @At("HEAD"))
    private void zmepe$onServerHotbar(ClientboundSetHeldSlotPacket packet, CallbackInfo ci) {
        Minecraft.getInstance().execute(() -> LocalEventAlerts.serverHotbar(packet.slot()));
    }

    @Inject(method = "handleSetTime", at = @At("HEAD"))
    private void zmepe$recordServerTick(ClientboundSetTimePacket packet, CallbackInfo ci) {
        ServerPingTracker.onServerTimeUpdate(packet);
    }

    @Inject(method = "handlePongResponse", at = @At("TAIL"))
    private void zmepe$recordVanillaPing(ClientboundPongResponsePacket packet, CallbackInfo ci) {
        ServerPingTracker.onPongResponse(packet);
    }

    // Odin does this so Minecraft keeps sending ping probes even when F3 network charts are hidden.
    @Redirect(method = "tick",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;showNetworkCharts()Z"))
    private boolean zmepe$alwaysMeasurePing(DebugScreenOverlay overlay) {
        return true;
    }
}
