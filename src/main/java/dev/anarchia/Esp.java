package dev.anarchia;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.Block;
import net.minecraft.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.DispenserBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

final class Esp {
    static class EntityEsp extends Module {
        EntityEsp() {
            super("EntityESP", Category.RENDER);
            choice("Alvo", 0, "Todos vivos", "Jogadores", "Monstros", "Animais");
            option("Alcance", 64, 16, 256, 16);
            choice("Cor", 0, Draw.COLOR_NAMES);
            choice("Tracers", 0, "Nao", "Sim");
            desc = "Caixas nas entidades carregadas, visiveis atraves de paredes.";
            Draw.register(this::paint);
        }

        private void paint(WorldRenderContext context, Draw draw) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (!enabled) return;
            float delta = context.tickCounter().getTickDelta(false);
            for (Entity e : mc.world.getEntities()) {
                if (e == mc.player || !(e instanceof LivingEntity) || mc.player.distanceTo(e) > val(1)) continue;
                if (value == 1 && !(e instanceof PlayerEntity) || value == 2 && !(e instanceof Monster)
                        || value == 3 && !(e instanceof PassiveEntity)) continue;
                Box box = e.getBoundingBox().offset(e.getLerpedPos(delta).subtract(e.getPos()));
                draw.box(box, Draw.COLORS[val(2)]);
                if (val(3) == 1) draw.tracer(context, box.getCenter(), Draw.COLORS[val(2)]);
            }
        }
    }

    static class Nametags extends Module {
        Nametags() {
            super("Nametags", Category.RENDER);
            option("Alcance", 128, 16, 256, 16);
            desc = "Nome, vida e distancia dos jogadores, atraves de paredes.";
            Draw.register(this::paint);
        }

        private void paint(WorldRenderContext context, Draw draw) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (!enabled) return;
            float delta = context.tickCounter().getTickDelta(false);
            for (PlayerEntity p : mc.world.getPlayers()) {
                float distance = mc.player.distanceTo(p);
                if (p == mc.player || distance > value) continue;
                Draw.label(context, p.getLerpedPos(delta).add(0, p.getHeight() + 0.8, 0),
                    String.format("%s %.0f HP %.0fm", p.getName().getString(), p.getHealth() + p.getAbsorptionAmount(), distance),
                    0xFFFFFFFF);
            }
        }
    }

    private record Mark(BlockPos pos, int color) {}

    static class StorageEsp extends Module {
        private final List<Mark> found = new ArrayList<>();
        private World world;
        private int wait;

        StorageEsp() {
            super("StorageESP", Category.RENDER);
            option("Alcance", 64, 16, 192, 16);
            choice("Cor", 0, "Por tipo", "Vermelho", "Verde", "Azul", "Amarelo", "Roxo", "Branco");
            choice("Tracers", 0, "Nao", "Sim");
            desc = "Destaca baus, shulkers, barris, funis e fornalhas.";
            Draw.register((context, draw) -> {
                if (enabled) paintMarks(context, draw, found, world, val(2) == 1);
            });
        }

        @Override void onSettingChanged() {
            wait = 0;
        }

        @Override public void tick(MinecraftClient mc) {
            if (wait-- > 0) return;
            wait = 20;
            world = mc.world;
            found.clear();
            chunks(mc, value, chunk -> {
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    int type = color(be);
                    if (type < 0 || !be.getPos().isWithinDistance(mc.player.getPos(), value)) continue;
                    found.add(new Mark(be.getPos(), val(1) == 0 ? Draw.COLORS[type] : Draw.COLORS[val(1) - 1]));
                }
            });
        }

        private int color(BlockEntity be) {
            if (be instanceof ShulkerBoxBlockEntity) return 4;
            if (be instanceof EnderChestBlockEntity) return 2;
            if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) return 3;
            if (be instanceof HopperBlockEntity || be instanceof DispenserBlockEntity
                    || be instanceof AbstractFurnaceBlockEntity) return 5;
            return -1;
        }
    }

    static class BlockEsp extends Module {
        private static final int LIMIT = 512;
        private final List<Mark> found = new ArrayList<>();
        private World world;
        private int wait;

        BlockEsp() {
            super("BlockESP", Category.RENDER);
            option("Alcance", 32, 16, 64, 8);
            choice("Cor", 1, Draw.COLOR_NAMES);
            choice("Tracers", 0, "Nao", "Sim");
            list = new TreeSet<>(Set.of("minecraft:ancient_debris"));
            desc = "Destaca os blocos da lista (no maximo 512).";
            Draw.register((context, draw) -> {
                if (enabled) paintMarks(context, draw, found, world, val(2) == 1);
            });
        }

        @Override void onSettingChanged() {
            wait = 0;
        }

        @Override public void tick(MinecraftClient mc) {
            if (wait-- > 0) return;
            wait = 40;
            world = mc.world;
            found.clear();
            Set<Block> wanted = new HashSet<>();
            for (String id : list) {
                Identifier identifier = Identifier.tryParse(id);
                if (identifier != null && Registries.BLOCK.containsId(identifier)) wanted.add(Registries.BLOCK.get(identifier));
            }
            if (wanted.isEmpty()) return;
            chunks(mc, value, chunk -> scan(mc, chunk, wanted));
        }

        private void scan(MinecraftClient mc, WorldChunk chunk, Set<Block> wanted) {
            ChunkSection[] sections = chunk.getSectionArray();
            for (int i = 0; i < sections.length; i++) {
                ChunkSection section = sections[i];
                if (section.isEmpty() || !section.hasAny(state -> wanted.contains(state.getBlock()))) continue;
                for (int x = 0; x < 16; x++)
                    for (int y = 0; y < 16; y++)
                        for (int z = 0; z < 16; z++) {
                            if (found.size() >= LIMIT || !wanted.contains(section.getBlockState(x, y, z).getBlock())) continue;
                            BlockPos pos = new BlockPos(chunk.getPos().getStartX() + x,
                                chunk.getBottomY() + i * 16 + y, chunk.getPos().getStartZ() + z);
                            if (pos.isWithinDistance(mc.player.getPos(), value)) found.add(new Mark(pos, Draw.COLORS[val(1)]));
                        }
            }
        }
    }

    // chunks carregados ao redor, do centro para fora
    private static void chunks(MinecraftClient mc, int range, Consumer<WorldChunk> action) {
        ChunkPos center = mc.player.getChunkPos();
        int radius = (range + 15) / 16;
        for (int ring = 0; ring <= radius; ring++)
            for (int x = -ring; x <= ring; x++)
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
                    WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(center.x + x, center.z + z);
                    if (chunk != null) action.accept(chunk);
                }
    }

    private static void paintMarks(WorldRenderContext context, Draw draw, List<Mark> marks, World world, boolean tracers) {
        if (world != MinecraftClient.getInstance().world) return;
        for (Mark mark : marks) {
            draw.box(new Box(mark.pos()), mark.color());
            if (tracers) draw.tracer(context, Vec3d.ofCenter(mark.pos()), mark.color());
        }
    }
}
