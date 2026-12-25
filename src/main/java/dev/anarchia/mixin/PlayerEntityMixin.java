package dev.anarchia.mixin;

import dev.anarchia.Modules;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public class PlayerEntityMixin {
    // SafeWalk: segura na beirada como se estivesse agachado
    @Inject(method = "clipAtLedge", at = @At("HEAD"), cancellable = true)
    private void anarchia$safeWalk(CallbackInfoReturnable<Boolean> cir) {
        if (Modules.SAFE_WALK.enabled && (Object) this instanceof ClientPlayerEntity) cir.setReturnValue(true);
    }
}
