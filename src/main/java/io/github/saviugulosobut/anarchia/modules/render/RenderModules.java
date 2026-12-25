package io.github.saviugulosobut.anarchia.modules.render;

import io.github.saviugulosobut.anarchia.module.Category;
import io.github.saviugulosobut.anarchia.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public final class RenderModules {
    public static final Module PLAYER_ESP = new Module("Player ESP", "Contorno nos jogadores através das paredes", Category.RENDER) {};
    public static final Module HUD = new Module("HUD", "Coordenadas, FPS, ping, totens e armadura", Category.RENDER) {};

    public static class Fullbright extends Module {
        public Fullbright() { super("Fullbright", "Visão noturna local", Category.RENDER); }

        @Override
        public void tick(Minecraft mc) {
            var current = mc.player.getEffect(MobEffects.NIGHT_VISION);
            if (current == null || current.getDuration() < 300) {
                mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false, false));
            }
        }

        @Override
        protected void onDisable(Minecraft mc) {
            var current = mc.player.getEffect(MobEffects.NIGHT_VISION);
            if (current != null && current.getDuration() <= 400) mc.player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }
}
