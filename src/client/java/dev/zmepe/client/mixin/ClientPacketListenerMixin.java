package dev.zmepe.client.mixin;

import dev.zmepe.client.client.LocalEventAlerts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.world.entity.PositionMoveRotation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
    @Inject(method = "handleMovePlayer", at = @At("HEAD"))
    private void zmepe$onServerPosition(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        PositionMoveRotation target = PositionMoveRotation.calculateAbsolute(
                PositionMoveRotation.of(player), packet.change(), packet.relatives());
        LocalEventAlerts.serverPosition(target);
    }

    @Inject(method = "handleRotatePlayer", at = @At("HEAD"))
    private void zmepe$onServerRotation(ClientboundPlayerRotationPacket packet, CallbackInfo ci) {
        LocalEventAlerts.serverRotation(
                packet.yRot(), packet.relativeY(), packet.xRot(), packet.relativeX());
    }

    @Inject(method = "handleSetHeldSlot", at = @At("HEAD"))
    private void zmepe$onServerHotbar(ClientboundSetHeldSlotPacket packet, CallbackInfo ci) {
        LocalEventAlerts.serverHotbar(packet.slot());
    }
}
