package io.github.saviugulosobut.anarchia.mixin;

import io.github.saviugulosobut.anarchia.modules.performance.PerformanceModules;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
    @Inject(method = "renderSnowAndRain", at = @At("HEAD"), cancellable = true)
    private void anarchia$noWeather(CallbackInfo ci) {
        if (PerformanceModules.NO_WEATHER.isEnabled()) ci.cancel();
    }
}
