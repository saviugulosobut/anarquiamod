package dev.anarchia.mixin;

import dev.anarchia.Modules;
import net.minecraft.client.sound.SoundSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundSystem.class)
public class SoundSystemMixin {
    // o audio vai ser fechado ou recarregado: solta nossos sons antes
    @Inject(method = "stop()V", at = @At("HEAD"))
    private void anarchia$releaseSounds(CallbackInfo ci) {
        Modules.HIT_SOUND.release();
    }
}
