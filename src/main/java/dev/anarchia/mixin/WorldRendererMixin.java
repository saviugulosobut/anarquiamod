package dev.anarchia.mixin;

import dev.anarchia.Modules;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
    @Inject(method = "renderWeather", at = @At("HEAD"), cancellable = true)
    private void anarchia$noWeather(CallbackInfo ci) {
        if (Modules.NO_WEATHER.enabled) ci.cancel();
    }

    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void anarchia$noClouds(CallbackInfo ci) {
        if (Modules.NO_CLOUDS.enabled) ci.cancel();
    }
}
