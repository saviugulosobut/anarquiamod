package dev.anarchia.mixin;

import dev.anarchia.Modules;
import dev.anarchia.Perf;
import net.minecraft.block.BlockState;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleManager.class)
public class ParticleManagerMixin {
    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
    private void anarchia$noParticles(Particle particle, CallbackInfo ci) {
        // LimitarPartic: maximo de particulas novas por tick
        if (Modules.NO_PARTICLES.enabled || Perf.LIMIT.enabled && ++Perf.particles > Perf.LIMIT.value) ci.cancel();
    }

    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
        at = @At("HEAD"), cancellable = true)
    private void anarchia$filter(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz,
                                 CallbackInfoReturnable<Particle> cir) {
        if (Modules.PARTICLE_FILTER.hides(effect)) cir.setReturnValue(null);
    }

    @Inject(method = "addBlockBreakParticles", at = @At("HEAD"), cancellable = true)
    private void anarchia$noBreak(BlockPos pos, BlockState state, CallbackInfo ci) {
        if (Modules.PARTICLE_FILTER.hidesBlocks()) ci.cancel();
    }

    @Inject(method = "addBlockBreakingParticles", at = @At("HEAD"), cancellable = true)
    private void anarchia$noBreaking(BlockPos pos, Direction direction, CallbackInfo ci) {
        if (Modules.PARTICLE_FILTER.hidesBlocks()) ci.cancel();
    }
}
