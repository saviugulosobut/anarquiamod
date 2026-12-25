package dev.anarchia.mixin;

import dev.anarchia.Modules;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    // Sem isso o jogo cancela a quebra do AutoMiner a cada tick (botao de ataque solto)
    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void anarchia$keepMining(boolean breaking, CallbackInfo ci) {
        if (Modules.MINER.isMining()) ci.cancel();
    }
}
