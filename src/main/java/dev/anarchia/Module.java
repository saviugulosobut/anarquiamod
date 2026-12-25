package dev.anarchia;

import net.minecraft.client.MinecraftClient;

public abstract class Module {
    public enum Category { COMBAT, MOVEMENT, PLAYER, WORLD, AUTOMATION, RENDER, PERFORMANCE, MISC }

    public final String name;
    public final Category category;
    public boolean enabled;
    // uma opcao numerica por modulo (optName nulo = sem opcao)
    public String optName;
    public int value, min, max, step;

    protected Module(String name, Category category) {
        this.name = name;
        this.category = category;
    }

    Module option(String optName, int value, int min, int max, int step) {
        this.optName = optName;
        this.value = value;
        this.min = min;
        this.max = max;
        this.step = step;
        return this;
    }

    void change(int direction) {
        value = Math.max(min, Math.min(max, value + direction * step));
        Config.save();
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
