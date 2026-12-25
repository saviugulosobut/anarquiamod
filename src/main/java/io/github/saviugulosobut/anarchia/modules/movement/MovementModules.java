package io.github.saviugulosobut.anarchia.modules.movement;

import io.github.saviugulosobut.anarchia.module.Category;
import io.github.saviugulosobut.anarchia.module.Module;
import net.minecraft.client.Minecraft;

public final class MovementModules {
    public static class Sprint extends Module {
        public Sprint() { super("Sprint", "Corre sempre", Category.MOVEMENT); }

        @Override
        public void tick(Minecraft mc) { mc.options.keySprint.setDown(true); }

        @Override
        protected void onDisable(Minecraft mc) { mc.options.keySprint.setDown(false); }
    }

    public static class AutoWalk extends Module {
        public AutoWalk() { super("AutoWalk", "Anda para frente", Category.MOVEMENT); }

        @Override
        public void tick(Minecraft mc) { mc.options.keyUp.setDown(true); }

        @Override
        protected void onDisable(Minecraft mc) { mc.options.keyUp.setDown(false); }
    }
}
