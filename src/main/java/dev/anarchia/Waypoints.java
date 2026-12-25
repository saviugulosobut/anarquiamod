package dev.anarchia;

import com.google.gson.Gson;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Pontos salvos por servidor e dimensao, geridos pelo comando /wp. */
class Waypoints extends Module {
    private record Point(String name, String server, String dimension, int x, int y, int z) {}

    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("anarchia-waypoints.json");
    private final List<Point> points = new ArrayList<>();
    private boolean readFailed;

    Waypoints() {
        super("Waypoints", Category.RENDER);
        choice("Cor", 3, Draw.COLOR_NAMES);
        choice("Tracers", 0, "Nao", "Sim");
        desc = "Comandos: /wp add nome, /wp del nome, /wp list.";
        load();
        Draw.register(this::paint);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> dispatcher.register(
            ClientCommandManager.literal("wp")
                .then(ClientCommandManager.literal("add")
                    .then(ClientCommandManager.argument("nome", StringArgumentType.word()).executes(c -> {
                        c.getSource().sendFeedback(Text.literal(add(StringArgumentType.getString(c, "nome"))));
                        return 1;
                    })))
                .then(ClientCommandManager.literal("del")
                    .then(ClientCommandManager.argument("nome", StringArgumentType.word()).executes(c -> {
                        String name = StringArgumentType.getString(c, "nome");
                        boolean removed = points.removeIf(p -> p.name().equals(name) && here(p));
                        if (removed) save();
                        c.getSource().sendFeedback(Text.literal(removed ? "Waypoint apagado" : "Waypoint nao encontrado"));
                        return 1;
                    })))
                .then(ClientCommandManager.literal("list").executes(c -> {
                    points.stream().filter(Waypoints::here).forEach(p -> c.getSource().sendFeedback(
                        Text.literal(p.name() + ": " + p.x() + " " + p.y() + " " + p.z())));
                    return 1;
                }))));
    }

    private static String server() {
        var entry = MinecraftClient.getInstance().getCurrentServerEntry();
        return entry == null ? "local" : entry.address;
    }

    private static String dimension() {
        return MinecraftClient.getInstance().world.getRegistryKey().getValue().toString();
    }

    private static boolean here(Point p) {
        return p.server().equals(server()) && p.dimension().equals(dimension());
    }

    private String add(String name) {
        var pos = MinecraftClient.getInstance().player.getBlockPos();
        points.removeIf(p -> p.name().equals(name) && here(p));
        points.add(new Point(name, server(), dimension(), pos.getX(), pos.getY(), pos.getZ()));
        save();
        return "Waypoint " + name + " salvo" + (enabled ? "" : " (ligue o modulo Waypoints para ver)");
    }

    private void paint(WorldRenderContext context, Draw draw) {
        if (!enabled) return;
        var player = MinecraftClient.getInstance().player;
        int color = Draw.COLORS[value];
        for (Point p : points) {
            if (!here(p)) continue;
            Vec3d center = new Vec3d(p.x() + 0.5, p.y() + 0.5, p.z() + 0.5);
            draw.box(new Box(p.x(), p.y(), p.z(), p.x() + 1, p.y() + 2, p.z() + 1), color);
            if (val(1) == 1) draw.tracer(context, center, color);
            Draw.label(context, center.add(0, 2, 0),
                p.name() + " " + (int) player.getPos().distanceTo(center) + "m", color);
        }
    }

    private void load() {
        if (!Files.exists(file)) return;
        try {
            Point[] saved = new Gson().fromJson(Files.readString(file), Point[].class);
            if (saved != null) points.addAll(List.of(saved));
        } catch (IOException | RuntimeException e) {
            readFailed = true; // nao sobrescreve um arquivo que nao deu para ler
            Anarchia.LOG.warn("Waypoints invalidos", e);
        }
    }

    private void save() {
        if (readFailed) return;
        try {
            Files.writeString(file, new Gson().toJson(points));
        } catch (IOException e) {
            Anarchia.LOG.warn("Nao foi possivel salvar os waypoints", e);
        }
    }
}
