package io.github.saviugulosobut.anarchia.module;

/** Configuração numérica ou liga/desliga (0 ou 1). */
public class Setting {
    public final String name;
    public final double min, max, step;
    public final boolean toggle;
    private double value;

    private Setting(String name, double value, double min, double max, double step, boolean toggle) {
        this.name = name;
        this.value = value;
        this.min = min;
        this.max = max;
        this.step = step;
        this.toggle = toggle;
    }

    public static Setting bool(String name, boolean def) { return new Setting(name, def ? 1 : 0, 0, 1, 1, true); }

    public static Setting num(String name, double def, double min, double max, double step) {
        return new Setting(name, def, min, max, step, false);
    }

    public double get() { return value; }
    public int asInt() { return (int) Math.round(value); }
    public boolean on() { return value > 0.5; }

    public void set(double v) {
        value = Math.max(min, Math.min(max, Math.round(v / step) * step));
    }
}
