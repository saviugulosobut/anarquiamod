package io.github.saviugulosobut.anarchia;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.saviugulosobut.anarchia.config.Config;
import io.github.saviugulosobut.anarchia.gui.ClickGui;
import io.github.saviugulosobut.anarchia.gui.Hud;
import io.github.saviugulosobut.anarchia.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AnarchiaClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Anarchia");

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        Config.load();
        KeyMapping menu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.anarchia.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.anarchia"));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new ClickGui());
            }
            ModuleManager.tick(mc);
        });
        HudRenderCallback.EVENT.register((g, delta) -> Hud.render(g));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(() -> {
            ModuleManager.reset();
            Config.save();
        }));
    }
}
