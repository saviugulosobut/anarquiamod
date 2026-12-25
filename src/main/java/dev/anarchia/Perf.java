package dev.anarchia;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.ParticlesMode;
import java.util.List;

/** Modulos de desempenho e perfis de video. */
public final class Perf {
    public static final Module ENTITY_CULL = simple("CullEntidades").option("Dist", 48, 16, 128, 8);
    public static final Module BLOCK_CULL = simple("CullBlocos").option("Dist", 32, 8, 64, 8);
    public static final Module HIDE_ITEMS = simple("OcultarItens").option("Dist", 16, 0, 64, 8);
    public static final Module LIMIT = new Module("LimitarPartic", Module.Category.PERFORMANCE) {
        @Override public void tick(MinecraftClient mc) { particles = 0; }
    }.option("Max", 10, 0, 100, 5);
    public static final Module DYNAMIC = new Module("DistDinamica", Module.Category.PERFORMANCE) {
        private int wait;

        @Override public void tick(MinecraftClient mc) {
            if (!mc.isWindowFocused() || ++wait < 100) return;
            wait = 0;
            var view = mc.options.getViewDistance();
            if (baseView == 0) {
                baseView = view.getValue();
                Config.save();
            }
            int fps = mc.getCurrentFps();
            if (fps < value - 3 && view.getValue() > 2) view.setValue(view.getValue() - 1);
            else if (fps > value + 10 && view.getValue() < baseView) view.setValue(view.getValue() + 1);
        }

        @Override public void onDisable(MinecraftClient mc) {
            if (baseView > 0) mc.options.getViewDistance().setValue(baseView);
            baseView = 0;
        }
    }.option("FPS", 30, 20, 60, 5);

    public static int particles;
    static int baseView;
    static int[] backup;

    // distancia, simulacao, entidades %, particulas, nuvens, sombras, luz suave, biomas, grafico, modulos (bits)
    record Profile(String name, int[] v) {}
    static final List<Profile> PROFILES = List.of(
        new Profile("Batata", new int[]{4, 5, 50, 2, 0, 0, 0, 0, 0, 0b1111}),
        new Profile("Medio", new int[]{8, 8, 100, 1, 1, 1, 1, 2, 1, 0b0011}),
        new Profile("PvP", new int[]{6, 5, 100, 2, 0, 0, 0, 0, 0, 0b1011}),
        new Profile("Anarchy", new int[]{6, 5, 75, 1, 0, 0, 0, 0, 0, 0b1111}));

    private static Module simple(String name) {
        return new Module(name, Module.Category.PERFORMANCE) {};
    }

    private static List<Module> toggled() {
        return List.of(ENTITY_CULL, BLOCK_CULL, HIDE_ITEMS, LIMIT);
    }

    static void apply(Profile profile) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (DYNAMIC.enabled) DYNAMIC.toggle();
        if (backup == null) backup = capture(mc.options);
        set(mc.options, profile.v());
        Theme.notify("Perfil " + profile.name() + " aplicado");
    }

    static void restore() {
        if (backup == null || backup.length != 10) {
            Theme.notify("Nada para restaurar");
            return;
        }
        if (DYNAMIC.enabled) DYNAMIC.toggle();
        int[] old = backup;
        backup = null;
        set(MinecraftClient.getInstance().options, old);
        Theme.notify("Video restaurado");
    }

    private static int[] capture(GameOptions o) {
        int mask = 0;
        for (int i = 0; i < toggled().size(); i++) if (toggled().get(i).enabled) mask |= 1 << i;
        return new int[]{o.getViewDistance().getValue(), o.getSimulationDistance().getValue(),
            (int) Math.round(o.getEntityDistanceScaling().getValue() * 100), o.getParticles().getValue().ordinal(),
            o.getCloudRenderMode().getValue().ordinal(), o.getEntityShadows().getValue() ? 1 : 0,
            o.getAo().getValue() ? 1 : 0, o.getBiomeBlendRadius().getValue(),
            o.getGraphicsMode().getValue().ordinal(), mask};
    }

    private static void set(GameOptions o, int[] v) {
        o.getViewDistance().setValue(v[0]);
        o.getSimulationDistance().setValue(v[1]);
        o.getEntityDistanceScaling().setValue(v[2] / 100.0);
        o.getParticles().setValue(ParticlesMode.values()[v[3]]);
        o.getCloudRenderMode().setValue(CloudRenderMode.values()[v[4]]);
        o.getEntityShadows().setValue(v[5] == 1);
        o.getAo().setValue(v[6] == 1);
        o.getBiomeBlendRadius().setValue(v[7]);
        o.getGraphicsMode().setValue(GraphicsMode.values()[v[8]]);
        for (int i = 0; i < toggled().size(); i++) {
            Module m = toggled().get(i);
            if (m.enabled != ((v[9] >> i & 1) == 1)) m.toggle();
        }
        o.write();
        Config.save();
    }
}
