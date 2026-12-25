package dev.anarchia.mixin;

import dev.anarchia.Modules;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class NetworkHandlerMixin {
    // TAIL so roda na thread principal, depois de o slot ja ter mudado
    @Inject(method = "onScreenHandlerSlotUpdate", at = @At("TAIL"))
    private void anarchia$fastTotem(ScreenHandlerSlotUpdateS2CPacket packet, CallbackInfo ci) {
        Modules.TOTEM.onSlotUpdate();
    }
}
