package dev.anarchia;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.ArrayList;
import java.util.List;

/** Aparencia do cliente e notificacoes. */
public final class Theme {
    public record Palette(String name, int background, int sidebar, int card, int hover, int text, int muted) {}
    public record Accent(String name, int color) {}

    static final List<Palette> PALETTES = List.of(
        new Palette("Escuro", 0xF0141418, 0xFF101013, 0xFF1F1F26, 0xFF2A2A34, 0xFFFFFFFF, 0xFF9A9AA8),
        new Palette("Meia-noite", 0xF00D1321, 0xFF0A0F1A, 0xFF17213A, 0xFF213052, 0xFFE8EEFF, 0xFF8593B5),
        new Palette("Claro", 0xF0F2F2F6, 0xFFE4E4EB, 0xFFFFFFFF, 0xFFD8D8E2, 0xFF18181C, 0xFF66666F));
    static final List<Accent> ACCENTS = List.of(
        new Accent("Roxo", 0xFF8B5CF6), new Accent("Azul", 0xFF3B82F6), new Accent("Verde", 0xFF22C55E),
        new Accent("Vermelho", 0xFFEF4444), new Accent("Laranja", 0xFFF97316), new Accent("Rosa", 0xFFEC4899));

    static int palette, accent;
    static float scale = 1f;
    static boolean animations = true, notifications = true;

    private record Note(String text, long until) {}
    private static final List<Note> NOTES = new ArrayList<>();

    static Palette colors() { return PALETTES.get(palette); }

    static int accentColor() { return ACCENTS.get(accent).color(); }

    static void notify(String text) {
        if (!notifications) return;
        NOTES.removeIf(n -> n.text().equals(text));
        NOTES.add(new Note(text, System.currentTimeMillis() + 2500));
        if (NOTES.size() > 5) NOTES.remove(0);
    }

    static void drawNotes(DrawContext ctx) {
        long now = System.currentTimeMillis();
        NOTES.removeIf(n -> n.until() < now);
        var font = MinecraftClient.getInstance().textRenderer;
        int y = ctx.getScaledWindowHeight() - 24;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 200);
        for (Note n : NOTES) {
            int w = font.getWidth(n.text()) + 14;
            int x = ctx.getScaledWindowWidth() - w - 4;
            ctx.fill(x, y, x + w, y + 18, colors().card());
            ctx.fill(x, y, x + 3, y + 18, accentColor());
            ctx.drawText(font, n.text(), x + 8, y + 5, colors().text(), false);
            y -= 21;
        }
        ctx.getMatrices().pop();
    }
}
