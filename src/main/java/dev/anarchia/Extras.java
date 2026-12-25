package dev.anarchia;

import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

final class Extras {
    static boolean eating;

    static class AutoArmor extends Module {
        private int delay;

        AutoArmor() { super("AutoArmor", Category.COMBAT); }

        @Override public void tick(MinecraftClient mc) {
            if (delay > 0) { delay--; return; }
            var p = mc.player;
            if (p.currentScreenHandler != p.playerScreenHandler || !p.currentScreenHandler.getCursorStack().isEmpty()) return;
            for (int i = 0; i < 36; i++) {
                ItemStack stack = p.getInventory().getStack(i);
                if (!(stack.getItem() instanceof ArmorItem armor)) continue;
                if (stack.isDamageable() && stack.getMaxDamage() - stack.getDamage() <= 10) continue;
                int piece = armor.getSlotType().getEntitySlotId();
                ItemStack worn = p.getInventory().getArmorStack(piece);
                // nao troca elytra, cabeca de mob etc.
                if (!worn.isEmpty() && (!(worn.getItem() instanceof ArmorItem) || score(worn) >= score(stack))) continue;
                if (!worn.isEmpty() && p.getInventory().getEmptySlot() == -1) continue;
                // slots 5 a 8 = armadura; primeiro tira a velha, depois veste a nova
                int slot = worn.isEmpty() ? (i < 9 ? i + 36 : i) : 8 - piece;
                mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, slot, 0, SlotActionType.QUICK_MOVE, p);
                delay = 4;
                return;
            }
        }

        private double score(ItemStack stack) {
            ArmorItem armor = (ArmorItem) stack.getItem();
            int levels = stack.getEnchantments().getEnchantmentEntries().stream().mapToInt(e -> e.getIntValue()).sum();
            return armor.getProtection() * 10 + armor.getToughness() * 2 + levels * 3;
        }
    }

    static class AutoEat extends Module {
        private int previous = -1;

        AutoEat() {
            super("AutoEat", Category.PLAYER);
            option("VidaGapple", 12, 0, 20, 2);
            option("Fome", 14, 2, 18, 2);
            choice("Gapple", 0, "Qualquer", "Comum", "Encantada");
        }

        @Override public void tick(MinecraftClient mc) {
            if (mc.currentScreen != null) { onDisable(mc); return; }
            int slot = choose(mc);
            if (slot < 0) { onDisable(mc); return; }
            var inventory = mc.player.getInventory();
            if (!eating) previous = inventory.selectedSlot;
            inventory.selectedSlot = slot;
            mc.options.useKey.setPressed(true);
            eating = true;
        }

        // vida baixa: maca dourada; fome: qualquer comida segura da hotbar
        private int choose(MinecraftClient mc) {
            var p = mc.player;
            if (p.getHealth() <= val(0)) {
                for (int i = 0; i < 9; i++) {
                    ItemStack s = p.getInventory().getStack(i);
                    if (val(2) != 1 && s.isOf(Items.ENCHANTED_GOLDEN_APPLE) || val(2) != 2 && s.isOf(Items.GOLDEN_APPLE)) return i;
                }
            }
            if (p.getHungerManager().getFoodLevel() > val(1)) return -1;
            for (int i = 0; i < 9; i++) {
                ItemStack s = p.getInventory().getStack(i);
                if (s.get(DataComponentTypes.FOOD) == null || s.isOf(Items.ROTTEN_FLESH) || s.isOf(Items.SPIDER_EYE)
                    || s.isOf(Items.PUFFERFISH) || s.isOf(Items.POISONOUS_POTATO) || s.isOf(Items.CHORUS_FRUIT)
                    || s.isOf(Items.SUSPICIOUS_STEW) || s.isOf(Items.ENCHANTED_GOLDEN_APPLE)) continue;
                return i;
            }
            return -1;
        }

        @Override public void onDisable(MinecraftClient mc) {
            if (!eating) return;
            eating = false;
            mc.options.useKey.setPressed(false);
            if (mc.player != null && previous >= 0) mc.player.getInventory().selectedSlot = previous;
        }
    }

    static class AutoWalk extends Module {
        AutoWalk() { super("AutoWalk", Category.MOVEMENT); }

        @Override public void tick(MinecraftClient mc) { mc.options.forwardKey.setPressed(true); }

        @Override public void onDisable(MinecraftClient mc) { mc.options.forwardKey.setPressed(false); }
    }
}
