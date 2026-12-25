package dev.anarchia;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class Hud {
    // momentos dos cliques do ultimo segundo
    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
    private static final List<Element> ELEMENTS = new ArrayList<>();

    public static void click(int button) {
        if (button > 1) return;
        ArrayDeque<Long> clicks = button == 0 ? LEFT : RIGHT;
        clicks.add(System.currentTimeMillis());
        if (clicks.size() > 100) clicks.poll();
    }

    private static int cps(ArrayDeque<Long> clicks) {
        long limit = System.currentTimeMillis() - 1000;
        while (!clicks.isEmpty() && clicks.peek() < limit) clicks.poll();
        return clicks.size();
    }

    /** Elemento movel: X e Y em milesimos da tela, guardados como opcoes do modulo. */
    abstract static class Element extends Module {
        int px, py, pw, ph; // area desenhada no ultimo quadro

        Element(String name, int x, int y) {
            super(name, Category.MISC);
            option("X", x, 0, 1000, 10);
            option("Y", y, 0, 1000, 10);
            option("Escala%", 100, 50, 200, 10);
            ELEMENTS.add(this);
            HudRenderCallback.EVENT.register((ctx, tickCounter) -> render(ctx));
        }

        // desenha a partir de 0,0 e devolve {largura, altura}
        abstract int[] paint(DrawContext ctx, MinecraftClient mc);

        private void render(DrawContext ctx) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (!enabled || mc.player == null || mc.world == null || mc.options.hudHidden) return;
            float scale = val(2) / 100f;
            px = (int) (val(0) / 1000f * (ctx.getScaledWindowWidth() - pw));
            py = (int) (val(1) / 1000f * (ctx.getScaledWindowHeight() - ph));
            ctx.getMatrices().push();
            ctx.getMatrices().translate(px, py, 0);
            ctx.getMatrices().scale(scale, scale, 1);
            int[] size = paint(ctx, mc);
            if (size[0] == 0 && mc.currentScreen instanceof Editor) size = lines(ctx, mc, List.of(name));
            ctx.getMatrices().pop();
            pw = (int) (size[0] * scale);
            ph = (int) (size[1] * scale);
        }
    }

    private static int[] lines(DrawContext ctx, MinecraftClient mc, List<String> lines) {
        int width = 0, y = 0;
        for (String line : lines) {
            ctx.drawTextWithShadow(mc.textRenderer, line, 0, y, 0xFFFFFFFF);
            width = Math.max(width, mc.textRenderer.getWidth(line));
            y += 10;
        }
        return new int[]{width, y};
    }

    private static int[] items(DrawContext ctx, MinecraftClient mc, List<ItemStack> stacks) {
        int y = 0;
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) continue;
            ctx.drawItem(stack, 0, y);
            String info = stack.isDamageable()
                ? (stack.getMaxDamage() - stack.getDamage()) * 100 / stack.getMaxDamage() + "%"
                : "x" + mc.player.getInventory().count(stack.getItem());
            ctx.drawTextWithShadow(mc.textRenderer, info, 19, y + 4, 0xFFFFFFFF);
            y += 17;
        }
        return new int[]{y == 0 ? 0 : 48, y};
    }

    static class ArmorHud extends Element {
        ArmorHud() {
            super("ArmorHUD", 1000, 700);
            desc = "Armadura vestida e durabilidade.";
        }

        @Override int[] paint(DrawContext ctx, MinecraftClient mc) {
            var inv = mc.player.getInventory();
            return items(ctx, mc, List.of(inv.getArmorStack(3), inv.getArmorStack(2), inv.getArmorStack(1), inv.getArmorStack(0)));
        }
    }

    static class ItemHud extends Element {
        ItemHud() {
            super("ItemHUD", 750, 1000);
            desc = "Itens das duas maos, com quantidade ou durabilidade.";
        }

        @Override int[] paint(DrawContext ctx, MinecraftClient mc) {
            return items(ctx, mc, List.of(mc.player.getMainHandStack(), mc.player.getOffHandStack()));
        }
    }

    static class PotionHud extends Element {
        PotionHud() {
            super("PotionHUD", 0, 600);
            desc = "Efeitos ativos e tempo restante.";
        }

        @Override int[] paint(DrawContext ctx, MinecraftClient mc) {
            List<String> result = new ArrayList<>();
            for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                int seconds = e.getDuration() / 20;
                result.add(e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1) + " "
                    + (e.isInfinite() ? "inf" : String.format("%d:%02d", seconds / 60, seconds % 60)));
            }
            return lines(ctx, mc, result);
        }
    }

    static class Keystrokes extends Element {
        Keystrokes() {
            super("Keystrokes", 0, 850);
            desc = "Teclas de movimento, botoes do mouse e CPS.";
        }

        @Override int[] paint(DrawContext ctx, MinecraftClient mc) {
            var o = mc.options;
            key(ctx, mc, "W", 22, 0, 20, o.forwardKey);
            key(ctx, mc, "A", 0, 17, 20, o.leftKey);
            key(ctx, mc, "S", 22, 17, 20, o.backKey);
            key(ctx, mc, "D", 44, 17, 20, o.rightKey);
            key(ctx, mc, "E " + cps(LEFT), 0, 34, 31, o.attackKey);
            key(ctx, mc, "D " + cps(RIGHT), 33, 34, 31, o.useKey);
            key(ctx, mc, "ESPACO", 0, 51, 64, o.jumpKey);
            return new int[]{64, 66};
        }

        private void key(DrawContext ctx, MinecraftClient mc, String label, int x, int y, int w, KeyBinding binding) {
            ctx.fill(x, y, x + w, y + 15, binding.isPressed() ? 0xC0FFFFFF : 0x80000000);
            ctx.drawText(mc.textRenderer, label, x + (w - mc.textRenderer.getWidth(label)) / 2, y + 4,
                binding.isPressed() ? 0xFF000000 : 0xFFFFFFFF, false);
        }
    }

    static class ServerInfo extends Element {
        ServerInfo() {
            super("ServerInfo", 500, 0);
            desc = "Endereco do servidor, ping e jogadores online.";
        }

        @Override int[] paint(DrawContext ctx, MinecraftClient mc) {
            var server = mc.getCurrentServerEntry();
            var network = mc.getNetworkHandler();
            if (network == null) return new int[]{0, 0};
            var entry = network.getPlayerListEntry(mc.player.getUuid());
            return lines(ctx, mc, List.of(server == null ? "Mundo local" : server.address,
                "Ping " + (entry == null ? "-" : entry.getLatency() + " ms") + " | Online " + network.getPlayerList().size()));
        }
    }

    static class Deaths extends Element {
        private boolean dead;
        private String last = "";

        Deaths() {
            super("Mortes", 500, 80);
            desc = "Guarda onde voce morreu em config/anarchia-mortes.txt.";
        }

        @Override public void tick(MinecraftClient mc) {
            boolean now = mc.player.isDead();
            if (now && !dead) {
                var p = mc.player.getBlockPos();
                last = "Ultima morte: " + p.getX() + " " + p.getY() + " " + p.getZ() + " "
                    + mc.world.getRegistryKey().getValue().getPath();
                mc.player.sendMessage(Text.literal(last), false);
                String line = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm")) + " " + last + "\n";
                try {
                    Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("anarchia-mortes.txt"), line,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                } catch (IOException e) {
                    Anarchia.LOG.warn("Nao foi possivel salvar a morte", e);
                }
            }
            dead = now;
        }

        @Override int[] paint(DrawContext ctx, MinecraftClient mc) {
            return last.isEmpty() ? new int[]{0, 0} : lines(ctx, mc, List.of(last));
        }
    }

    static class Crosshair extends Module {
        Crosshair() {
            super("Crosshair", Category.RENDER);
            choice("Forma", 0, "Cruz", "Ponto", "Cruz+Ponto");
            option("Tamanho", 4, 2, 12, 1);
            choice("Cor", 1, Draw.COLOR_NAMES);
            desc = "Mira personalizada no lugar da original.";
            HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (!enabled || mc.options.hudHidden || !mc.options.getPerspective().isFirstPerson()) return;
                int x = ctx.getScaledWindowWidth() / 2, y = ctx.getScaledWindowHeight() / 2;
                int size = val(1), color = Draw.COLORS[val(2)];
                if (value != 1) {
                    ctx.fill(x - size, y, x - 1, y + 1, color);
                    ctx.fill(x + 2, y, x + size + 1, y + 1, color);
                    ctx.fill(x, y - size, x + 1, y - 1, color);
                    ctx.fill(x, y + 2, x + 1, y + size + 1, color);
                }
                if (value != 0) ctx.fill(x, y, x + 1, y + 1, color);
            });
        }
    }

    // ligar abre o editor e desliga de novo
    static class EditHud extends Module {
        EditHud() {
            super("EditarHUD", Category.MISC);
            desc = "Arraste os elementos ligados. Rolagem muda o tamanho.";
        }

        @Override public void tick(MinecraftClient mc) {
            setEnabled(false);
            Config.save();
            mc.setScreen(new Editor());
        }
    }

    private static class Editor extends Screen {
        private Element dragging;
        private double dx, dy;

        Editor() {
            super(Text.literal("Editar HUD"));
        }

        @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
            ctx.fill(0, 0, width, height, 0x50000000);
        }

        @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            super.render(ctx, mouseX, mouseY, delta);
            ctx.drawCenteredTextWithShadow(textRenderer, "Arraste os elementos. Esc sai.", width / 2, height / 2 - 30, 0xFFFFFFFF);
            for (Element e : ELEMENTS) {
                if (e.enabled) ctx.drawBorder(e.px - 1, e.py - 1, e.pw + 2, e.ph + 2, Theme.accentColor());
            }
        }

        private Element at(double x, double y) {
            for (Element e : ELEMENTS) {
                if (e.enabled && x >= e.px && x <= e.px + e.pw && y >= e.py && y <= e.py + e.ph) return e;
            }
            return null;
        }

        @Override public boolean mouseClicked(double x, double y, int button) {
            dragging = at(x, y);
            if (dragging == null) return false;
            dx = x - dragging.px;
            dy = y - dragging.py;
            return true;
        }

        @Override public boolean mouseDragged(double x, double y, int button, double deltaX, double deltaY) {
            if (dragging == null) return false;
            dragging.set(dragging.settings.get(0), (int) ((x - dx) * 1000 / Math.max(1, width - dragging.pw)));
            dragging.set(dragging.settings.get(1), (int) ((y - dy) * 1000 / Math.max(1, height - dragging.ph)));
            return true;
        }

        @Override public boolean mouseReleased(double x, double y, int button) {
            dragging = null;
            Config.save();
            return true;
        }

        @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
            Element e = at(x, y);
            if (e != null && vertical != 0) e.change(e.settings.get(2), vertical > 0 ? 1 : -1);
            return true;
        }

        @Override public boolean shouldPause() {
            return false;
        }
    }
}
