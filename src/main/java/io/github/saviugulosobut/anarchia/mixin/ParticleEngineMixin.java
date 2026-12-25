package io.github.saviugulosobut.anarchia.mixin;

import io.github.saviugulosobut.anarchia.modules.performance.PerformanceModules;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void anarchia$limit(Particle particle, CallbackInfo ci) {
        if (!PerformanceModules.PARTICLES.allow()) ci.cancel();
    }
}
