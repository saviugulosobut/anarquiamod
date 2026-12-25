package dev.anarchia.mixin;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPlayerInteractionManager.class)
public interface InteractionAccessor {
    @Accessor("blockBreakingCooldown")
    void anarchia$setBlockBreakingCooldown(int ticks);
}
