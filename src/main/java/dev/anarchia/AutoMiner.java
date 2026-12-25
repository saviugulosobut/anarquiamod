package dev.anarchia;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Minera os blocos da lista; no modo Blocos pode cavar ate eles e recolher o drop. */
public class AutoMiner extends Module {
    private BlockPos target, digging, step, ore, lastOre;
    private int cooldown, stepTicks, pickTicks, age, cursor;
    private boolean walking;
    private final List<BlockPos> plan = new ArrayList<>();
    private final List<BlockPos> clear = new ArrayList<>();
    private final Set<BlockPos> skip = new HashSet<>();
    private final Map<Long, List<BlockPos>> ores = new HashMap<>();
    private World planWorld, world;

    AutoMiner() {
        super("AutoMiner", Category.AUTOMATION);
        list = new TreeSet<>(Set.of("minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris"));
        choice("Modo", 0, "Blocos", "Tunel", "Corredor", "Area");
        option("Intervalo", 0, 0, 40, 2);
        option("Alcance", 5, 2, 6, 1);
        option("Tamanho", 16, 4, 64, 4);
        choice("Andar", 0, "Sim", "Nao");
    }

    public boolean isMining() {
        return enabled && target() != null;
    }

    public BlockPos target() {
        return target != null ? target : digging;
    }

    @Override public void tick(MinecraftClient mc) {
        if (world != mc.world) {
            world = mc.world;
            reset(mc);
        }
        scan(mc);
        if (mc.currentScreen != null) { pause(mc); return; }
        boolean walk = val(0) == 0 && val(4) == 0;
        if (walk && (mc.player.hurtTime > 0 || mc.options.backKey.isPressed() || mc.options.sneakKey.isPressed())) {
            mc.player.sendMessage(Text.literal("AutoMiner parado: dano ou cancelado"), false);
            toggle();
            return;
        }
        if (mc.player.getInventory().getEmptySlot() == -1) {
            pause(mc);
            mc.player.sendMessage(Text.literal("AutoMiner pausado: inventario cheio"), true);
            return;
        }
        if (cooldown > 0) { cooldown--; return; }
        if (val(0) != 0 && (plan.isEmpty() || planWorld != mc.world)) makePlan(mc);
        BlockHitResult hit = target == null ? null : visible(mc, target);
        if (hit == null || !wanted(mc, target)) {
            if (target != null) {
                boolean broke = mc.world.getBlockState(target).isAir();
                if (broke) {
                    lastOre = target;
                    pickTicks = 0;
                }
                pause(mc);
                if (broke && val(1) > 0) { cooldown = val(1); return; }
            }
            // enquanto caminha, procura ao alcance so a cada 5 ticks (celular fraco)
            hit = walk && ++age % 5 != 0 ? null : findTarget(mc);
            if (hit == null) {
                if (walk) navigate(mc);
                return;
            }
            release(mc);
            step = null;
            digging = null;
            target = hit.getBlockPos();
        }
        mine(mc, target, hit);
    }

    private void mine(MinecraftClient mc, BlockPos pos, BlockHitResult hit) {
        if (!pickTool(mc, mc.world.getBlockState(pos))) {
            pause(mc);
            cooldown = 20;
            mc.player.sendMessage(Text.literal("AutoMiner: sem ferramenta adequada"), true);
            return;
        }
        look(mc, hit.getPos());
        if (mc.interactionManager.updateBlockBreakingProgress(pos, hit.getSide())) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    // um passo por vez: escolhe a casa vizinha, abre espaco e anda ate ela
    private void navigate(MinecraftClient mc) {
        var player = mc.player;
        BlockPos cur = BlockPos.ofFloored(player.getX(), player.getY() + 0.5, player.getZ());
        if (step == null) {
            digging = null;
            if (!player.isOnGround()) return;
            BlockPos goal = null;
            if (lastOre != null) {
                var drops = mc.world.getEntitiesByClass(ItemEntity.class, new Box(lastOre).expand(4), e -> true);
                if (drops.isEmpty() || ++pickTicks > 40) lastOre = null;
                else goal = drops.get(0).getBlockPos();
            }
            if (goal == null) {
                if (ore == null || !isOre(mc, ore)) ore = nearestOre(mc);
                if (ore == null) {
                    release(mc);
                    cooldown = 60;
                    player.sendMessage(Text.literal("AutoMiner: nenhum minerio nos chunks varridos"), true);
                    return;
                }
                goal = ore;
            }
            int dx = goal.getX() - cur.getX(), dy = goal.getY() - cur.getY(), dz = goal.getZ() - cur.getZ();
            Direction dir = dx == 0 && dz == 0 ? player.getHorizontalFacing()
                : Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST)
                : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
            // nunca cava reto para baixo: desce e sobe em escada
            int rise = dy < 0 ? -1 : dy > 1 ? 1 : 0;
            BlockPos next = dx == 0 && dz == 0 && rise == 0 ? cur : cur.offset(dir).up(rise);
            boolean floor = solid(mc, next.down()) || rise <= 0 && solid(mc, next.down(2));
            if (!floor) { fail(mc); return; }
            clear.clear();
            if (rise > 0) clear.add(cur.up(2));
            if (rise < 0) clear.add(next.up(2));
            clear.add(next.up());
            clear.add(next);
            step = next;
            stepTicks = 0;
        }
        if (++stepTicks > 200) { fail(mc); return; }
        boolean blocked = false;
        for (BlockPos pos : clear) {
            if (!mc.world.getFluidState(pos).isEmpty()) { fail(mc); return; }
            if (!solid(mc, pos)) continue;
            if (!diggable(mc, pos)) { fail(mc); return; }
            blocked = true;
            BlockHitResult hit = visible(mc, pos);
            if (hit == null) continue;
            release(mc);
            digging = pos;
            mine(mc, pos, hit);
            return;
        }
        digging = null;
        BlockPos to = step;
        if (blocked) {
            // fora do centro a parede tampa a visao: centraliza antes de desistir
            if (centered(mc, cur)) { fail(mc); return; }
            to = cur;
        }
        double x = to.getX() + 0.5 - player.getX(), z = to.getZ() + 0.5 - player.getZ();
        if (!blocked && centered(mc, step) && player.isOnGround() && cur.getY() == step.getY()) {
            release(mc);
            step = null;
            return;
        }
        Modules.ALL.stream().filter(m -> m.name.equals("AutoWalk")).forEach(m -> m.setEnabled(false));
        player.setSprinting(false);
        player.setYaw((float) Math.toDegrees(Math.atan2(z, x)) - 90);
        mc.options.forwardKey.setPressed(!centered(mc, to));
        mc.options.jumpKey.setPressed(to.getY() > cur.getY());
        walking = true;
    }

    private boolean centered(MinecraftClient mc, BlockPos pos) {
        return Math.abs(pos.getX() + 0.5 - mc.player.getX()) < 0.25 && Math.abs(pos.getZ() + 0.5 - mc.player.getZ()) < 0.25;
    }

    // caminho perigoso ou travado: ignora esse minerio
    private void fail(MinecraftClient mc) {
        if (lastOre != null) lastOre = null;
        else if (ore != null) {
            skip.add(ore);
            ore = null;
        }
        step = null;
        pause(mc);
    }

    // 2 chunks por tick, em toda a distancia de renderizacao
    private void scan(MinecraftClient mc) {
        int radius = mc.options.getViewDistance().getValue(), side = radius * 2 + 1;
        for (int n = 0; n < 2; n++) {
            cursor = (cursor + 1) % (side * side);
            WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(
                mc.player.getChunkPos().x - radius + cursor % side, mc.player.getChunkPos().z - radius + cursor / side);
            if (chunk == null) continue;
            List<BlockPos> found = new ArrayList<>();
            ChunkSection[] sections = chunk.getSectionArray();
            for (int i = 0; i < sections.length; i++) {
                ChunkSection section = sections[i];
                if (section.isEmpty() || !section.hasAny(this::listed)) continue;
                for (int x = 0; x < 16; x++)
                    for (int y = 0; y < 16; y++)
                        for (int z = 0; z < 16; z++) {
                            if (listed(section.getBlockState(x, y, z))) found.add(new BlockPos(chunk.getPos().getStartX() + x,
                                chunk.getBottomY() + i * 16 + y, chunk.getPos().getStartZ() + z));
                        }
            }
            if (found.isEmpty()) ores.remove(chunk.getPos().toLong());
            else ores.put(chunk.getPos().toLong(), found);
        }
    }

    private boolean listed(BlockState state) {
        return !state.isAir() && list.contains(Registries.BLOCK.getId(state.getBlock()).toString());
    }

    // minerios carregados e seguros, do mais perto para o mais longe
    List<BlockPos> found(MinecraftClient mc) {
        BlockPos from = mc.player.getBlockPos();
        List<BlockPos> result = new ArrayList<>();
        for (List<BlockPos> chunk : ores.values())
            for (BlockPos pos : chunk)
                if (isOre(mc, pos)) result.add(pos);
        result.sort(Comparator.comparingDouble(p -> p.getSquaredDistance(from)));
        return result;
    }

    void goTo(MinecraftClient mc, BlockPos pos) {
        set(settings.get(0), 0);
        set(settings.get(4), 0);
        if (!enabled) toggle();
        pause(mc);
        skip.remove(pos);
        lastOre = null;
        ore = pos;
        Config.save();
    }

    private BlockPos nearestOre(MinecraftClient mc) {
        for (BlockPos pos : found(mc)) {
            if (!skip.contains(pos)) return pos;
        }
        return null;
    }

    private boolean solid(MinecraftClient mc, BlockPos pos) {
        return !mc.world.getBlockState(pos).getCollisionShape(mc.world, pos).isEmpty();
    }

    // quebravel e sem agua ou lava encostada
    private boolean diggable(MinecraftClient mc, BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || state.getHardness(mc.world, pos) < 0) return false;
        for (Direction side : Direction.values()) {
            if (!mc.world.getFluidState(pos.offset(side)).isEmpty()) return false;
        }
        return true;
    }

    private boolean isOre(MinecraftClient mc, BlockPos pos) {
        return listed(mc.world.getBlockState(pos)) && diggable(mc, pos);
    }

    private void release(MinecraftClient mc) {
        if (!walking) return;
        walking = false;
        mc.options.forwardKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    // pausa sem perder o plano, para retomar depois
    void pause(MinecraftClient mc) {
        if (target() != null && mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        target = null;
        digging = null;
        step = null;
        release(mc);
    }

    private void reset(MinecraftClient mc) {
        pause(mc);
        plan.clear();
        skip.clear();
        ores.clear();
        ore = null;
        lastOre = null;
    }

    @Override public void onDisable(MinecraftClient mc) {
        reset(mc);
    }

    @Override void onSettingChanged() {
        plan.clear();
        skip.clear();
        ores.clear();
        ore = null;
    }

    // plano fixo a partir de onde o jogador esta e para onde olha; nunca cava abaixo dos pes
    private void makePlan(MinecraftClient mc) {
        plan.clear();
        planWorld = mc.world;
        Direction forward = mc.player.getHorizontalFacing(), right = forward.rotateYClockwise();
        BlockPos origin = mc.player.getBlockPos();
        int length = val(3);
        int half = val(0) == 1 ? 0 : val(0) == 2 ? 1 : length / 2;
        int height = val(0) == 1 ? 2 : 3;
        for (int d = 1; d <= length; d++)
            for (int up = height - 1; up >= 0; up--)
                for (int side = -half; side <= half; side++)
                    plan.add(origin.offset(forward, d).offset(right, side).up(up));
    }

    private boolean wanted(MinecraftClient mc, BlockPos pos) {
        if (!diggable(mc, pos)) return false;
        if (val(0) != 0) return plan.contains(pos);
        // nao quebra o bloco embaixo dos pes
        return !pos.equals(mc.player.getBlockPos().down()) && isOre(mc, pos);
    }

    private double range(MinecraftClient mc) {
        return Math.min(val(2), mc.player.getBlockInteractionRange());
    }

    private BlockHitResult findTarget(MinecraftClient mc) {
        if (val(0) != 0) {
            for (BlockPos pos : plan) {
                if (pos.getSquaredDistance(mc.player.getEyePos()) > 49 || !wanted(mc, pos)) continue;
                BlockHitResult hit = visible(mc, pos);
                if (hit != null) return hit;
            }
            return null;
        }
        Vec3d eye = mc.player.getEyePos();
        int r = MathHelper.ceil(range(mc));
        BlockHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        BlockPos center = BlockPos.ofFloored(eye);
        for (BlockPos pos : BlockPos.iterate(center.add(-r, -r, -r), center.add(r, r, r))) {
            if (!wanted(mc, pos)) continue;
            double distance = eye.squaredDistanceTo(Vec3d.ofCenter(pos));
            if (distance >= bestDistance) continue;
            BlockHitResult hit = visible(mc, pos.toImmutable());
            if (hit != null) {
                best = hit;
                bestDistance = distance;
            }
        }
        return best;
    }

    private BlockHitResult visible(MinecraftClient mc, BlockPos pos) {
        Vec3d eye = mc.player.getEyePos();
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, Vec3d.ofCenter(pos),
            RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        double range = range(mc);
        boolean ok = hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)
            && eye.squaredDistanceTo(hit.getPos()) <= range * range;
        return ok ? hit : null;
    }

    // Melhor ferramenta da hotbar, preservando as quase quebradas
    private boolean pickTool(MinecraftClient mc, BlockState state) {
        var inventory = mc.player.getInventory();
        int best = -1;
        float bestSpeed = 0;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isDamageable() && stack.getMaxDamage() - stack.getDamage() <= 10) continue;
            if (state.isToolRequired() && !stack.isSuitableFor(state)) continue;
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
                best = i;
                bestSpeed = speed;
            }
        }
        if (best >= 0) inventory.selectedSlot = best;
        return best >= 0;
    }

    private void look(MinecraftClient mc, Vec3d point) {
        Vec3d d = point.subtract(mc.player.getEyePos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }
}
