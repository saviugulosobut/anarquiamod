package dev.anarchia;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class Config {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("anarchia.json");

    private record Data(List<String> enabled, List<String> blocks, Integer theme, Integer accent,
                        Float scale, Boolean animations, Boolean notifications,
                        Map<String, Integer> values, int[] backup, Integer baseView) {}

    static void load() {
        if (!Files.exists(FILE)) return;
        try {
            Data data = new Gson().fromJson(Files.readString(FILE), Data.class);
            if (data == null) return;
            if (data.enabled() != null) Modules.ALL.forEach(m -> m.enabled = data.enabled().contains(m.name));
            if (data.blocks() != null) {
                Modules.MINER.blocks.clear();
                Modules.MINER.blocks.addAll(data.blocks());
            }
            if (data.theme() != null) Theme.palette = Math.floorMod(data.theme(), Theme.PALETTES.size());
            if (data.accent() != null) Theme.accent = Math.floorMod(data.accent(), Theme.ACCENTS.size());
            if (data.scale() != null) Theme.scale = Math.max(0.75f, Math.min(1.5f, data.scale()));
            if (data.animations() != null) Theme.animations = data.animations();
            if (data.notifications() != null) Theme.notifications = data.notifications();
            if (data.values() != null) Modules.ALL.forEach(m -> {
                Integer v = data.values().get(m.name);
                if (m.optName != null && v != null) m.value = Math.max(m.min, Math.min(m.max, v));
            });
            Perf.backup = data.backup();
            if (data.baseView() != null) Perf.baseView = data.baseView();
        } catch (IOException | RuntimeException e) {
            Anarchia.LOG.warn("Config invalida, usando padrao", e);
        }
    }

    public static void save() {
        Data data = new Data(Modules.ALL.stream().filter(m -> m.enabled).map(m -> m.name).toList(),
            List.copyOf(Modules.MINER.blocks), Theme.palette, Theme.accent, Theme.scale,
            Theme.animations, Theme.notifications,
            Modules.ALL.stream().filter(m -> m.optName != null).collect(Collectors.toMap(m -> m.name, m -> m.value)),
            Perf.backup, Perf.baseView);
        try {
            Files.writeString(FILE, new Gson().toJson(data));
        } catch (IOException e) {
            Anarchia.LOG.warn("Nao foi possivel salvar a config", e);
        }
    }
}
