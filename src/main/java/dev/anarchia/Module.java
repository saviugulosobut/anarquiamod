package dev.anarchia;

import net.minecraft.client.MinecraftClient;

public abstract class Module {
    public enum Category { COMBAT, MOVEMENT, PLAYER, WORLD, AUTOMATION, RENDER, PERFORMANCE, MISC }

    public final String name;
    public final Category category;
    public boolean enabled;

    protected Module(String name, Category category) {
        this.name = name;
        this.category = category;
    }

    public void toggle() {
        enabled = !enabled;
        if (!enabled) onDisable(MinecraftClient.getInstance());
        Theme.notify(name + (enabled ? " ligado" : " desligado"));
        Config.save();
    }

    public void tick(MinecraftClient mc) {}

    public void onDisable(MinecraftClient mc) {}
}
