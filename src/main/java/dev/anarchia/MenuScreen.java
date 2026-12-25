package dev.anarchia;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Menu desenhado a mao: cada quadro registra as areas clicaveis em "hits". */
public class MenuScreen extends Screen {
    private static final int W = 420, H = 260;
    private static final Module.Category[] CATEGORIES = Module.Category.values();
    private static final int SETTINGS = CATEGORIES.length;
    private static int selected;

    private record Hit(int x, int y, int w, int h, Runnable action) {}
    private final List<Hit> hits = new ArrayList<>();
    private final Map<Module, Float> knobs = new HashMap<>();
    private final long opened = Util.getMeasuringTimeMs();
    private String search = "", block = "";
    private boolean typingBlock, draggingScale;
    private float pendingScale = Theme.scale;
    private int dropdown, scroll, maxScroll, viewTop = 32;
    private float s = 1, ox, oy;

    public MenuScreen() {
        super(Text.literal("Anarchia Client"));
    }

    @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0x90000000);
    }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        hits.clear();
        var c = Theme.colors();
        float t = Theme.animations ? Math.min(1f, (Util.getMeasuringTimeMs() - opened) / 150f) : 1f;
        s = Math.min(Theme.scale, Math.min(width / (W + 8f), height / (H + 8f)));
        ox = (width - W * s) / 2;
        oy = (height - H * s) / 2 + (1 - t) * 12;
        int mx = (int) ((mouseX - ox) / s), my = (int) ((mouseY - oy) / s);

        ctx.getMatrices().push();
        ctx.getMatrices().translate(ox, oy, 0);
        ctx.getMatrices().scale(s, s, 1);
        ctx.fill(0, 0, W, H, c.background());
        ctx.fill(0, 0, 96, H, c.sidebar());
        text(ctx, "ANARCHIA", 10, 12, Theme.accentColor());

        for (int i = 0; i <= SETTINGS; i++) {
            int index = i, y = 34 + i * 22;
            String name = i == SETTINGS ? "Settings" : pretty(CATEGORIES[i]);
            boolean active = search.isEmpty() && selected == i;
            if (active || inside(mx, my, 4, y, 88, 20)) ctx.fill(4, y, 92, y + 20, c.hover());
            if (active) ctx.fill(4, y, 6, y + 20, Theme.accentColor());
            text(ctx, name, 12, y + 6, active ? c.text() : c.muted());
            hit(4, y, 88, 20, () -> {
                selected = index;
                search = "";
                scroll = 0;
                dropdown = 0;
                typingBlock = false;
            });
        }

        ctx.fill(104, 8, 412, 26, c.card());
        if (!typingBlock) ctx.fill(104, 25, 412, 26, Theme.accentColor());
        text(ctx, search.isEmpty() ? "Pesquisar modulo..." : search + "_", 110, 13, search.isEmpty() ? c.muted() : c.text());
        hit(104, 8, 308, 18, () -> typingBlock = false);

        if (search.isEmpty() && selected == SETTINGS) settings(ctx, mx, my);
        else modules(ctx, mx, my, delta);
        ctx.getMatrices().pop();
        Theme.drawNotes(ctx);
    }

    // botoes de perfil no topo da pagina Performance
    private void profiles(DrawContext ctx, int mx, int my) {
        var c = Theme.colors();
        for (int i = 0; i <= Perf.PROFILES.size(); i++) {
            int x = 104 + i * 62;
            var profile = i < Perf.PROFILES.size() ? Perf.PROFILES.get(i) : null;
            ctx.fill(x, 32, x + 60, 52, inside(mx, my, x, 32, 60, 20) ? c.hover() : c.card());
            ctx.fill(x, 51, x + 60, 52, Theme.accentColor());
            text(ctx, profile == null ? "Restaurar" : profile.name(), x + 6, 38, c.text());
            hit(x, 32, 60, 20, profile == null ? Perf::restore : () -> Perf.apply(profile));
        }
    }

    private void modules(DrawContext ctx, int mx, int my, float delta) {
        var c = Theme.colors();
        String query = search.toLowerCase(Locale.ROOT);
        Module.Category category = query.isEmpty() && selected < SETTINGS ? CATEGORIES[selected] : null;
        boolean editor = category == Module.Category.AUTOMATION;
        viewTop = 32;
        if (category == Module.Category.PERFORMANCE) {
            profiles(ctx, mx, my);
            viewTop = 56;
        }
        ctx.enableScissor((int) (ox + 100 * s), (int) (oy + viewTop * s), (int) (ox + 416 * s), (int) (oy + 252 * s));
        int n = 0;
        for (Module m : Modules.ALL) {
            if (query.isEmpty() ? m.category != category : !m.name.toLowerCase(Locale.ROOT).contains(query)) continue;
            int x = 104 + (n % 2) * 158, y = viewTop + (n / 2) * 38 - scroll;
            n++;
            boolean hover = inside(mx, my, x, y, 150, 34) && my >= viewTop && my < 252;
            ctx.fill(x, y, x + 150, y + 34, hover ? c.hover() : c.card());
            text(ctx, m.name, x + 8, y + 7, c.text());
            text(ctx, m.optName == null ? pretty(m.category) : m.optName + " " + m.value, x + 8, y + 21, c.muted());
            float goal = m.enabled ? 1 : 0;
            float knob = knobs.getOrDefault(m, goal);
            knob = Theme.animations ? knob + (goal - knob) * Math.min(1f, delta * 0.5f) : goal;
            knobs.put(m, knob);
            toggle(ctx, x + 118, y + 5, knob, m.enabled);
            viewHit(x, y, 150, 34, m::toggle);
            if (m.optName != null) {
                // registrados depois do card, entao tem prioridade no clique
                small(ctx, x + 92, y + 19, "-", () -> m.change(-1));
                small(ctx, x + 120, y + 19, "+", () -> m.change(1));
            }
        }
        int end = viewTop + ((n + 1) / 2) * 38 - scroll;
        if (n == 0) {
            text(ctx, query.isEmpty() ? "Nenhum modulo nesta categoria ainda" : "Nada encontrado", 108, 40, c.muted());
            end = 56 - scroll;
        }
        if (editor) {
            text(ctx, "Blocos do AutoMiner (clique no X para remover)", 104, end + 4, c.muted());
            int y = end + 18;
            ctx.fill(104, y, 392, y + 18, c.card());
            if (typingBlock) ctx.fill(104, y + 17, 392, y + 18, Theme.accentColor());
            text(ctx, block.isEmpty() && !typingBlock ? "ex: iron_ore" : block + (typingBlock ? "_" : ""), 110, y + 5,
                block.isEmpty() ? c.muted() : c.text());
            viewHit(104, y, 288, 18, () -> typingBlock = true);
            ctx.fill(394, y, 412, y + 18, Theme.accentColor());
            text(ctx, "+", 400, y + 5, 0xFFFFFFFF);
            viewHit(394, y, 18, 18, this::addBlock);
            y += 22;
            for (String id : Modules.MINER.blocks) {
                ctx.fill(104, y, 412, y + 16, c.card());
                text(ctx, id, 110, y + 4, c.text());
                text(ctx, "X", 400, y + 4, 0xFFEF4444);
                viewHit(394, y, 18, 16, () -> {
                    Modules.MINER.blocks.remove(id);
                    Config.save();
                });
                y += 18;
            }
            end = y;
        }
        ctx.disableScissor();
        maxScroll = Math.max(0, end + scroll - 252);
        scroll = Math.min(scroll, maxScroll);
    }

    private void small(DrawContext ctx, int x, int y, String label, Runnable action) {
        ctx.fill(x, y, x + 22, y + 13, Theme.colors().sidebar());
        text(ctx, label, x + 8, y + 3, Theme.colors().text());
        viewHit(x, y, 22, 13, action);
    }

    private void settings(DrawContext ctx, int mx, int my) {
        var c = Theme.colors();
        String[] labels = {"Tema", "Cor", "Escala", "Animacoes", "Notificacoes"};
        for (int i = 0; i < labels.length; i++) {
            int y = 34 + i * 28;
            ctx.fill(104, y, 412, y + 24, c.card());
            text(ctx, labels[i], 112, y + 8, c.text());
        }
        button(ctx, 300, 37, Theme.colors().name(), () -> dropdown = dropdown == 1 ? 0 : 1);
        button(ctx, 300, 65, Theme.ACCENTS.get(Theme.accent).name(), () -> dropdown = dropdown == 2 ? 0 : 2);

        // escala: 0.75 a 1.5, aplicada ao soltar o mouse
        float f = (pendingScale - 0.75f) / 0.75f;
        ctx.fill(230, 101, 370, 103, c.hover());
        ctx.fill(230, 101, 230 + (int) (140 * f), 103, Theme.accentColor());
        ctx.fill(227 + (int) (140 * f), 96, 233 + (int) (140 * f), 108, Theme.accentColor());
        text(ctx, String.format(Locale.ROOT, "%.2fx", pendingScale), 378, 98, c.muted());
        hit(227, 94, 146, 16, () -> draggingScale = true);

        toggle(ctx, 380, 124, Theme.animations ? 1 : 0, Theme.animations);
        hit(104, 118, 308, 24, () -> { Theme.animations = !Theme.animations; Config.save(); });
        toggle(ctx, 380, 152, Theme.notifications ? 1 : 0, Theme.notifications);
        hit(104, 146, 308, 24, () -> { Theme.notifications = !Theme.notifications; Config.save(); });

        if (dropdown == 0) return;
        boolean themes = dropdown == 1;
        int count = themes ? Theme.PALETTES.size() : Theme.ACCENTS.size();
        int top = themes ? 55 : 83;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 100);
        for (int i = 0; i < count; i++) {
            int index = i, y = top + i * 18;
            ctx.fill(300, y, 404, y + 18, inside(mx, my, 300, y, 104, 18) ? c.hover() : c.sidebar());
            text(ctx, themes ? Theme.PALETTES.get(i).name() : Theme.ACCENTS.get(i).name(), 308, y + 5,
                themes ? c.text() : Theme.ACCENTS.get(i).color());
            hit(300, y, 104, 18, () -> {
                if (themes) Theme.palette = index;
                else Theme.accent = index;
                dropdown = 0;
                Config.save();
            });
        }
        ctx.getMatrices().pop();
    }

    private void button(DrawContext ctx, int x, int y, String label, Runnable action) {
        ctx.fill(x, y, x + 104, y + 18, Theme.colors().hover());
        text(ctx, label, x + 8, y + 5, Theme.colors().text());
        text(ctx, "v", x + 92, y + 5, Theme.colors().muted());
        hit(x, y, 104, 18, action);
    }

    private void toggle(DrawContext ctx, int x, int y, float knob, boolean on) {
        ctx.fill(x, y, x + 24, y + 12, on ? Theme.accentColor() : 0xFF55555F);
        int k = x + 2 + Math.round(knob * 12);
        ctx.fill(k, y + 2, k + 8, y + 10, 0xFFFFFFFF);
    }

    private void text(DrawContext ctx, String value, int x, int y, int color) {
        ctx.drawText(textRenderer, value, x, y, color, false);
    }

    private void hit(int x, int y, int w, int h, Runnable action) {
        hits.add(new Hit(x, y, w, h, action));
    }

    // area clicavel cortada pela janela de rolagem
    private void viewHit(int x, int y, int w, int h, Runnable action) {
        int top = Math.max(y, viewTop), bottom = Math.min(y + h, 252);
        if (bottom > top) hit(x, top, w, bottom - top, action);
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static String pretty(Module.Category category) {
        String n = category.name();
        return n.charAt(0) + n.substring(1).toLowerCase(Locale.ROOT);
    }

    private void addBlock() {
        Identifier id = Identifier.tryParse(block.trim());
        if (block.isBlank() || id == null || !Registries.BLOCK.containsId(id)) {
            Theme.notify("Bloco invalido");
            return;
        }
        Modules.MINER.blocks.add(id.toString());
        block = "";
        Config.save();
    }

    private void type(String value) {
        if (typingBlock) block = limit(block + value);
        else {
            search = limit(search + value);
            scroll = 0;
            dropdown = 0;
        }
    }

    private static String limit(String value) {
        return value.length() > 48 ? value.substring(0, 48) : value;
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        int mx = (int) ((mouseX - ox) / s), my = (int) ((mouseY - oy) / s);
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (!inside(mx, my, h.x(), h.y(), h.w(), h.h())) continue;
            h.action().run();
            if (draggingScale) drag(mouseX);
            return true;
        }
        dropdown = 0;
        return false;
    }

    private void drag(double mouseX) {
        float f = MathHelper.clamp((float) (((mouseX - ox) / s - 230) / 140), 0f, 1f);
        pendingScale = 0.75f + Math.round(f * 15) * 0.05f;
    }

    @Override public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (!draggingScale) return false;
        drag(mouseX);
        return true;
    }

    @Override public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!draggingScale) return false;
        draggingScale = false;
        Theme.scale = pendingScale;
        Config.save();
        return true;
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = MathHelper.clamp(scroll - (int) (vertical * 16), 0, maxScroll);
        return true;
    }

    @Override public boolean charTyped(char chr, int modifiers) {
        type(String.valueOf(chr));
        return true;
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (Anarchia.menuKey.matchesKey(keyCode, scanCode)) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (typingBlock && !block.isEmpty()) block = block.substring(0, block.length() - 1);
            else if (!typingBlock && !search.isEmpty()) search = search.substring(0, search.length() - 1);
            return true;
        }
        if (isPaste(keyCode)) {
            type(client.keyboard.getClipboard().trim());
            return true;
        }
        if (typingBlock && keyCode == GLFW.GLFW_KEY_ENTER) {
            addBlock();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean shouldPause() {
        return false;
    }
}
