package dev.anarchia;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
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
    // um icone por categoria, na ordem do enum, mais o de ajustes
    private static final ItemStack[] ICONS = {
        new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.ELYTRA), new ItemStack(Items.TOTEM_OF_UNDYING),
        new ItemStack(Items.GRASS_BLOCK), new ItemStack(Items.REDSTONE), new ItemStack(Items.SPYGLASS),
        new ItemStack(Items.SUGAR), new ItemStack(Items.CHEST), new ItemStack(Items.COMPARATOR)};
    private static int selected;

    // deferred = so executa ao soltar, para permitir arrastar a lista no toque
    private record Hit(int x, int y, int w, int h, Runnable left, Runnable right, boolean deferred) {}
    private final List<Hit> hits = new ArrayList<>();
    private final Map<Object, Float> fades = new HashMap<>();
    private final long opened = Util.getMeasuringTimeMs();
    private String search = "";
    private boolean draggingScale, waitingKey, listPress, moved;
    private Runnable pending;
    private double pressY;
    private float pendingScale = Theme.scale;
    private int dropdown, scroll, startScroll, maxScroll, viewTop = 34;
    private float s = 1, ox, oy;

    public MenuScreen() {
        super(Text.literal("Anarchia Client"));
    }

    @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fillGradient(0, 0, width, height, 0x80000000, 0xC0000000);
    }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        hits.clear();
        var c = Theme.colors();
        int accent = Theme.accentColor();
        float t = Theme.animations ? Math.min(1f, (Util.getMeasuringTimeMs() - opened) / 220f) : 1f;
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        s = Math.min(Theme.scale, Math.min(width / (W + 8f), height / (H + 8f)));
        ox = (width - W * s) / 2;
        oy = (height - H * s) / 2 + (1 - ease) * 18;
        int mx = (int) ((mouseX - ox) / s), my = (int) ((mouseY - oy) / s);

        ctx.getMatrices().push();
        ctx.getMatrices().translate(ox, oy, 0);
        ctx.getMatrices().scale(s, s, 1);
        // sombra em camadas e borda na cor de destaque
        for (int i = 6; i > 1; i -= 2) round(ctx, -i, -i + 2, W + i * 2, H + i * 2, 8 + i, 0x22000000);
        round(ctx, -1, -1, W + 2, H + 2, 9, alpha(accent, 0x66));
        round(ctx, 0, 0, W, H, 8, c.background());
        round(ctx, 4, 4, 92, H - 8, 6, c.sidebar());
        ctx.drawTextWithShadow(textRenderer, "ANARCHIA", 14, 12, accent);
        text(ctx, "client", 14, 22, c.muted());

        for (int i = 0; i <= SETTINGS; i++) {
            int index = i, y = 36 + i * 24;
            boolean active = search.isEmpty() && selected == i;
            float f = fade("side" + i, active ? 1 : inside(mx, my, 8, y, 84, 21) ? 0.5f : 0, delta);
            if (f > 0.02f) round(ctx, 8, y, 84, 21, 5, alpha(c.hover(), (int) (255 * f)));
            if (active) round(ctx, 8, y + 4, 3, 13, 1, accent);
            ctx.getMatrices().push();
            ctx.getMatrices().translate(14, y + 4, 0);
            ctx.getMatrices().scale(0.8f, 0.8f, 1);
            ctx.drawItem(ICONS[i], 0, 0);
            ctx.getMatrices().pop();
            text(ctx, i == SETTINGS ? "Ajustes" : label(CATEGORIES[i]), 31, y + 7, active ? c.text() : c.muted());
            hit(8, y, 84, 21, () -> {
                selected = index;
                search = "";
                scroll = 0;
                dropdown = 0;
            });
        }

        round(ctx, 104, 7, 308, 21, 10, c.card());
        text(ctx, search.isEmpty() ? "Pesquisar modulo..." : search + "_", 115, 14, search.isEmpty() ? c.muted() : c.text());
        long on = Modules.ALL.stream().filter(m -> m.enabled).count();
        String badge = on + " ligados";
        text(ctx, badge, 402 - textRenderer.getWidth(badge), 14, accent);

        if (search.isEmpty() && selected == SETTINGS) settings(ctx, mx, my);
        else modules(ctx, mx, my, delta);
        ctx.getMatrices().pop();
        Theme.drawNotes(ctx);
    }

    // botoes de perfil de video no topo da pagina de desempenho
    private void videoProfiles(DrawContext ctx, int mx, int my) {
        var c = Theme.colors();
        for (int i = 0; i <= Perf.PROFILES.size(); i++) {
            int x = 104 + i * 62;
            var profile = i < Perf.PROFILES.size() ? Perf.PROFILES.get(i) : null;
            round(ctx, x, 33, 59, 18, 8, inside(mx, my, x, 33, 59, 18) ? c.hover() : c.card());
            String name = profile == null ? "Restaurar" : profile.name();
            text(ctx, name, x + (59 - textRenderer.getWidth(name)) / 2, 38, c.text());
            hit(x, 33, 59, 18, () -> {
                if (profile == null) Perf.restore();
                else Perf.apply(profile);
            });
        }
    }

    private void modules(DrawContext ctx, int mx, int my, float delta) {
        var c = Theme.colors();
        int accent = Theme.accentColor();
        String query = search.toLowerCase(Locale.ROOT);
        Module.Category category = query.isEmpty() && selected < SETTINGS ? CATEGORIES[selected] : null;
        viewTop = 34;
        if (category == Module.Category.PERFORMANCE) {
            videoProfiles(ctx, mx, my);
            viewTop = 56;
        }
        ctx.enableScissor((int) (ox + 100 * s), (int) (oy + viewTop * s), (int) (ox + 418 * s), (int) (oy + 252 * s));
        int n = 0;
        for (Module m : Modules.ALL) {
            if (query.isEmpty() ? m.category != category : !m.name.toLowerCase(Locale.ROOT).contains(query)) continue;
            int x = 104 + (n % 2) * 155, y = viewTop + (n / 2) * 50 - scroll;
            n++;
            if (y + 45 < viewTop || y > 252) continue;
            boolean hover = inside(mx, my, x, y, 151, 45) && my >= viewTop && my < 252;
            float glow = fade(m, m.enabled ? 1 : 0, delta);
            float lift = fade("card" + m.name, hover ? 1 : 0, delta);
            round(ctx, x, y, 151, 45, 7, mix(c.card(), alpha(accent, 255), glow * 0.55f));
            round(ctx, x + 1, y + 1, 149, 43, 6, mix(mix(c.card(), c.hover(), lift), accent, glow * 0.12f));
            text(ctx, m.name, x + 8, y + 7, c.text());
            text(ctx, textRenderer.trimToWidth(m.desc, 135), x + 8, y + 19, c.muted());
            if (m.key >= 0) text(ctx, "[" + Anarchia.keyName(m.key) + "]", x + 8, y + 32, c.muted());

            // chave liga/desliga
            round(ctx, x + 122, y + 6, 22, 11, 5, mix(0xFF55555F, accent, glow));
            round(ctx, x + 124 + Math.round(glow * 11), y + 8, 7, 7, 3, 0xFFFFFFFF);
            // botao de opcoes, para quem nao tem botao direito
            round(ctx, x + 120, y + 29, 24, 12, 5, inside(mx, my, x + 120, y + 29, 24, 12) ? accent : c.sidebar());
            for (int d = 0; d < 3; d++) ctx.fill(x + 127 + d * 4, y + 34, x + 129 + d * 4, y + 36, c.text());

            Runnable options = () -> client.setScreen(new ModuleScreen(this, m));
            cardHit(x, y, 151, 45, m::toggle, options);
            cardHit(x + 116, y + 26, 32, 18, options, options);
        }
        if (n == 0) text(ctx, "Nada encontrado", 110, viewTop + 10, c.muted());
        ctx.disableScissor();
        int view = 252 - viewTop, total = ((n + 1) / 2) * 50;
        maxScroll = Math.max(0, total - view);
        scroll = Math.min(scroll, maxScroll);
        if (maxScroll > 0) {
            int bar = Math.max(20, view * view / total);
            round(ctx, 414, viewTop + (view - bar) * scroll / maxScroll, 3, bar, 1, accent);
        }
    }

    private void settings(DrawContext ctx, int mx, int my) {
        var c = Theme.colors();
        String[] labels = {"Tema", "Cor", "Escala", "Animacoes", "Notificacoes", "Tecla do menu", "Perfis"};
        for (int i = 0; i < labels.length; i++) {
            int y = 34 + i * 31;
            round(ctx, 104, y, 308, 27, 7, c.card());
            text(ctx, labels[i], 114, y + 10, c.text());
        }
        button(ctx, 300, 38, c.name(), () -> dropdown = dropdown == 1 ? 0 : 1);
        button(ctx, 300, 69, Theme.ACCENTS.get(Theme.accent).name(), () -> dropdown = dropdown == 2 ? 0 : 2);

        // escala: 0.75 a 1.5, aplicada ao soltar
        float f = (pendingScale - 0.75f) / 0.75f;
        round(ctx, 230, 108, 140, 4, 2, c.hover());
        round(ctx, 230, 108, Math.max(4, (int) (140 * f)), 4, 2, Theme.accentColor());
        round(ctx, 225 + (int) (140 * f), 105, 10, 10, 5, 0xFFFFFFFF);
        text(ctx, String.format(Locale.ROOT, "%.2fx", pendingScale), 378, 106, c.muted());
        hit(225, 101, 150, 18, () -> draggingScale = true);

        toggle(ctx, 378, 135, Theme.animations);
        hit(104, 127, 308, 27, () -> { Theme.animations = !Theme.animations; Config.save(); });
        toggle(ctx, 378, 166, Theme.notifications);
        hit(104, 158, 308, 27, () -> { Theme.notifications = !Theme.notifications; Config.save(); });
        button(ctx, 300, 193, waitingKey ? "Aperte..." : Anarchia.menuKey.getBoundKeyLocalizedText().getString(),
            () -> waitingKey = true);
        button(ctx, 300, 224, "Abrir", () -> client.setScreen(new ProfilesScreen(this)));

        if (dropdown == 0) return;
        boolean themes = dropdown == 1;
        int count = themes ? Theme.PALETTES.size() : Theme.ACCENTS.size();
        int top = themes ? 58 : 89;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 200);
        round(ctx, 298, top - 2, 108, count * 18 + 4, 6, Theme.accentColor());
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
        round(ctx, x, y, 104, 19, 6, Theme.colors().hover());
        text(ctx, label, x + (104 - textRenderer.getWidth(label)) / 2, y + 6, Theme.colors().text());
        hit(x, y, 104, 19, action);
    }

    private void toggle(DrawContext ctx, int x, int y, boolean on) {
        round(ctx, x, y, 24, 12, 6, on ? Theme.accentColor() : 0xFF55555F);
        round(ctx, x + (on ? 14 : 2), y + 2, 8, 8, 4, 0xFFFFFFFF);
    }

    // retangulo de cantos arredondados, linha a linha nas pontas
    private static void round(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        ctx.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - d * d));
            ctx.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            ctx.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
    }

    private static int alpha(int color, int a) {
        return color & 0xFFFFFF | a << 24;
    }

    private static int mix(int from, int to, float f) {
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = from >>> shift & 255, b = shift == 24 ? a : to >>> shift & 255;
            result |= (int) (a + (b - a) * f) << shift;
        }
        return result;
    }

    // aproxima suavemente o valor guardado do alvo
    private float fade(Object key, float goal, float delta) {
        float value = fades.getOrDefault(key, goal);
        value = Theme.animations ? value + (goal - value) * Math.min(1f, delta * 0.45f) : goal;
        fades.put(key, value);
        return value;
    }

    private void text(DrawContext ctx, String value, int x, int y, int color) {
        ctx.drawText(textRenderer, value, x, y, color, false);
    }

    private void hit(int x, int y, int w, int h, Runnable action) {
        hits.add(new Hit(x, y, w, h, action, null, false));
    }

    private void cardHit(int x, int y, int w, int h, Runnable left, Runnable right) {
        int top = Math.max(y, viewTop), bottom = Math.min(y + h, 252);
        if (bottom > top) hits.add(new Hit(x, top, w, bottom - top, left, right, true));
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static String label(Module.Category category) {
        return switch (category) {
            case COMBAT -> "Combate";
            case MOVEMENT -> "Movimento";
            case PLAYER -> "Jogador";
            case WORLD -> "Mundo";
            case AUTOMATION -> "Automacao";
            case RENDER -> "Visual";
            case PERFORMANCE -> "Desempenho";
            case MISC -> "Diversos";
        };
    }

    private void type(String value) {
        String next = search + value;
        search = next.length() > 32 ? next.substring(0, 32) : next;
        scroll = 0;
        dropdown = 0;
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int mx = (int) ((mouseX - ox) / s), my = (int) ((mouseY - oy) / s);
        listPress = button == 0 && inside(mx, my, 100, viewTop, 318, 252 - viewTop) && !(search.isEmpty() && selected == SETTINGS);
        moved = false;
        pending = null;
        pressY = mouseY;
        startScroll = scroll;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (!inside(mx, my, h.x(), h.y(), h.w(), h.h())) continue;
            Runnable action = button == 0 ? h.left() : button == 1 ? h.right() : null;
            if (action == null) return false;
            if (h.deferred() && button == 0) pending = action;
            else action.run();
            if (draggingScale) drag(mouseX);
            return true;
        }
        dropdown = 0;
        return listPress;
    }

    private void drag(double mouseX) {
        float f = MathHelper.clamp((float) (((mouseX - ox) / s - 230) / 140), 0f, 1f);
        pendingScale = 0.75f + Math.round(f * 15) * 0.05f;
    }

    @Override public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (draggingScale) {
            drag(mouseX);
            return true;
        }
        if (!listPress) return false;
        if (Math.abs(mouseY - pressY) > 4) moved = true;
        if (moved) scroll = MathHelper.clamp(startScroll - (int) ((mouseY - pressY) / s), 0, maxScroll);
        return true;
    }

    @Override public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingScale) {
            draggingScale = false;
            Theme.scale = pendingScale;
            Config.save();
        } else if (pending != null && !moved) {
            pending.run();
        }
        pending = null;
        listPress = false;
        return true;
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = MathHelper.clamp(scroll - (int) (vertical * 18), 0, maxScroll);
        return true;
    }

    @Override public boolean charTyped(char chr, int modifiers) {
        if (!waitingKey) type(String.valueOf(chr));
        return true;
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (waitingKey) {
            waitingKey = false;
            if (keyCode != GLFW.GLFW_KEY_ESCAPE) Anarchia.setMenuKey(keyCode);
            return true;
        }
        if (Anarchia.menuKey.matchesKey(keyCode, scanCode)) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!search.isEmpty()) search = search.substring(0, search.length() - 1);
            return true;
        }
        if (isPaste(keyCode)) {
            type(client.keyboard.getClipboard().trim());
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean shouldPause() {
        return false;
    }
}
