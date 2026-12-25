package dev.anarchia;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class MenuScreen extends Screen {
    private static Module.Category selected = Module.Category.COMBAT;

    public MenuScreen() {
        super(Text.literal("Anarchia Client"));
    }

    @Override protected void init() {
        int x = width / 2 - 150;
        int y = 40;
        for (Module.Category category : Module.Category.values()) {
            addDrawableChild(ButtonWidget.builder(Text.literal(category.name()), b -> {
                selected = category;
                clearAndInit();
            }).dimensions(x, y, 90, 20).build());
            y += 22;
        }
        y = 40;
        for (Module module : Modules.ALL) {
            if (module.category != selected) continue;
            addDrawableChild(ButtonWidget.builder(label(module), b -> {
                module.toggle();
                b.setMessage(label(module));
            }).dimensions(x + 100, y, 200, 20).build());
            y += 24;
        }
        if (selected == Module.Category.AUTOMATION) {
            TextFieldWidget field = new TextFieldWidget(textRenderer, x + 100, y, 200, 20, Text.literal("Bloco"));
            field.setMaxLength(100);
            field.setPlaceholder(Text.literal("ex: iron_ore"));
            addDrawableChild(field);
            addDrawableChild(ButtonWidget.builder(Text.literal("Adicionar / remover bloco"), b -> {
                Identifier id = Identifier.tryParse(field.getText().trim());
                if (id == null || !Registries.BLOCK.containsId(id)) return;
                if (!Modules.MINER.blocks.remove(id.toString())) Modules.MINER.blocks.add(id.toString());
                Config.save();
                clearAndInit();
            }).dimensions(x + 100, y + 24, 200, 20).build());
        }
    }

    private static Text label(Module module) {
        return Text.literal(module.name + (module.enabled ? ": ON" : ": OFF"));
    }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 20, 0xFFB388FF);
        if (selected == Module.Category.AUTOMATION) {
            int y = 116;
            for (String block : Modules.MINER.blocks) {
                ctx.drawTextWithShadow(textRenderer, block, width / 2 - 50, y, 0xFFCCCCCC);
                y += 10;
            }
        }
    }

    @Override public boolean shouldPause() {
        return false;
    }
}
