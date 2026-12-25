package dev.anarchia;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import java.util.List;

/** Salvar, carregar, exportar e importar configuracoes. */
class ProfilesScreen extends Screen {
    private final Screen parent;
    private String name = "";
    private int page;

    ProfilesScreen(Screen parent) {
        super(Text.literal("Perfis"));
        this.parent = parent;
    }

    @Override protected void init() {
        int x = width / 2 - 130;
        TextFieldWidget field = new TextFieldWidget(textRenderer, x, 24, 180, 20, Text.literal("Nome"));
        field.setMaxLength(32);
        field.setText(name);
        field.setChangedListener(v -> name = v);
        addDrawableChild(field);
        button(x + 184, 24, 76, "Salvar", () -> {
            String clean = name.replaceAll("[^A-Za-z0-9_-]", "");
            Theme.notify(!clean.isEmpty() && Config.saveProfile(clean) ? "Perfil salvo" : "Nome invalido ou falha ao salvar");
            clearAndInit();
        });
        List<String> profiles = Config.profiles();
        int pages = Math.max(1, (profiles.size() + 4) / 5);
        page %= pages;
        for (int i = 0; i < 5 && page * 5 + i < profiles.size(); i++) {
            String profile = profiles.get(page * 5 + i);
            int y = 48 + i * 22;
            button(x, y, 200, "Carregar " + profile,
                () -> Theme.notify(Config.loadProfile(profile) ? "Perfil carregado" : "Falha ao carregar"));
            button(x + 204, y, 56, "Apagar", () -> { Config.deleteProfile(profile); clearAndInit(); });
        }
        if (pages > 1) button(x, 158, 260, "Pagina " + (page + 1) + "/" + pages, () -> { page++; clearAndInit(); });
        button(x, 180, 128, "Exportar (copiar)", () -> {
            client.keyboard.setClipboard(Config.export());
            Theme.notify("Config copiada");
        });
        button(x + 132, 180, 128, "Importar (colar)", () -> Theme.notify(
            Config.importJson(client.keyboard.getClipboard(), true) ? "Config importada" : "Texto invalido"));
        button(x, 202, 260, "Voltar", this::close);
    }

    private void button(int x, int y, int w, String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xE0101014);
    }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, "Perfis", width / 2, 10, Theme.accentColor());
        Theme.drawNotes(ctx);
    }

    @Override public void close() {
        client.setScreen(parent);
    }

    @Override public boolean shouldPause() {
        return false;
    }
}
