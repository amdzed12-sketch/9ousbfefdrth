package dev.zmepe.client.mixin;

import dev.zmepe.client.client.ServerPingTracker;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ClientCommonPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientboundKeepAlivePacket.class)
abstract class ClientboundKeepAlivePacketMixin {
    @Inject(method = "handle(Lnet/minecraft/network/protocol/common/ClientCommonPacketListener;)V", at = @At("HEAD"))
    private void zmepe$recordKeepAlive(ClientCommonPacketListener listener, CallbackInfo ci) {
        ServerPingTracker.received(((ClientboundKeepAlivePacket) (Object) this).getId());
    }
}
