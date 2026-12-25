package io.github.saviugulosobut.anarchia.modules.combat;

import io.github.saviugulosobut.anarchia.module.Category;
import io.github.saviugulosobut.anarchia.module.Module;
import io.github.saviugulosobut.anarchia.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;

public class AutoTotem extends Module {
    private final Setting delay = add(Setting.num("Intervalo (ticks)", 2, 0, 20, 1));
    private int wait;

    public AutoTotem() { super("AutoTotem", "Mantém um totem na mão secundária", Category.COMBAT); }

    @Override
    public void tick(Minecraft mc) {
        if (wait > 0) { wait--; return; }
        var player = mc.player;
        if (player.isSpectator() || player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
        // Não mexe no inventário com um baú aberto ou item preso no cursor.
        if (player.containerMenu != player.inventoryMenu || !player.containerMenu.getCarried().isEmpty()) return;
        for (int i = 0; i < 36; i++) {
            if (!player.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) continue;
            int slot = i < 9 ? 36 + i : i;
            mc.gameMode.handleInventoryMouseClick(player.inventoryMenu.containerId, slot, 40, ClickType.SWAP, player);
            wait = delay.asInt();
            return;
        }
    }
}
