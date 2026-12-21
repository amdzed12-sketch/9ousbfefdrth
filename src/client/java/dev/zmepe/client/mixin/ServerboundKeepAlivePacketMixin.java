package dev.zmepe.client.mixin;

import dev.zmepe.client.client.ServerPingTracker;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerboundKeepAlivePacket.class)
abstract class ServerboundKeepAlivePacketMixin {
    @Inject(method = "<init>(J)V", at = @At("RETURN"))
    private void zmepe$recordKeepAliveResponse(long id, CallbackInfo ci) {
        ServerPingTracker.responded(id);
    }
}
