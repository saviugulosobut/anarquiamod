package dev.anarchia;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** FPS, frametime, memoria, ping, entidades e chunks. */
class Monitor extends Module {
    private final float[] frames = new float[240]; // milissegundos
    private int next, count;
    private long last, updated;
    private List<String> lines = List.of();

    Monitor() {
        super("Monitor", Category.MISC);
        choice("Grafico", 0, "Nao", "Sim");
        desc = "FPS medio e 1% low dos ultimos 240 quadros, memoria, ping, entidades e chunks.";
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> draw(ctx));
    }

    @Override public void onDisable(MinecraftClient mc) {
        next = count = 0;
        last = updated = 0;
        lines = List.of();
    }

    private void draw(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!enabled || mc.player == null || mc.world == null || mc.options.hudHidden) return;
        long now = System.nanoTime();
        // ignora pausas longas (menu, carregamento de mundo)
        if (last != 0 && now - last < 2_000_000_000L) {
            frames[next] = (now - last) / 1_000_000f;
            next = (next + 1) % frames.length;
            if (count < frames.length) count++;
        }
        last = now;
        // texto recalculado so duas vezes por segundo para nao pesar
        if (count > 0 && now - updated > 500_000_000L) {
            updated = now;
            lines = stats(mc);
        }
        int x = ctx.getScaledWindowWidth() - 124, y = ctx.getScaledWindowHeight() / 2 - 20;
        for (String line : lines) {
            ctx.drawTextWithShadow(mc.textRenderer, line, x, y, 0xFFFFFFFF);
            y += 10;
        }
        if (value == 0) return;
        ctx.fill(x, y, x + 120, y + 30, 0x80000000);
        for (int i = 0; i < Math.min(count, 120); i++) {
            float ms = frames[Math.floorMod(next - 1 - i, frames.length)];
            int height = Math.max(1, Math.min(30, (int) (ms * 0.3f))); // 30px = 100ms
            ctx.fill(x + 119 - i, y + 30 - height, x + 120 - i, y + 30, ms > 50 ? 0xFFFF5555 : 0xFF55FF77);
        }
    }

    private List<String> stats(MinecraftClient mc) {
        float[] sorted = Arrays.copyOf(frames, count);
        Arrays.sort(sorted);
        float total = 0, worst = 0;
        for (float ms : sorted) total += ms;
        int slow = Math.max(1, count / 100);
        for (int i = count - slow; i < count; i++) worst += sorted[i];
        float average = total / count;
        Runtime runtime = Runtime.getRuntime();
        List<String> result = new ArrayList<>();
        result.add(String.format("FPS medio %.0f", 1000 / average));
        result.add(String.format("1%% low %.0f", 1000 / (worst / slow)));
        result.add(String.format("Frametime %.1f ms", average));
        result.add("RAM " + (runtime.totalMemory() - runtime.freeMemory()) / 1048576 + "/" + runtime.maxMemory() / 1048576 + " MB");
        var network = mc.getNetworkHandler();
        var entry = network == null ? null : network.getPlayerListEntry(mc.player.getUuid());
        result.add("Ping " + (entry == null ? "-" : entry.getLatency() + " ms"));
        result.add("Entidades " + mc.world.getRegularEntityCount());
        result.add("Chunks " + mc.world.getChunkManager().getLoadedChunkCount());
        return result;
    }
}
