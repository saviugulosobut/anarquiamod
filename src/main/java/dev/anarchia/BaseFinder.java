package dev.anarchia;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Varre os chunks carregados, alguns por tick, atras dos blocos escolhidos. */
public class BaseFinder extends Module {
    public record Find(BlockPos pos, int count) {}

    public final Map<Long, Find> finds = new LinkedHashMap<>();
    private final Walker walker = new Walker();
    private World world;
    private int cursor;

    BaseFinder() {
        super("BaseFinder", Category.WORLD);
        option("MinBlocos", 4, 1, 64, 1);
        option("Chunks/tick", 2, 1, 8, 1);
        list = new TreeSet<>(Set.of("minecraft:ender_chest", "minecraft:hopper", "minecraft:beacon", "minecraft:shulker_box"));
        for (String color : new String[]{"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
                "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"}) {
            list.add("minecraft:" + color + "_shulker_box");
        }
    }

    void clear() {
        finds.clear();
        cursor = 0;
    }

    void walkTo(MinecraftClient mc, BlockPos pos) {
        if (!enabled) toggle();
        world = mc.world;
        walker.start(mc, pos);
    }

    void stopWalking(MinecraftClient mc) {
        walker.stop(mc);
    }

    @Override public void onDisable(MinecraftClient mc) {
        walker.stop(mc);
    }

    @Override void onSettingChanged() {
        clear();
    }

    @Override public void tick(MinecraftClient mc) {
        if (world != mc.world) {
            world = mc.world;
            walker.stop(mc);
            clear();
        }
        walker.tick(mc);
        Set<Block> wanted = new HashSet<>();
        for (String id : list) {
            Identifier identifier = Identifier.tryParse(id);
            if (identifier != null && Registries.BLOCK.containsId(identifier)) wanted.add(Registries.BLOCK.get(identifier));
        }
        if (wanted.isEmpty()) return;
        int radius = mc.options.getViewDistance().getValue();
        int side = radius * 2 + 1;
        ChunkPos center = mc.player.getChunkPos();
        for (int n = 0; n < val(1); n++) {
            cursor = (cursor + 1) % (side * side);
            WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(
                center.x - radius + cursor % side, center.z - radius + cursor / side);
            if (chunk != null) scan(mc, chunk, wanted);
        }
    }

    private void scan(MinecraftClient mc, WorldChunk chunk, Set<Block> wanted) {
        int count = 0;
        BlockPos first = null;
        ChunkSection[] sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            ChunkSection section = sections[i];
            if (section.isEmpty() || !section.hasAny(state -> wanted.contains(state.getBlock()))) continue;
            for (int x = 0; x < 16; x++)
                for (int y = 0; y < 16; y++)
                    for (int z = 0; z < 16; z++) {
                        if (!wanted.contains(section.getBlockState(x, y, z).getBlock())) continue;
                        count++;
                        if (first == null) first = new BlockPos(chunk.getPos().getStartX() + x,
                            chunk.getBottomY() + i * 16 + y, chunk.getPos().getStartZ() + z);
                    }
        }
        long key = chunk.getPos().toLong();
        if (count < val(0)) {
            finds.remove(key);
            return;
        }
        if (finds.put(key, new Find(first, count)) == null) report(mc, first, count);
    }

    private void report(MinecraftClient mc, BlockPos pos, int count) {
        String line = mc.world.getRegistryKey().getValue().getPath() + " " + pos.getX() + " " + pos.getY() + " "
            + pos.getZ() + " (" + count + " blocos)";
        mc.player.sendMessage(Text.literal("[BaseFinder] " + line), false);
        try {
            Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("anarchia-bases.txt"), line + "\n",
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            Anarchia.LOG.warn("Nao foi possivel salvar a base", e);
        }
    }

    // ex.: "Base 120m NL (x -340 z 912)"
    String nearest(BlockPos from) {
        Find best = null;
        for (Find find : finds.values()) {
            if (best == null || find.pos().getSquaredDistance(from) < best.pos().getSquaredDistance(from)) best = find;
        }
        if (best == null) return null;
        int dx = best.pos().getX() - from.getX(), dz = best.pos().getZ() - from.getZ();
        String direction = (Math.abs(dz) * 2 >= Math.abs(dx) ? (dz < 0 ? "N" : "S") : "")
            + (Math.abs(dx) * 2 >= Math.abs(dz) ? (dx < 0 ? "O" : "L") : "");
        return "Base " + (int) Math.hypot(dx, dz) + "m " + direction + " (x " + best.pos().getX() + " z " + best.pos().getZ() + ")";
    }
}
