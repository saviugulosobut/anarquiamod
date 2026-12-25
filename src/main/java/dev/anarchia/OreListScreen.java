package dev.anarchia;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.List;

/** Veios encontrados, do mais perto para o mais longe. Tocar em um manda o AutoMiner ate ele. */
class OreListScreen extends Screen {
    private final Screen parent;
    private int page, total;

    OreListScreen(Screen parent) {
        super(Text.literal("Minerios"));
        this.parent = parent;
    }

    @Override protected void init() {
        BlockPos from = client.player.getBlockPos();
        // junta blocos a ate 4 de distancia no mesmo veio
        List<BlockPos> veins = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (BlockPos pos : Modules.MINER.found(client)) {
            int i = 0;
            while (i < veins.size() && veins.get(i).getSquaredDistance(pos) > 16) i++;
            if (i < veins.size()) counts.set(i, counts.get(i) + 1);
            else {
                veins.add(pos);
                counts.add(1);
            }
        }
        total = veins.size();
        int rows = Math.max(1, (height - 80) / 22);
        int pages = Math.max(1, (total + rows - 1) / rows);
        page = Math.max(0, Math.min(page, pages - 1));
        int x = width / 2 - 130;
        for (int i = page * rows; i < Math.min(total, (page + 1) * rows); i++) {
            BlockPos pos = veins.get(i);
            String name = Registries.BLOCK.getId(client.world.getBlockState(pos).getBlock()).getPath().replace("deepslate_", "");
            String label = counts.get(i) + "x " + name + "  " + (int) Math.sqrt(pos.getSquaredDistance(from)) + "m  "
                + pos.getX() + " " + pos.getY() + " " + pos.getZ();
            button(x, 28 + (i - page * rows) * 22, 260, label, () -> {
                Modules.MINER.goTo(client, pos);
                client.setScreen(null);
            });
        }
        int y = height - 48;
        button(x, y, 128, "< Anterior", () -> { page--; clearAndInit(); });
        button(x + 132, y, 128, "Proxima >", () -> { page++; clearAndInit(); });
        button(x, y + 22, 128, "Atualizar", this::clearAndInit);
        button(x + 132, y + 22, 128, "Voltar", this::close);
    }

    private void button(int x, int y, int w, String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xE0101014);
    }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        String title = !Modules.MINER.enabled ? "Ligue o AutoMiner para procurar"
            : total == 0 ? "Procurando... toque em Atualizar" : total + " veios encontrados";
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, Theme.accentColor());
    }

    @Override public void close() {
        client.setScreen(parent);
    }

    @Override public boolean shouldPause() {
        return false;
    }
}
