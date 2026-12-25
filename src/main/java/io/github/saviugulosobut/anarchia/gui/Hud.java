package io.github.saviugulosobut.anarchia.gui;

import io.github.saviugulosobut.anarchia.modules.automation.AutoMiner;
import io.github.saviugulosobut.anarchia.modules.render.RenderModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

public final class Hud {
    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.options.hideGui || !RenderModules.HUD.isEnabled()) return;

        List<String> lines = new ArrayList<>();
        lines.add("Anarchia");
        var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(player.getUUID());
        lines.add("FPS " + mc.getFps() + (info == null ? "" : "  Ping " + info.getLatency() + " ms"));
        lines.add(String.format("XYZ %.0f %.0f %.0f", player.getX(), player.getY(), player.getZ()));
        int totems = player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0;
        for (int i = 0; i < 36; i++) if (player.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) totems++;
        lines.add("Totens " + totems);
        StringBuilder armor = new StringBuilder("Armadura");
        for (ItemStack s : player.getArmorSlots()) {
            if (s.isDamageableItem()) armor.append(' ').append(100 * (s.getMaxDamage() - s.getDamageValue()) / s.getMaxDamage()).append('%');
        }
        lines.add(armor.toString());
        if (!AutoMiner.status.isEmpty()) lines.add("Miner: " + AutoMiner.status);

        int width = lines.stream().mapToInt(mc.font::width).max().orElse(0);
        g.fill(4, 4, width + 14, 10 + lines.size() * 11, 0x90101218);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(mc.font, lines.get(i), 9, 9 + i * 11, i == 0 ? 0xFF8B7CFF : 0xFFE6E6EE);
        }
    }
}
