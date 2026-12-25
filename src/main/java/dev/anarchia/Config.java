package dev.anarchia;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class Config {
    private static final Path DIR = FabricLoader.getInstance().getConfigDir();
    private static final Path FILE = DIR.resolve("anarchia.json");
    private static final Path PROFILES = DIR.resolve("anarchia-perfis");

    // "blocks" so existe para ler configs antigas
    private record Data(List<String> enabled, List<String> blocks, Integer theme, Integer accent,
                        Float scale, Boolean animations, Boolean notifications,
                        Map<String, Integer> values, int[] backup, Integer baseView,
                        Map<String, Integer> keys, Map<String, List<String>> lists, Map<String, String> texts) {}

    static void load() {
        if (!Files.exists(FILE)) return;
        try {
            Data data = new Gson().fromJson(Files.readString(FILE), Data.class);
            if (data == null) return;
            apply(data, false);
            Perf.backup = data.backup();
            if (data.baseView() != null) Perf.baseView = data.baseView();
        } catch (IOException | RuntimeException e) {
            Anarchia.LOG.warn("Config invalida, usando padrao", e);
        }
    }

    // external = veio da area de transferencia: nao aceita comandos de outra pessoa
    private static void apply(Data data, boolean external) {
        for (Module m : Modules.ALL) {
            if (data.enabled() != null) m.setEnabled(data.enabled().contains(m.name) && !(external && m.textName != null));
            if (data.values() != null) for (Module.Setting s : m.settings) {
                Integer v = data.values().get(m.name + "." + s.name);
                if (v == null && s == m.settings.get(0)) v = data.values().get(m.name);
                if (v != null) m.set(s, v);
            }
            if (data.keys() != null) {
                Integer k = data.keys().get(m.name);
                m.key = k == null ? -1 : k;
            }
            if (m.list != null) {
                List<String> saved = data.lists() == null ? null : data.lists().get(m.name);
                if (saved == null && m == Modules.MINER) saved = data.blocks();
                if (saved != null) {
                    m.list.clear();
                    saved.stream().filter(id -> id != null).forEach(m.list::add);
                }
            }
            if (!external && m.textName != null && data.texts() != null) m.text = data.texts().getOrDefault(m.name, m.text);
            m.onSettingChanged();
        }
        if (data.theme() != null) Theme.palette = Math.floorMod(data.theme(), Theme.PALETTES.size());
        if (data.accent() != null) Theme.accent = Math.floorMod(data.accent(), Theme.ACCENTS.size());
        if (data.scale() != null) Theme.scale = Math.max(0.75f, Math.min(1.5f, data.scale()));
        if (data.animations() != null) Theme.animations = data.animations();
        if (data.notifications() != null) Theme.notifications = data.notifications();
    }

    static String export() {
        Map<String, Integer> values = new HashMap<>(), keys = new HashMap<>();
        Map<String, List<String>> lists = new HashMap<>();
        Map<String, String> texts = new HashMap<>();
        for (Module m : Modules.ALL) {
            for (Module.Setting s : m.settings) values.put(m.name + "." + s.name, s.value);
            if (m.key >= 0) keys.put(m.name, m.key);
            if (m.list != null) lists.put(m.name, new ArrayList<>(m.list));
            if (m.textName != null) texts.put(m.name, m.text);
        }
        return new Gson().toJson(new Data(Modules.ALL.stream().filter(m -> m.enabled).map(m -> m.name).toList(),
            null, Theme.palette, Theme.accent, Theme.scale, Theme.animations, Theme.notifications,
            values, Perf.backup, Perf.baseView, keys, lists, texts));
    }

    public static void save() {
        try {
            Files.writeString(FILE, export());
        } catch (IOException e) {
            Anarchia.LOG.warn("Nao foi possivel salvar a config", e);
        }
    }

    static boolean importJson(String json, boolean external) {
        try {
            Data data = new Gson().fromJson(json, Data.class);
            if (data == null || data.enabled() == null) return false;
            apply(data, external);
            save();
            return true;
        } catch (RuntimeException e) {
            Anarchia.LOG.warn("Importacao invalida", e);
            return false;
        }
    }

    static List<String> profiles() {
        if (!Files.isDirectory(PROFILES)) return List.of();
        try (Stream<Path> files = Files.list(PROFILES)) {
            return files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                .map(n -> n.substring(0, n.length() - 5)).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    static boolean saveProfile(String name) {
        try {
            Files.createDirectories(PROFILES);
            Files.writeString(PROFILES.resolve(name + ".json"), export());
            return true;
        } catch (IOException e) {
            Anarchia.LOG.warn("Nao foi possivel salvar o perfil", e);
            return false;
        }
    }

    static boolean loadProfile(String name) {
        try {
            return importJson(Files.readString(PROFILES.resolve(name + ".json")), false);
        } catch (IOException e) {
            return false;
        }
    }

    static void deleteProfile(String name) {
        try {
            Files.deleteIfExists(PROFILES.resolve(name + ".json"));
        } catch (IOException e) {
            Anarchia.LOG.warn("Nao foi possivel apagar o perfil", e);
        }
    }
}
