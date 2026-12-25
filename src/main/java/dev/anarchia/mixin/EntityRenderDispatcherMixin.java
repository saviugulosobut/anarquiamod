package dev.anarchia.mixin;

import dev.anarchia.Perf;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    // x, y, z = posicao da camera; jogadores nunca sao escondidos
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void anarchia$cull(Entity entity, Frustum frustum, double x, double y, double z,
                               CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof PlayerEntity) return;
        var limit = entity instanceof ItemEntity && Perf.HIDE_ITEMS.enabled ? Perf.HIDE_ITEMS
            : Perf.ENTITY_CULL.enabled ? Perf.ENTITY_CULL : null;
        if (limit != null && entity.squaredDistanceTo(x, y, z) > (double) limit.value * limit.value) {
            cir.setReturnValue(false);
        }
    }
}
