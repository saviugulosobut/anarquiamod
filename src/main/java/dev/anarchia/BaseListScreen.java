package dev.anarchia;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Bases encontradas, da mais perto para a mais longe. Tocar em uma faz andar ate ela. */
class BaseListScreen extends Screen {
    private final Screen parent;
    private int page;

    BaseListScreen(Screen parent) {
        super(Text.literal("Bases"));
        this.parent = parent;
    }

    @Override protected void init() {
        BlockPos from = client.player.getBlockPos();
        List<BaseFinder.Find> finds = new ArrayList<>(Modules.FINDER.finds.values());
        finds.sort(Comparator.comparingDouble(f -> f.pos().getSquaredDistance(from)));
        int rows = Math.max(1, (height - 80) / 22);
        int pages = Math.max(1, (finds.size() + rows - 1) / rows);
        page = Math.max(0, Math.min(page, pages - 1));
        int x = width / 2 - 130;
        for (int i = page * rows; i < Math.min(finds.size(), (page + 1) * rows); i++) {
            BlockPos pos = finds.get(i).pos();
            String label = (int) Math.hypot(pos.getX() - from.getX(), pos.getZ() - from.getZ()) + "m  x "
                + pos.getX() + " y " + pos.getY() + " z " + pos.getZ() + " (" + finds.get(i).count() + ")";
            button(x, 28 + (i - page * rows) * 22, 260, label, () -> {
                Modules.FINDER.walkTo(client, pos);
                client.setScreen(null);
            });
        }
        int y = height - 48;
        button(x, y, 128, "< Anterior", () -> { page--; clearAndInit(); });
        button(x + 132, y, 128, "Proxima >", () -> { page++; clearAndInit(); });
        button(x, y + 22, 128, "Parar de andar", () -> Modules.FINDER.stopWalking(client));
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
        String title = Modules.FINDER.finds.isEmpty() ? "Nenhuma base encontrada ainda" : "Toque em uma base para andar ate ela";
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, Theme.accentColor());
    }

    @Override public void close() {
        client.setScreen(parent);
    }

    @Override public boolean shouldPause() {
        return false;
    }
}
