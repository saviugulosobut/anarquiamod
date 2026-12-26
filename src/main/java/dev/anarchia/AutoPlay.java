package dev.anarchia;

import dev.anarchia.pvp.AutonomousPvPEngine;
import dev.anarchia.pvp.CombatState;
import dev.anarchia.pvp.HotbarManager;
import dev.anarchia.pvp.PvpSettings;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.List;

/** Liga o AutonomousPvPEngine ao menu, a tecla de marcar e aos outros modulos. */
public class AutoPlay extends Module {
    final AutonomousPvPEngine engine = new AutonomousPvPEngine();
    private final HotbarManager hotbar = new HotbarManager();
    private final List<Module> turnedOn = new ArrayList<>();
    private final List<Module> turnedOff = new ArrayList<>();
    private boolean started;
    private int hintWait;

    AutoPlay() {
        super("AutoPlay", Category.COMBAT);
        option("Busca", 24, 8, 64, 8);
        option("Delay", 3, 1, 10, 1);
        option("MinVida", 8, 2, 20, 2);
        // ordem antiga mantida para nao estragar config salva
        choice("Modo", 2, "Cristal", "Espada", "Auto", "Anchor");
        choice("Prioridade", 0, "Distancia", "Vida", "Ameaca");
        option("Recuar", 10, 0, 20, 2);
        choice("Alvo", 0, "Marcado", "Automatico");
        choice("Perseguir", 0, "Caminho", "Reto");
        choice("Perolas", 0, "Seguir", "Ignorar");
        option("DanoMin", 6, 2, 20, 2);
        option("DanoProprio", 8, 2, 20, 2);
        choice("Painel", 0, "Sim", "Nao");
        choice("VerCaminho", 1, "Sim", "Nao");
        choice("Repor", 0, "Sim", "Nao");
        textName = "Amigos";
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> draw(ctx));
        WorldRenderEvents.AFTER_ENTITIES.register(this::drawPath);
    }

    private PvpSettings settings() {
        return new PvpSettings(val(0), val(1), val(2), val(3), val(4), val(5), val(6) == 1,
            val(7) == 0, val(8) == 0, val(9), val(10), text);
    }

    // tecla de marcar: quem esta na mira vira inimigo; de novo nele (ou em ninguem) para
    void mark(MinecraftClient mc) {
        if (mc.currentScreen != null) return;
        PlayerEntity seen = lookedAt(mc);
        if (seen == null || seen.getUuid().equals(engine.targetId())) {
            if (!enabled) say(mc, "Olhe para um jogador");
            else {
                setEnabled(false);
                say(mc, "AutoPlay parado");
            }
            return;
        }
        if (AutonomousPvPEngine.isFriend(seen, text)) {
            say(mc, "Esse jogador esta nos Amigos");
            return;
        }
        setEnabled(true);
        engine.mark(seen);
        say(mc, "Inimigo: " + seen.getGameProfile().getName());
    }

    private PlayerEntity lookedAt(MinecraftClient mc) {
        Vec3d start = mc.player.getEyePos();
        Vec3d end = start.add(mc.player.getRotationVec(1).multiply(64));
        PlayerEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (other == mc.player || !other.isAlive() || other.isCreative() || other.isSpectator()
                    || !mc.player.canSee(other)) continue;
            // folga de meio bloco para facilitar no toque
            var hit = other.getBoundingBox().expand(0.5).raycast(start, end);
            if (hit.isPresent() && start.squaredDistanceTo(hit.get()) < bestDistance) {
                best = other;
                bestDistance = start.squaredDistanceTo(hit.get());
            }
        }
        return best;
    }

    private void say(MinecraftClient mc, String message) {
        mc.player.sendMessage(Text.literal(message), true);
    }

    @Override public void tick(MinecraftClient mc) {
        var player = mc.player;
        if (player.isDead()) {
            setEnabled(false);
            return;
        }
        if (mc.currentScreen != null) return;
        if (engine.targetId() == null && val(6) == 0) {
            if (++hintWait >= 40) {
                hintWait = 0;
                say(mc, "AutoPlay: olhe para um jogador e aperte a tecla de marcar");
            }
            return;
        }
        if (!started) start();
        if (val(13) == 0 && !Extras.eating && engine.targetId() != null) hotbar.tick(mc, val(3));
        engine.tick(mc, settings(), Extras.eating);
        // so interrompe a caminhada ate a base quando ha alvo
        if (engine.targetId() != null) Modules.FINDER.stopWalking(mc);
        if (engine.state() == CombatState.FINISHED) {
            setEnabled(false);
            say(mc, "Inimigo morto ou desconectado");
        }
    }

    // totem sempre e gapple com vida baixa; ao desligar, volta como estava
    private void start() {
        started = true;
        Modules.TOTEM.always = true;
        Modules.MINER.setEnabled(false);
        for (Module m : Modules.ALL) {
            // CrystalAssist quebraria cristal sem olhar seu dano; AntiAFK gira a camera
            if ((m.name.equals("AutoWalk") || m.name.equals("CrystalAssist") || m.name.equals("AntiAFK")) && m.enabled) {
                m.setEnabled(false);
                turnedOff.add(m);
            }
            if ((m == Modules.TOTEM || m.name.equals("AutoEat")) && !m.enabled) {
                m.setEnabled(true);
                turnedOn.add(m);
            }
        }
    }

    private void draw(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!enabled || val(11) != 0 || mc.player == null || mc.world == null || mc.options.hudHidden) return;
        List<String> lines = engine.status(mc);
        int width = 0;
        for (String line : lines) width = Math.max(width, mc.textRenderer.getWidth(line));
        int x = (ctx.getScaledWindowWidth() - width) / 2 - 6, y = 4;
        ctx.fill(x, y, x + width + 12, y + lines.size() * 11 + 6, Theme.colors().card());
        ctx.fill(x, y, x + 2, y + lines.size() * 11 + 6, Theme.accentColor());
        for (int i = 0; i < lines.size(); i++) {
            ctx.drawText(mc.textRenderer, lines.get(i), x + 7, y + 4 + i * 11, Theme.colors().text(), false);
        }
    }

    private void drawPath(WorldRenderContext context) {
        var matrices = context.matrixStack();
        var consumers = context.consumers();
        if (!enabled || val(12) != 0 || matrices == null || consumers == null) return;
        Vec3d cam = context.camera().getPos();
        var lines = consumers.getBuffer(RenderLayer.getLines());
        for (var p : engine.path()) {
            WorldRenderer.drawBox(matrices, lines, new Box(p.x() + 0.4, p.y() + 0.1, p.z() + 0.4,
                p.x() + 0.6, p.y() + 0.3, p.z() + 0.6).offset(-cam.x, -cam.y, -cam.z), 0.6f, 0.4f, 1f, 1f);
        }
    }

    @Override public void onDisable(MinecraftClient mc) {
        engine.stop(mc);
        Modules.TOTEM.always = false;
        turnedOn.forEach(m -> m.setEnabled(false));
        turnedOn.clear();
        turnedOff.forEach(m -> m.setEnabled(true));
        turnedOff.clear();
        started = false;
    }
}
