package dev.anarchia.pvp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.SwordItem;
import net.minecraft.screen.slot.SlotActionType;
import java.util.function.Predicate;

/** Traz itens de combate do inventario para espacos VAZIOS da hotbar: nunca tira nada do lugar. */
public final class HotbarManager {
    private int wait;

    public void tick(MinecraftClient mc, int mode) {
        if (wait > 0) {
            wait--;
            return;
        }
        var player = mc.player;
        if (player.isUsingItem() || player.currentScreenHandler != player.playerScreenHandler
                || !player.currentScreenHandler.getCursorStack().isEmpty()) return;
        boolean crystal = mode == Decision.AUTO || mode == Decision.CRYSTAL;
        boolean anchor = (mode == Decision.AUTO || mode == Decision.ANCHOR) && AnchorCombat.usable(mc);
        boolean moved = bring(mc, stack -> stack instanceof SwordItem)
            || bring(mc, is(Items.GOLDEN_APPLE).or(is(Items.ENCHANTED_GOLDEN_APPLE)))
            || crystal && (bring(mc, is(Items.END_CRYSTAL)) || bring(mc, is(Items.OBSIDIAN)))
            || anchor && (bring(mc, is(Items.RESPAWN_ANCHOR)) || bring(mc, is(Items.GLOWSTONE)));
        // um movimento por vez, dando tempo do servidor confirmar
        if (moved) wait = 5;
    }

    private static Predicate<Item> is(Item wanted) {
        return item -> item == wanted;
    }

    private static boolean bring(MinecraftClient mc, Predicate<Item> wanted) {
        var inventory = mc.player.getInventory();
        int empty = -1;
        for (int i = 0; i < 9; i++) {
            var stack = inventory.getStack(i);
            if (stack.isEmpty()) {
                if (empty < 0) empty = i;
            } else if (wanted.test(stack.getItem())) {
                return false;
            }
        }
        if (empty < 0) return false;
        for (int i = 9; i < 36; i++) {
            var stack = inventory.getStack(i);
            if (stack.isEmpty() || !wanted.test(stack.getItem())) continue;
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, i, empty, SlotActionType.SWAP, mc.player);
            return true;
        }
        return false;
    }
}
