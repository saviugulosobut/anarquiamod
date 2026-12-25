package io.github.saviugulosobut.anarchia.modules.player;

import io.github.saviugulosobut.anarchia.module.Category;
import io.github.saviugulosobut.anarchia.module.Module;
import io.github.saviugulosobut.anarchia.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class PlayerModules {
    public static class AutoEat extends Module {
        private final Setting hunger = add(Setting.num("Comer com fome até", 14, 1, 19, 1));
        private final Setting health = add(Setting.num("Gapple com vida até", 10, 0, 19, 1));
        private int previous = -1;

        public AutoEat() { super("AutoEat", "Come e usa maçã dourada da hotbar", Category.PLAYER); }

        @Override
        public void tick(Minecraft mc) {
            var player = mc.player;
            boolean danger = player.getHealth() <= health.get();
            boolean hungry = player.getFoodData().getFoodLevel() <= hunger.get();
            int slot = mc.screen != null ? -1 : danger ? findGapple(mc) : -1;
            if (slot < 0 && hungry && mc.screen == null) slot = findFood(mc);
            if (slot < 0) { stop(mc); return; }
            if (previous < 0) previous = player.getInventory().selected;
            player.getInventory().selected = slot;
            mc.options.keyUse.setDown(true);
        }

        private int findGapple(Minecraft mc) {
            for (var item : new net.minecraft.world.item.Item[]{Items.ENCHANTED_GOLDEN_APPLE, Items.GOLDEN_APPLE}) {
                for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(item)) return i;
            }
            return -1;
        }

        private int findFood(Minecraft mc) {
            for (int i = 0; i < 9; i++) {
                ItemStack s = mc.player.getInventory().getItem(i);
                if (s.has(DataComponents.FOOD) && !s.is(Items.ENCHANTED_GOLDEN_APPLE) && !s.is(Items.GOLDEN_APPLE)
                        && !s.is(Items.CHORUS_FRUIT) && !s.is(Items.ROTTEN_FLESH) && !s.is(Items.SPIDER_EYE)
                        && !s.is(Items.PUFFERFISH) && !s.is(Items.POISONOUS_POTATO) && !s.is(Items.SUSPICIOUS_STEW)) return i;
            }
            return -1;
        }

        private void stop(Minecraft mc) {
            if (previous < 0) return;
            mc.options.keyUse.setDown(false);
            mc.player.getInventory().selected = previous;
            previous = -1;
        }

        @Override
        protected void onDisable(Minecraft mc) { stop(mc); }

        @Override
        public void reset() { previous = -1; }
    }

    public static class AutoRespawn extends Module {
        public AutoRespawn() { super("AutoRespawn", "Renasce automaticamente", Category.PLAYER); }

        @Override
        public void tick(Minecraft mc) {
            if (mc.screen instanceof DeathScreen) {
                mc.player.respawn();
                mc.setScreen(null);
            }
        }
    }
}
