package dev.anarchia;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Anarchia implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Anarchia");
    static KeyBinding menuKey;

    static String keyName(int code) {
        return code < 0 ? "nenhuma" : InputUtil.Type.KEYSYM.createFromCode(code).getLocalizedText().getString();
    }

    static void setMenuKey(int code) {
        menuKey.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(code));
        KeyBinding.updateKeysByCode();
        MinecraftClient.getInstance().options.write();
    }

    @Override public void onInitializeClient() {
        Config.load();
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "Abrir menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Anarchia Client"));
        KeyBinding markKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "AutoPlay: marcar inimigo", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "Anarchia Client"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menuKey.wasPressed()) mc.setScreen(new MenuScreen());
            if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
            while (markKey.wasPressed()) {
                for (Module m : Modules.ALL) {
                    if (m instanceof AutoPlay auto) auto.mark(mc);
                }
            }
            for (Module m : Modules.ALL) {
                boolean down = m.key >= 0 && InputUtil.isKeyPressed(mc.getWindow().getHandle(), m.key);
                if (down && !m.held && mc.currentScreen == null) m.toggle();
                m.held = down;
                if (!m.enabled) continue;
                try {
                    // nao minera enquanto come
                    if (m == Modules.MINER && Extras.eating) Modules.MINER.pause(mc);
                    else m.tick(mc);
                } catch (RuntimeException e) {
                    LOG.error("Modulo {} desativado por erro", m.name, e);
                    m.toggle();
                }
            }
        });

        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            var matrices = context.matrixStack();
            var consumers = context.consumers();
            if (matrices == null || consumers == null) return;
            Vec3d cam = context.camera().getPos();
            VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
            BlockPos target = Modules.MINER.target();
            if (Modules.MINER.enabled && target != null) {
                WorldRenderer.drawBox(matrices, lines, new Box(target).offset(-cam.x, -cam.y, -cam.z), 1f, 0.2f, 0.2f, 1f);
            }
            if (Modules.FINDER.enabled) for (BaseFinder.Find find : Modules.FINDER.finds.values()) {
                WorldRenderer.drawBox(matrices, lines, new Box(find.pos()).offset(-cam.x, -cam.y, -cam.z), 0.2f, 1f, 0.4f, 1f);
            }
        });

        HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.options.hudHidden) return;
            var p = mc.player;
            int y = 4;
            ctx.drawTextWithShadow(mc.textRenderer, String.format("FPS %d | XYZ %d %d %d | Totens %d",
                mc.getCurrentFps(), p.getBlockX(), p.getBlockY(), p.getBlockZ(),
                p.getInventory().count(Items.TOTEM_OF_UNDYING)), 4, y, 0xFFFFFFFF);
            String base = Modules.FINDER.enabled ? Modules.FINDER.nearest(p.getBlockPos()) : null;
            if (base != null) ctx.drawTextWithShadow(mc.textRenderer, base, 4, y += 11, 0xFF55FF77);
            for (Module m : Modules.ALL) {
                if (m.enabled) ctx.drawTextWithShadow(mc.textRenderer, m.name, 4, y += 11, Theme.accentColor());
            }
            Theme.drawNotes(ctx);
        });
    }
}
