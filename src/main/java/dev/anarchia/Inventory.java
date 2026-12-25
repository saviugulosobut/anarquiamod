package dev.anarchia;

import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
import java.util.TreeSet;

final class Inventory {
    static class AutoSell extends Module {
        private int wait;

        AutoSell() {
            super("AutoSell", Category.AUTOMATION);
            option("SlotsLivres", 0, 0, 9, 1);
            option("Espera(s)", 30, 5, 300, 5);
            textName = "Comando";
            text = "sell all";
        }

        @Override public void tick(MinecraftClient mc) {
            if (wait > 0) { wait--; return; }
            if (mc.currentScreen != null) return;
            int empty = 0;
            for (int i = 0; i < 36; i++) if (mc.player.getInventory().getStack(i).isEmpty()) empty++;
            String command = text.strip();
            if (command.startsWith("/")) command = command.substring(1);
            if (empty > val(0) || command.isEmpty()) return;
            mc.player.networkHandler.sendChatCommand(command);
            wait = val(1) * 20;
        }
    }

    static class Manager extends Module {
        private int wait;

        Manager() {
            super("InvManager", Category.AUTOMATION);
            option("Atraso", 4, 1, 20, 1);
            choice("Hotbar", 0, "Nao", "Sim");
            list = new TreeSet<>();
            itemList = true;
        }

        @Override public void tick(MinecraftClient mc) {
            if (wait > 0) { wait--; return; }
            var p = mc.player;
            if (p.currentScreenHandler != p.playerScreenHandler || !p.currentScreenHandler.getCursorStack().isEmpty()) return;
            for (int i = val(1) == 1 ? 0 : 9; i < 36; i++) {
                ItemStack stack = p.getInventory().getStack(i);
                if (stack.isEmpty() || stack.hasEnchantments() || stack.contains(DataComponentTypes.CUSTOM_NAME)) continue;
                if (!list.contains(Registries.ITEM.getId(stack.getItem()).toString())) continue;
                // botao 1 = joga a pilha inteira
                mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, i < 9 ? i + 36 : i, 1, SlotActionType.THROW, p);
                wait = val(0);
                return;
            }
        }
    }
}
