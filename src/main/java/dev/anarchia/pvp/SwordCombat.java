package dev.anarchia.pvp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

final class SwordCombat {
    static boolean act(MinecraftClient mc, PlayerEntity enemy) {
        int slot = CombatInventory.sword(mc);
        if (slot >= 0 && mc.player.getInventory().selectedSlot != slot) {
            // trocar de item zera o cooldown: espera o proximo tick
            mc.player.getInventory().selectedSlot = slot;
            return false;
        }
        if (mc.player.getAttackCooldownProgress(0) < 1 || !Actions.inEntityReach(mc, enemy)
                || !mc.player.canSee(enemy)) return false;
        Actions.attack(mc, enemy);
        return true;
    }
}
