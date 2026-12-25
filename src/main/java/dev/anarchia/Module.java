package dev.anarchia;

import net.minecraft.client.MinecraftClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public abstract class Module {
    public enum Category { COMBAT, MOVEMENT, PLAYER, WORLD, AUTOMATION, RENDER, PERFORMANCE, MISC }

    static final class Setting {
        final String name;
        final int min, max, step;
        final String[] labels;
        int value;

        Setting(String name, int value, int min, int max, int step, String[] labels) {
            this.name = name;
            this.value = value;
            this.min = min;
            this.max = max;
            this.step = step;
            this.labels = labels;
        }

        String show() {
            return labels == null ? String.valueOf(value) : labels[value];
        }
    }

    public final String name;
    public final Category category;
    public boolean enabled;
    public int value; // espelho da primeira opcao
    final List<Setting> settings = new ArrayList<>();
    String desc = "";
    int key = -1;
    boolean held;
    Set<String> list; // blocos ou itens escolhidos (nulo = nao usa)
    boolean itemList;
    String textName, text = "";

    protected Module(String name, Category category) {
        this.name = name;
        this.category = category;
    }

    Module option(String optName, int initial, int min, int max, int step) {
        if (settings.isEmpty()) value = initial;
        settings.add(new Setting(optName, initial, min, max, step, null));
        return this;
    }

    Module choice(String optName, int initial, String... labels) {
        if (settings.isEmpty()) value = initial;
        settings.add(new Setting(optName, initial, 0, labels.length - 1, 1, labels));
        return this;
    }

    int val(int index) {
        return settings.get(index).value;
    }

    void set(Setting s, int v) {
        s.value = Math.max(s.min, Math.min(s.max, v));
        if (s == settings.get(0)) value = s.value;
    }

    void change(Setting s, int direction) {
        int next = s.value + direction * s.step;
        // listas de escolha dao a volta
        if (s.labels != null) next = Math.floorMod(next, s.labels.length);
        set(s, next);
        onSettingChanged();
        Config.save();
    }

    void setEnabled(boolean on) {
        if (enabled == on) return;
        enabled = on;
        if (!on) onDisable(MinecraftClient.getInstance());
    }

    public void toggle() {
        setEnabled(!enabled);
        Theme.notify(name + (enabled ? " ligado" : " desligado"));
        Config.save();
    }

    public void tick(MinecraftClient mc) {}

    public void onDisable(MinecraftClient mc) {}

    void onSettingChanged() {}
}
