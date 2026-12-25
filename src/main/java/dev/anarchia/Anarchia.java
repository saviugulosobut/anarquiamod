package dev.anarchia;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Items;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Anarchia implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Anarchia");
    static KeyBinding menuKey;

    @Override public void onInitializeClient() {
        Config.load();
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "Abrir menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Anarchia Client"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menuKey.wasPressed()) mc.setScreen(new MenuScreen());
            if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
            for (Module m : Modules.ALL) {
                if (!m.enabled) continue;
                try {
                    // nao minera enquanto come
                    if (m == Modules.MINER && Extras.eating) m.onDisable(mc);
                    else m.tick(mc);
                } catch (RuntimeException e) {
                    LOG.error("Modulo {} desativado por erro", m.name, e);
                    m.toggle();
                }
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
            for (Module m : Modules.ALL) {
                if (m.enabled) ctx.drawTextWithShadow(mc.textRenderer, m.name, 4, y += 11, Theme.accentColor());
            }
            Theme.drawNotes(ctx);
        });
    }
}
