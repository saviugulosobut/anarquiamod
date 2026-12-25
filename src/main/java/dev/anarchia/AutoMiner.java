package dev.anarchia;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Minera o que estiver ao alcance e visivel. Nao anda ate os blocos. */
public class AutoMiner extends Module {
    private BlockPos target;
    private int cooldown;
    private final List<BlockPos> plan = new ArrayList<>();
    private World planWorld;

    AutoMiner() {
        super("AutoMiner", Category.AUTOMATION);
        list = new TreeSet<>(Set.of("minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris"));
        choice("Modo", 0, "Blocos", "Tunel", "Corredor", "Area");
        option("Intervalo", 0, 0, 40, 2);
        option("Alcance", 5, 2, 6, 1);
        option("Tamanho", 16, 4, 64, 4);
    }

    public boolean isMining() {
        return enabled && target != null;
    }

    public BlockPos target() {
        return target;
    }

    @Override public void tick(MinecraftClient mc) {
        if (mc.currentScreen != null) { pause(mc); return; }
        if (mc.player.getInventory().getEmptySlot() == -1) {
            pause(mc);
            mc.player.sendMessage(Text.literal("AutoMiner pausado: inventario cheio"), true);
            return;
        }
        if (cooldown > 0) { cooldown--; return; }
        if (val(0) != 0 && (plan.isEmpty() || planWorld != mc.world)) makePlan(mc);
        BlockHitResult hit = target == null ? null : visible(mc, target);
        if (hit == null || !wanted(mc, target)) {
            boolean broke = target != null && mc.world.getBlockState(target).isAir();
            pause(mc);
            if (broke && val(1) > 0) { cooldown = val(1); return; }
            hit = findTarget(mc);
            if (hit == null) return;
            target = hit.getBlockPos();
        }
        if (!pickTool(mc, mc.world.getBlockState(target))) {
            pause(mc);
            mc.player.sendMessage(Text.literal("AutoMiner: sem ferramenta adequada"), true);
            return;
        }
        look(mc, hit.getPos());
        if (mc.interactionManager.updateBlockBreakingProgress(target, hit.getSide())) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    // pausa sem perder o plano, para retomar depois
    void pause(MinecraftClient mc) {
        if (target != null && mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        target = null;
    }

    @Override public void onDisable(MinecraftClient mc) {
        pause(mc);
        plan.clear();
    }

    @Override void onSettingChanged() {
        plan.clear();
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
        BlockState state = mc.world.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || state.getHardness(mc.world, pos) < 0) return false;
        // nao abre bloco encostado em lava
        for (Direction side : Direction.values()) {
            if (mc.world.getFluidState(pos.offset(side)).isIn(FluidTags.LAVA)) return false;
        }
        return val(0) != 0 ? plan.contains(pos) : list.contains(Registries.BLOCK.getId(state.getBlock()).toString());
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
