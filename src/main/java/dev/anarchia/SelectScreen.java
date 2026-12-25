package dev.anarchia;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Escolhe blocos ou itens, com pesquisa por nome ou id. */
class SelectScreen extends Screen {
    private record Entry(String id, String label, ItemStack icon) {}

    private final Screen parent;
    private final Module module;
    private final List<Entry> all = new ArrayList<>(), shown = new ArrayList<>();
    private String search = "";
    private int scroll;

    SelectScreen(Screen parent, Module module) {
        super(Text.literal("Escolher"));
        this.parent = parent;
        this.module = module;
        if (module.itemList) {
            Registries.ITEM.forEach(item -> all.add(new Entry(Registries.ITEM.getId(item).toString(),
                item.getName().getString(), new ItemStack(item))));
        } else {
            Registries.BLOCK.forEach(block -> {
                Identifier id = Registries.BLOCK.getId(block);
                all.add(new Entry(id.toString(), block.getName().getString(), new ItemStack(block.asItem())));
            });
        }
    }

    @Override protected void init() {
        int x = width / 2 - 130;
        TextFieldWidget field = new TextFieldWidget(textRenderer, x, 8, 200, 20, Text.literal("Pesquisar"));
        field.setText(search);
        field.setChangedListener(v -> { search = v; filter(); });
        addDrawableChild(field);
        setInitialFocus(field);
        addDrawableChild(ButtonWidget.builder(Text.literal("Voltar"), b -> close()).dimensions(x + 204, 8, 56, 20).build());
        filter();
    }

    // marcados primeiro
    private void filter() {
        String q = search.toLowerCase(Locale.ROOT);
        shown.clear();
        all.stream().filter(e -> e.id().contains(q) || e.label().toLowerCase(Locale.ROOT).contains(q))
            .sorted(Comparator.comparing((Entry e) -> !module.list.contains(e.id()))).forEach(shown::add);
        scroll = 0;
    }

    private int rows() {
        return Math.max(1, (height - 40) / 20);
    }

    @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xE0101014);
    }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int x = width / 2 - 130;
        for (int i = 0; i < rows() && scroll + i < shown.size(); i++) {
            Entry e = shown.get(scroll + i);
            int y = 34 + i * 20;
            boolean on = module.list.contains(e.id());
            ctx.fill(x, y, x + 260, y + 19, on ? 0xFF2F4F3A : 0xFF1F1F26);
            ctx.drawItem(e.icon(), x + 2, y + 1);
            ctx.drawText(textRenderer, e.label(), x + 24, y + 6, 0xFFFFFFFF, false);
            if (on) ctx.drawText(textRenderer, "x", x + 248, y + 6, 0xFF55FF77, false);
        }
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        int x = width / 2 - 130, row = (int) Math.floor((mouseY - 34) / 20);
        if (button != 0 || mouseX < x || mouseX >= x + 260 || row < 0 || row >= rows() || scroll + row >= shown.size()) return false;
        String id = shown.get(scroll + row).id();
        if (!module.list.remove(id)) module.list.add(id);
        module.onSettingChanged();
        Config.save();
        return true;
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = MathHelper.clamp(scroll - (int) (vertical * 3), 0, Math.max(0, shown.size() - rows()));
        return true;
    }

    @Override public void close() {
        client.setScreen(parent);
    }

    @Override public boolean shouldPause() {
        return false;
    }
}
