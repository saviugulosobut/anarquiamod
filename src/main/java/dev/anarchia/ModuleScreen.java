package dev.anarchia;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Descricao, tecla e opcoes de um modulo. */
class ModuleScreen extends Screen {
    private final Screen parent;
    private final Module module;
    private boolean waiting;
    private int firstSetting, textY;

    ModuleScreen(Screen parent, Module module) {
        super(Text.literal(module.name));
        this.parent = parent;
        this.module = module;
    }

    @Override protected void init() {
        int x = width / 2 - 130, y = 52;
        button(x, y, 128, module.enabled ? "Ligado" : "Desligado", () -> { module.toggle(); clearAndInit(); });
        button(x + 132, y, 128, waiting ? "Aperte (Esc limpa)" : "Tecla: " + Anarchia.keyName(module.key),
            () -> { waiting = true; clearAndInit(); });
        y += 22;
        firstSetting = y;
        for (Module.Setting s : module.settings) {
            button(x, y, 24, "-", () -> module.change(s, -1));
            button(x + 236, y, 24, "+", () -> module.change(s, 1));
            y += 22;
        }
        if (module.textName != null) {
            textY = y;
            TextFieldWidget field = new TextFieldWidget(textRenderer, x + 70, y, 190, 20, Text.literal(module.textName));
            field.setMaxLength(100);
            field.setText(module.text);
            field.setChangedListener(v -> module.text = v);
            addDrawableChild(field);
            y += 22;
        }
        if (module.list != null) {
            boolean miner = module == Modules.MINER;
            button(x, y, miner ? 128 : 260, (module.itemList ? "Escolher itens (" : "Escolher blocos (") + module.list.size() + ")",
                () -> client.setScreen(new SelectScreen(this, module)));
            if (miner) button(x + 132, y, 128, "Lista de minerios", () -> client.setScreen(new OreListScreen(this)));
            y += 22;
        }
        if (module == Modules.FINDER) {
            button(x, y, 128, "Lista de bases", () -> client.setScreen(new BaseListScreen(this)));
            button(x + 132, y, 128, "Limpar resultados", Modules.FINDER::clear);
            y += 22;
        }
        button(x, y, 260, "Voltar", this::close);
    }

    private void button(int x, int y, int w, String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xE0101014);
    }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int x = width / 2 - 130;
        ctx.drawText(textRenderer, module.name, x, 12, Theme.accentColor(), false);
        ctx.drawTextWrapped(textRenderer, Text.literal(module.desc), x, 26, 260, 0xFFBBBBCC);
        int y = firstSetting + 6;
        for (Module.Setting s : module.settings) {
            ctx.drawCenteredTextWithShadow(textRenderer, s.name + ": " + s.show(), width / 2, y, 0xFFFFFFFF);
            y += 22;
        }
        if (module.textName != null) ctx.drawText(textRenderer, module.textName, x, textY + 6, 0xFFFFFFFF, false);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!waiting) return super.keyPressed(keyCode, scanCode, modifiers);
        module.key = keyCode == GLFW.GLFW_KEY_ESCAPE ? -1 : keyCode;
        module.held = true;
        waiting = false;
        Config.save();
        clearAndInit();
        return true;
    }

    @Override public void close() {
        Config.save();
        client.setScreen(parent);
    }

    @Override public boolean shouldPause() {
        return false;
    }
}
