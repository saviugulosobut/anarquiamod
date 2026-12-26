package dev.anarchia.pvp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.SwordItem;

final class CombatInventory {
    static int slot(MinecraftClient mc, Item item) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) return i;
        }
        return -1;
    }

    static int sword(MinecraftClient mc) {
        int best = -1, durability = 0;
        for (int i = 0; i < 9; i++) {
            var stack = mc.player.getInventory().getStack(i);
            // durabilidade maxima serve para comparar o material
            if (stack.getItem() instanceof SwordItem && stack.getMaxDamage() - stack.getDamage() > 10
                    && stack.getMaxDamage() > durability) {
                best = i;
                durability = stack.getMaxDamage();
            }
        }
        return best;
    }
}
