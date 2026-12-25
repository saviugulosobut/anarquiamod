package dev.anarchia.mixin;

import dev.anarchia.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    // Sem isso o jogo cancela a quebra do AutoMiner a cada tick (botao de ataque solto)
    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void anarchia$keepMining(boolean breaking, CallbackInfo ci) {
        if (Modules.MINER.isMining()) ci.cancel();
    }

    @Inject(method = "hasOutline", at = @At("HEAD"), cancellable = true)
    private void anarchia$playerEsp(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (Modules.PLAYER_ESP.enabled && entity instanceof PlayerEntity) cir.setReturnValue(true);
    }
}
