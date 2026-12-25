package dev.anarchia.mixin;

import dev.anarchia.Modules;
import net.minecraft.client.texture.SpriteAtlasTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpriteAtlasTexture.class)
public class SpriteAtlasMixin {
    @Inject(method = "tickAnimatedSprites", at = @At("HEAD"), cancellable = true, require = 0)
    private void anarchia$noAnimations(CallbackInfo ci) {
        if (Modules.NO_ANIMATIONS.enabled) ci.cancel();
    }
}
