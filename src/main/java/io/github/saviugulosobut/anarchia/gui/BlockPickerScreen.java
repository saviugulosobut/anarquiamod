package io.github.saviugulosobut.anarchia.gui;

import io.github.saviugulosobut.anarchia.config.Config;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.List;

public class BlockPickerScreen extends Screen {
    private final Screen parent;
    private String search = "";
    private int scroll;
    private List<Block> results;

    public BlockPickerScreen(Screen parent) {
        super(Component.literal("Blocos"));
        this.parent = parent;
        filter();
    }

    private static String id(Block b) { return BuiltInRegistries.BLOCK.getKey(b).toString(); }

    private void filter() {
        String q = search.toLowerCase();
        results = BuiltInRegistries.BLOCK.stream()
                .filter(b -> b.asItem() != net.minecraft.world.item.Items.AIR)
                .filter(b -> b.getName().getString().toLowerCase().contains(q) || id(b).contains(q))
                .sorted(Comparator.comparing((Block b) -> !Config.MINER_BLOCKS.contains(id(b))))
                .toList();
        scroll = 0;
    }

    private int left() { return width / 2 - 120; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0xD00C0D12);
        g.drawString(font, search.isEmpty() ? "Pesquise um bloco (ESC volta)" : search + "_", left(), 12, 0xFFE6E6EE);
        for (int i = scroll, y = 28; i < results.size() && y < height - 20; i++, y += 20) {
            Block b = results.get(i);
            boolean on = Config.MINER_BLOCKS.contains(id(b));
            g.fill(left(), y, left() + 240, y + 18, on ? 0xFF3A3470 : 0xFF1B1C26);
            g.renderItem(new ItemStack(b), left() + 2, y + 1);
            g.drawString(font, b.getName(), left() + 24, y + 5, 0xFFE6E6EE);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (mx < left() || mx > left() + 240 || my < 28) return false;
        int i = scroll + (int) (my - 28) / 20;
        if (i >= results.size()) return false;
        String blockId = id(results.get(i));
        if (!Config.MINER_BLOCKS.remove(blockId)) Config.MINER_BLOCKS.add(blockId);
        Config.save();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Math.max(0, Math.min(results.size() - 1, scroll - (int) sy * 3));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            filter();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        search += c;
        filter();
        return true;
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}
