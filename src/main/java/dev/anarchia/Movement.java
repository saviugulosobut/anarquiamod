package dev.anarchia;

import dev.anarchia.mixin.ClientAccessor;
import dev.anarchia.mixin.InteractionAccessor;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

final class Movement {
    static class AutoJump extends Module {
        AutoJump() {
            super("AutoJump", Category.MOVEMENT);
            desc = "Pula ao bater em um bloco andando para frente.";
        }

        @Override public void tick(MinecraftClient mc) {
            var p = mc.player;
            if (p.isOnGround() && p.horizontalCollision && p.forwardSpeed > 0 && !p.isSneaking()) p.jump();
        }
    }

    static class ElytraHelper extends Module {
        private int wait;

        ElytraHelper() {
            super("ElytraHelper", Category.MOVEMENT);
            choice("AutoAbrir", 1, "Nao", "Sim");
            choice("Foguete", 0, "Nao", "Sim");
            desc = "Abre a elytra na queda. Foguete: usa o da mao secundaria quando o voo fica lento.";
        }

        @Override public void tick(MinecraftClient mc) {
            var p = mc.player;
            if (wait > 0) wait--;
            if (p.isFallFlying()) {
                if (val(1) == 1 && wait == 0 && mc.currentScreen == null && p.getVelocity().lengthSquared() < 0.5
                        && p.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
                    mc.interactionManager.interactItem(p, Hand.OFF_HAND);
                    wait = 40;
                }
            } else if (val(0) == 1 && p.fallDistance > 3 && p.checkFallFlying()) {
                p.networkHandler.sendPacket(new ClientCommandC2SPacket(p, ClientCommandC2SPacket.Mode.START_FALL_FLYING));
            }
        }
    }

    static class AntiAfk extends Module {
        private int ticks;

        AntiAfk() {
            super("AntiAFK", Category.PLAYER);
            option("Intervalo(s)", 30, 5, 120, 5);
            desc = "Gira a camera e balanca o braco de tempos em tempos.";
        }

        @Override public void tick(MinecraftClient mc) {
            if (++ticks < value * 20 || mc.currentScreen != null) return;
            ticks = 0;
            mc.player.setYaw(mc.player.getYaw() + 20);
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    static class AutoTool extends Module {
        AutoTool() {
            super("AutoTool", Category.PLAYER);
            desc = "Ao quebrar um bloco, seleciona a ferramenta mais rapida da hotbar.";
        }

        @Override public void tick(MinecraftClient mc) {
            if (mc.currentScreen != null || Extras.eating || !mc.options.attackKey.isPressed()) return;
            if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
            BlockState state = mc.world.getBlockState(hit.getBlockPos());
            var inventory = mc.player.getInventory();
            int best = inventory.selectedSlot;
            float bestSpeed = inventory.getStack(best).getMiningSpeedMultiplier(state);
            for (int i = 0; i < 9; i++) {
                ItemStack stack = inventory.getStack(i);
                if (stack.isDamageable() && left(stack) <= 10) continue;
                float speed = stack.getMiningSpeedMultiplier(state);
                if (speed > bestSpeed) {
                    best = i;
                    bestSpeed = speed;
                }
            }
            inventory.selectedSlot = best;
        }
    }

    static class FastPlace extends Module {
        FastPlace() {
            super("FastPlace", Category.PLAYER);
            desc = "Remove a espera entre usos ao segurar o botao direito.";
        }

        @Override public void tick(MinecraftClient mc) {
            ((ClientAccessor) mc).anarchia$setItemUseCooldown(0);
        }
    }

    static class FastBreak extends Module {
        FastBreak() {
            super("FastBreak", Category.PLAYER);
            desc = "Remove a pausa entre um bloco e outro. Nao muda a velocidade de cada bloco.";
        }

        @Override public void tick(MinecraftClient mc) {
            ((InteractionAccessor) mc.interactionManager).anarchia$setBlockBreakingCooldown(0);
        }
    }

    static class AutoReplenish extends Module {
        private int wait;

        AutoReplenish() {
            super("AutoReplenish", Category.PLAYER);
            option("Minimo", 8, 1, 32, 1);
            desc = "Repoe pilhas da hotbar com itens iguais do inventario.";
        }

        @Override public void tick(MinecraftClient mc) {
            if (wait > 0) { wait--; return; }
            var p = mc.player;
            if (mc.currentScreen != null || !p.playerScreenHandler.getCursorStack().isEmpty()) return;
            for (int i = 0; i < 9; i++) {
                ItemStack stack = p.getInventory().getStack(i);
                if (stack.isEmpty() || !stack.isStackable() || stack.getCount() > value || stack.getCount() >= stack.getMaxCount()) continue;
                for (int j = 9; j < 36; j++) {
                    if (!ItemStack.areItemsAndComponentsEqual(stack, p.getInventory().getStack(j))) continue;
                    mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, j, 0, SlotActionType.QUICK_MOVE, p);
                    wait = 10;
                    return;
                }
            }
        }
    }

    static class ItemSaver extends Module {
        ItemSaver() {
            super("ItemSaver", Category.PLAYER);
            option("Reserva", 10, 2, 100, 2);
            desc = "Troca de slot quando o item na mao esta quase quebrando.";
        }

        @Override public void tick(MinecraftClient mc) {
            ItemStack held = mc.player.getMainHandStack();
            if (!held.isDamageable() || left(held) > value) return;
            var inventory = mc.player.getInventory();
            for (int i = 0; i < 9; i++) {
                if (inventory.getStack(i).isDamageable()) continue;
                inventory.selectedSlot = i;
                mc.player.sendMessage(Text.literal("ItemSaver: item guardado"), true);
                return;
            }
            mc.options.attackKey.setPressed(false);
            mc.options.useKey.setPressed(false);
        }
    }

    static class DurabilityAlert extends Module {
        private int wait;

        DurabilityAlert() {
            super("AvisoDurabilidade", Category.PLAYER);
            option("Limite%", 10, 5, 50, 5);
            desc = "Avisa quando o item de uma das maos esta com pouca durabilidade.";
        }

        @Override public void tick(MinecraftClient mc) {
            if (wait > 0) { wait--; return; }
            for (Hand hand : Hand.values()) {
                ItemStack stack = mc.player.getStackInHand(hand);
                if (!stack.isDamageable() || left(stack) * 100 / stack.getMaxDamage() > value) continue;
                mc.player.sendMessage(Text.literal("Durabilidade baixa: " + stack.getName().getString() + " (" + left(stack) + ")"), true);
                wait = 100;
                return;
            }
        }
    }

    private static int left(ItemStack stack) {
        return stack.getMaxDamage() - stack.getDamage();
    }
}
