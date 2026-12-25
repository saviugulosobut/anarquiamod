package io.github.saviugulosobut.anarchia.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.saviugulosobut.anarchia.AnarchiaClient;
import io.github.saviugulosobut.anarchia.module.Module;
import io.github.saviugulosobut.anarchia.module.ModuleManager;
import io.github.saviugulosobut.anarchia.module.Setting;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;

public final class Config {
    /** Ids dos blocos que o AutoMiner pode quebrar. */
    public static final Set<String> MINER_BLOCKS = new TreeSet<>();

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("anarchia.json"); }

    public static void load() {
        if (!Files.exists(file())) {
            ModuleManager.MODULES.stream().filter(m -> m.name.equals("HUD")).forEach(m -> m.setEnabled(true));
            return;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            if (root.has("minerBlocks")) root.getAsJsonArray("minerBlocks").forEach(e -> MINER_BLOCKS.add(e.getAsString()));
            for (Module m : ModuleManager.MODULES) {
                JsonObject o = root.getAsJsonObject(m.name);
                if (o == null) continue;
                m.setEnabled(o.get("enabled").getAsBoolean());
                m.key = o.get("key").getAsInt();
                for (Setting s : m.settings) if (o.has(s.name)) s.set(o.get(s.name).getAsDouble());
            }
        } catch (Exception e) {
            AnarchiaClient.LOG.error("Config inválida, usando padrões", e);
        }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        JsonArray blocks = new JsonArray();
        MINER_BLOCKS.forEach(blocks::add);
        root.add("minerBlocks", blocks);
        for (Module m : ModuleManager.MODULES) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.isEnabled());
            o.addProperty("key", m.key);
            for (Setting s : m.settings) o.addProperty(s.name, s.get());
            root.add(m.name, o);
        }
        try {
            Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(root));
        } catch (Exception e) {
            AnarchiaClient.LOG.error("Não foi possível salvar a config", e);
        }
    }
}
