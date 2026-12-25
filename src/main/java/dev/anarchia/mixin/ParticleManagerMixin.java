package dev.anarchia.mixin;

import dev.anarchia.Modules;
import dev.anarchia.Perf;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleManager.class)
public class ParticleManagerMixin {
    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
    private void anarchia$noParticles(Particle particle, CallbackInfo ci) {
        // LimitarPartic: maximo de particulas novas por tick
        if (Modules.NO_PARTICLES.enabled || Perf.LIMIT.enabled && ++Perf.particles > Perf.LIMIT.value) ci.cancel();
    }
}
