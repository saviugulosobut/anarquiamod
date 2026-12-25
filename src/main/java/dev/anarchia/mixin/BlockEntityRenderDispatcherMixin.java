package dev.anarchia.mixin;

import dev.anarchia.Perf;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityRenderDispatcherMixin {
    @Inject(method = "render(Lnet/minecraft/block/entity/BlockEntity;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;)V",
        at = @At("HEAD"), cancellable = true)
    private void anarchia$cull(BlockEntity blockEntity, float tickDelta, MatrixStack matrices,
                               VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
        if (!Perf.BLOCK_CULL.enabled) return;
        Vec3d camera = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        double max = Perf.BLOCK_CULL.value;
        if (camera.squaredDistanceTo(Vec3d.ofCenter(blockEntity.getPos())) > max * max) ci.cancel();
    }
}
