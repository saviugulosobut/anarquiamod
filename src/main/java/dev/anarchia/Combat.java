package dev.anarchia;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.MaceItem;
import net.minecraft.item.SwordItem;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import java.util.ArrayList;
import java.util.List;

final class Combat {
    // ao segurar ataque mirando em um ser vivo, pega a melhor arma da hotbar
    static class AutoWeapon extends Module {
        AutoWeapon() {
            super("AutoWeapon", Category.COMBAT);
            choice("Preferir", 0, "Espada", "Machado", "Maca");
        }

        @Override public void tick(MinecraftClient mc) {
            if (mc.currentScreen != null || Extras.eating || !mc.options.attackKey.isPressed()) return;
            if (!(mc.targetedEntity instanceof LivingEntity)) return;
            var inventory = mc.player.getInventory();
            int best = -1, bestScore = 0;
            for (int i = 0; i < 9; i++) {
                int score = score(inventory.getStack(i));
                if (score > bestScore) {
                    best = i;
                    bestScore = score;
                }
            }
            if (best >= 0) inventory.selectedSlot = best;
        }

        private int score(ItemStack stack) {
            int type = stack.getItem() instanceof SwordItem ? 0 : stack.getItem() instanceof AxeItem ? 1
                : stack.getItem() instanceof MaceItem ? 2 : -1;
            if (type < 0 || stack.getMaxDamage() - stack.getDamage() <= 10) return 0;
            int levels = stack.getEnchantments().getEnchantmentEntries().stream().mapToInt(e -> e.getIntValue()).sum();
            // durabilidade maxima serve para comparar o material
            return (type == value ? 100000 : 0) + stack.getMaxDamage() + levels * 50;
        }
    }

    // quebra so o cristal que esta na mira
    static class CrystalAssist extends Module {
        private int wait;

        CrystalAssist() {
            super("CrystalAssist", Category.COMBAT);
            option("Atraso", 4, 0, 20, 1);
            option("VidaMinima", 10, 0, 36, 2);
        }

        @Override public void tick(MinecraftClient mc) {
            if (wait > 0) { wait--; return; }
            var p = mc.player;
            if (mc.currentScreen != null || p.isUsingItem() || !(mc.targetedEntity instanceof EndCrystalEntity crystal)) return;
            if (p.getHealth() + p.getAbsorptionAmount() < val(1)) return;
            mc.interactionManager.attackEntity(p, crystal);
            p.swingHand(Hand.MAIN_HAND);
            wait = val(0);
        }
    }

    static class ArmorAlert extends Module {
        private int wait;

        ArmorAlert() {
            super("AvisoArmadura", Category.COMBAT);
            option("Limite%", 15, 5, 50, 5);
        }

        @Override public void tick(MinecraftClient mc) {
            if (wait > 0) { wait--; return; }
            for (int i = 0; i < 4; i++) {
                ItemStack stack = mc.player.getInventory().getArmorStack(i);
                if (!stack.isDamageable() || percent(stack) > value) continue;
                mc.player.sendMessage(Text.literal("Armadura fraca: " + stack.getName().getString() + " " + percent(stack) + "%"), true);
                wait = 100;
                return;
            }
        }
    }

    static class CombatHud extends Module {
        CombatHud() {
            super("CombatHUD", Category.COMBAT);
            HudRenderCallback.EVENT.register((ctx, tickCounter) -> draw(ctx));
        }

        private void draw(DrawContext ctx) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (!enabled || mc.player == null || mc.options.hudHidden) return;
            var inventory = mc.player.getInventory();
            List<String> lines = new ArrayList<>();
            lines.add("Totens " + inventory.count(Items.TOTEM_OF_UNDYING));
            lines.add("Gapples " + inventory.count(Items.GOLDEN_APPLE) + " / " + inventory.count(Items.ENCHANTED_GOLDEN_APPLE));
            lines.add("Cristais " + inventory.count(Items.END_CRYSTAL));
            lines.add("Obsidiana " + inventory.count(Items.OBSIDIAN));
            lines.add("XP " + inventory.count(Items.EXPERIENCE_BOTTLE));
            StringBuilder armor = new StringBuilder("Armadura");
            for (int i = 3; i >= 0; i--) {
                ItemStack stack = inventory.getArmorStack(i);
                armor.append(' ').append(stack.isDamageable() ? percent(stack) + "%" : "-");
            }
            lines.add(armor.toString());
            if (mc.targetedEntity instanceof LivingEntity target) {
                lines.add(String.format("%s %.1f HP %.1fm", target.getName().getString(),
                    target.getHealth() + target.getAbsorptionAmount(), mc.player.distanceTo(target)));
            }
            int y = 4;
            for (String line : lines) {
                ctx.drawTextWithShadow(mc.textRenderer, line,
                    ctx.getScaledWindowWidth() - mc.textRenderer.getWidth(line) - 4, y, 0xFFFFFFFF);
                y += 11;
            }
        }
    }

    private static int percent(ItemStack stack) {
        return (stack.getMaxDamage() - stack.getDamage()) * 100 / stack.getMaxDamage();
    }
}
