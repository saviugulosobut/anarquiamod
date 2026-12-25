package io.github.saviugulosobut.anarchia.mixin;

import io.github.saviugulosobut.anarchia.modules.automation.AutoMiner;
import io.github.saviugulosobut.anarchia.modules.render.RenderModules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    // Sem isto o jogo cancela a mineração quando o botão de ataque não está pressionado.
    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void anarchia$keepMining(boolean attacking, CallbackInfo ci) {
        if (AutoMiner.target != null) ci.cancel();
    }

    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void anarchia$esp(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (RenderModules.PLAYER_ESP.isEnabled() && entity instanceof Player && entity != ((Minecraft) (Object) this).player) {
            cir.setReturnValue(true);
        }
    }
}
