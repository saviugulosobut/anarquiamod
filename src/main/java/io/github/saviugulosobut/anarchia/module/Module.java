package io.github.saviugulosobut.anarchia.module;

import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public final String name, description;
    public final Category category;
    public final List<Setting> settings = new ArrayList<>();
    public int key = -1;
    private boolean enabled;

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    protected Setting add(Setting s) {
        settings.add(s);
        return s;
    }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean value) {
        if (value == enabled) return;
        enabled = value;
        if (!value && Minecraft.getInstance().player != null) onDisable(Minecraft.getInstance());
    }

    public void tick(Minecraft mc) {}
    protected void onDisable(Minecraft mc) {}
    public void reset() {}
}
