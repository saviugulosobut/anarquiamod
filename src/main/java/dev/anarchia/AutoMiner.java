package dev.anarchia;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import java.util.Set;
import java.util.TreeSet;

/** Minera blocos da lista que estejam ao alcance e visiveis. Nao anda ate eles. */
public class AutoMiner extends Module {
    public final Set<String> blocks = new TreeSet<>(Set.of("minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris"));
    private BlockPos target;

    AutoMiner() {
        super("AutoMiner", Category.AUTOMATION);
    }

    public boolean isMining() {
        return enabled && target != null;
    }

    public BlockPos target() {
        return target;
    }

    @Override public void tick(MinecraftClient mc) {
        if (mc.currentScreen != null) return;
        if (mc.player.getInventory().getEmptySlot() == -1) {
            stop(mc);
            mc.player.sendMessage(Text.literal("AutoMiner pausado: inventario cheio"), true);
            return;
        }
        BlockHitResult hit = target == null ? null : visible(mc, target);
        if (hit == null || !wanted(mc.world.getBlockState(target))) {
            stop(mc);
            hit = findTarget(mc);
            if (hit == null) return;
            target = hit.getBlockPos();
        }
        if (!pickTool(mc, mc.world.getBlockState(target))) {
            stop(mc);
            mc.player.sendMessage(Text.literal("AutoMiner: sem ferramenta adequada"), true);
            return;
        }
        look(mc, hit.getPos());
        if (mc.interactionManager.updateBlockBreakingProgress(target, hit.getSide())) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    @Override public void onDisable(MinecraftClient mc) {
        stop(mc);
    }

    private void stop(MinecraftClient mc) {
        if (target != null && mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        target = null;
    }

    private boolean wanted(BlockState state) {
        return !state.isAir() && blocks.contains(Registries.BLOCK.getId(state.getBlock()).toString());
    }

    private BlockHitResult findTarget(MinecraftClient mc) {
        Vec3d eye = mc.player.getEyePos();
        int r = MathHelper.ceil(mc.player.getBlockInteractionRange());
        BlockHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        BlockPos center = BlockPos.ofFloored(eye);
        for (BlockPos pos : BlockPos.iterate(center.add(-r, -r, -r), center.add(r, r, r))) {
            if (!wanted(mc.world.getBlockState(pos))) continue;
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
        double range = mc.player.getBlockInteractionRange();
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
