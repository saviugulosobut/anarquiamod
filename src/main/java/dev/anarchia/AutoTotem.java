package dev.anarchia;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

public class AutoTotem extends Module {
    private int wait;
    boolean always; // AutoPlay ligado: totem sempre, sem mudar a config salva

    AutoTotem() {
        super("AutoTotem", Category.COMBAT);
        option("Vida", 36, 4, 36, 2);
        option("Atraso", 0, 0, 10, 1);
    }

    @Override public void tick(MinecraftClient mc) {
        if (mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) { wait = val(1); return; }
        if (wait > 0) { wait--; return; }
        refill(mc);
    }

    // chamado quando o servidor muda um slot, sem esperar o proximo tick (importa com lag)
    public void onSlotUpdate() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (enabled && val(1) == 0 && mc.player != null && mc.interactionManager != null) refill(mc);
    }

    private void refill(MinecraftClient mc) {
        var p = mc.player;
        if (p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING) || !always && p.getHealth() + p.getAbsorptionAmount() > val(0)) return;
        if (p.currentScreenHandler != p.playerScreenHandler || !p.currentScreenHandler.getCursorStack().isEmpty()) return;
        for (int i = 0; i < 36; i++) {
            if (!p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) continue;
            // slot 40 = mao secundaria
            mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, i < 9 ? i + 36 : i, 40, SlotActionType.SWAP, p);
            return;
        }
    }
}
