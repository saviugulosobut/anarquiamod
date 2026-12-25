package io.github.saviugulosobut.anarchia.gui;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.saviugulosobut.anarchia.config.Config;
import io.github.saviugulosobut.anarchia.module.Category;
import io.github.saviugulosobut.anarchia.module.Module;
import io.github.saviugulosobut.anarchia.module.ModuleManager;
import io.github.saviugulosobut.anarchia.module.Setting;
import io.github.saviugulosobut.anarchia.modules.automation.AutoMiner;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class ClickGui extends Screen {
    private static final int ACCENT = 0xFF8B7CFF, TEXT = 0xFFE6E6EE, MUTED = 0xFF8A8D9B, ROW = 20, SIDE = 90;
    private static Category category = Category.COMBAT;
    private Module expanded, binding;
    private Setting dragging;
    private String search = "";
    private int scroll;
    private final List<Row> rows = new ArrayList<>();

    private enum Kind { MODULE, SETTING, KEY, BLOCKS }
    private record Row(Kind kind, Module module, Setting setting, int y) {}

    public ClickGui() { super(Component.literal("Anarchia")); }

    private int w() { return Math.min(380, width - 20); }
    private int h() { return Math.min(250, height - 20); }
    private int left() { return (width - w()) / 2; }
    private int top() { return (height - h()) / 2; }

    private void layout() {
        rows.clear();
        int y = top() + 28 - scroll;
        for (Module m : ModuleManager.MODULES) {
            boolean match = search.isEmpty() ? m.category == category : m.name.toLowerCase().contains(search.toLowerCase());
            if (!match) continue;
            rows.add(new Row(Kind.MODULE, m, null, y));
            y += ROW + 2;
            if (m != expanded) continue;
            for (Setting s : m.settings) { rows.add(new Row(Kind.SETTING, m, s, y)); y += ROW; }
            if (m instanceof AutoMiner) { rows.add(new Row(Kind.BLOCKS, m, null, y)); y += ROW; }
            rows.add(new Row(Kind.KEY, m, null, y));
            y += ROW + 2;
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        layout();
        int x = left(), y = top();
        g.fill(0, 0, width, height, 0x70000000);
        g.fill(x, y, x + w(), y + h(), 0xF0121319);
        g.fill(x, y, x + SIDE, y + h(), 0xFF0C0D12);
        g.drawString(font, "ANARCHIA", x + 10, y + 10, ACCENT);
        int cy = y + 28;
        for (Category c : Category.values()) {
            boolean selected = c == category && search.isEmpty();
            if (selected) g.fill(x + 4, cy - 2, x + SIDE - 4, cy + 14, 0xFF232431);
            g.drawString(font, c.label, x + 12, cy + 2, selected ? TEXT : MUTED);
            cy += 20;
        }
        g.drawString(font, search.isEmpty() ? "Digite para pesquisar..." : search + "_", x + SIDE + 8, y + 10, search.isEmpty() ? MUTED : TEXT);

        int rx = x + SIDE + 8, rw = w() - SIDE - 16;
        g.enableScissor(rx, y + 26, rx + rw, y + h() - 4);
        for (Row r : rows) {
            boolean hover = mx >= rx && mx < rx + rw && my >= r.y && my < r.y + ROW;
            if (r.kind == Kind.MODULE) {
                g.fill(rx, r.y, rx + rw, r.y + ROW, hover ? 0xFF262838 : 0xFF1B1C26);
                if (r.module.isEnabled()) g.fill(rx, r.y, rx + 3, r.y + ROW, ACCENT);
                g.drawString(font, r.module.name, rx + 9, r.y + 6, TEXT);
                String state = r.module.isEnabled() ? "ON" : "OFF";
                g.drawString(font, state, rx + rw - font.width(state) - 8, r.y + 6, r.module.isEnabled() ? ACCENT : MUTED);
                continue;
            }
            String label, value = "";
            if (r.kind == Kind.SETTING) {
                Setting s = r.setting;
                label = s.name;
                value = s.toggle ? (s.on() ? "sim" : "não") : s.step < 1 ? String.format("%.1f", s.get()) : String.valueOf(s.asInt());
                if (!s.toggle) {
                    int fill = (int) ((rw - 20) * (s.get() - s.min) / (s.max - s.min));
                    g.fill(rx + 10, r.y + 16, rx + rw - 10, r.y + 18, 0xFF2D2F3D);
                    g.fill(rx + 10, r.y + 16, rx + 10 + fill, r.y + 18, ACCENT);
                }
            } else if (r.kind == Kind.KEY) {
                label = "Tecla";
                value = binding == r.module ? "pressione..." : r.module.key < 0 ? "nenhuma"
                        : InputConstants.getKey(r.module.key, 0).getDisplayName().getString();
            } else {
                label = "Escolher blocos";
                value = Config.MINER_BLOCKS.size() + " >";
            }
            g.drawString(font, label, rx + 10, r.y + 5, MUTED);
            g.drawString(font, value, rx + rw - font.width(value) - 10, r.y + 5, TEXT);
        }
        g.disableScissor();
        for (Row r : rows) {
            if (r.kind == Kind.MODULE && mx >= rx && mx < rx + rw && my >= r.y && my < r.y + ROW) {
                g.renderTooltip(font, Component.literal(r.module.description + " (botão direito: opções)"), mx, my);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = left(), y = top();
        int cy = y + 28;
        for (Category c : Category.values()) {
            if (mx >= x && mx < x + SIDE && my >= cy - 2 && my < cy + 16) {
                category = c;
                search = "";
                scroll = 0;
                return true;
            }
            cy += 20;
        }
        if (mx < x + SIDE || mx > x + w() || my < y + 26 || my > y + h()) return false;
        layout();
        for (Row r : rows) {
            if (my < r.y || my >= r.y + ROW) continue;
            switch (r.kind) {
                case MODULE -> {
                    if (button == 1) expanded = expanded == r.module ? null : r.module;
                    else r.module.setEnabled(!r.module.isEnabled());
                }
                case SETTING -> {
                    if (r.setting.toggle) r.setting.set(r.setting.on() ? 0 : 1);
                    else { dragging = r.setting; drag(mx); }
                }
                case KEY -> binding = r.module;
                case BLOCKS -> minecraft.setScreen(new BlockPickerScreen(this));
            }
            Config.save();
            return true;
        }
        return false;
    }

    private void drag(double mx) {
        double start = left() + SIDE + 18, length = w() - SIDE - 36;
        double t = Math.max(0, Math.min(1, (mx - start) / length));
        dragging.set(dragging.min + t * (dragging.max - dragging.min));
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging == null) return false;
        drag(mx);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Math.max(0, scroll - (int) (sy * 20));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (binding != null) {
            binding.key = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE ? -1 : key;
            binding = null;
            Config.save();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        search += c;
        scroll = 0;
        return true;
    }

    @Override
    public void removed() { Config.save(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
