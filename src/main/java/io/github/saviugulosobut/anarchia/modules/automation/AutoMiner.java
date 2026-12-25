package io.github.saviugulosobut.anarchia.modules.automation;

import io.github.saviugulosobut.anarchia.config.Config;
import io.github.saviugulosobut.anarchia.module.Category;
import io.github.saviugulosobut.anarchia.module.Module;
import io.github.saviugulosobut.anarchia.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class AutoMiner extends Module {
    /** Lido pelo mixin e pelo HUD. */
    public static BlockPos target;
    public static String status = "";

    private final Setting range = add(Setting.num("Alcance", 4.5, 1, 4.5, 0.5));
    private final Setting minDurability = add(Setting.num("Durabilidade mínima", 20, 0, 200, 5));
    private final Setting pauseFull = add(Setting.bool("Pausar com inventário cheio", true));
    private final Setting avoidLava = add(Setting.bool("Evitar lava vizinha", true));

    public AutoMiner() { super("AutoMiner", "Minera os blocos escolhidos ao alcance", Category.AUTOMATION); }

    @Override
    public void tick(Minecraft mc) {
        var player = mc.player;
        if (mc.screen != null || player.isUsingItem()) { stop(mc, "pausado"); return; }
        if (pauseFull.on() && player.getInventory().getFreeSlot() == -1) { stop(mc, "inventário cheio"); return; }
        if (Config.MINER_BLOCKS.isEmpty()) { stop(mc, "nenhum bloco selecionado"); return; }

        BlockHitResult hit = target == null ? null : check(mc, target);
        if (hit == null) {
            stop(mc, "procurando");
            hit = search(mc);
            if (hit == null) return;
            target = hit.getBlockPos();
        }
        int tool = bestTool(mc, mc.level.getBlockState(target));
        if (tool < 0) { stop(mc, "sem ferramenta adequada"); return; }
        player.getInventory().selected = tool;
        look(mc, hit.getLocation());
        Direction face = hit.getDirection();
        if (mc.gameMode.continueDestroyBlock(target, face)) player.swing(InteractionHand.MAIN_HAND);
        status = "minerando " + mc.level.getBlockState(target).getBlock().getName().getString();
    }

    private BlockHitResult search(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition();
        int r = (int) Math.ceil(range.get());
        BlockPos origin = BlockPos.containing(eye);
        BlockHitResult best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-r, -r, -r), origin.offset(r, r, r))) {
            double dist = eye.distanceToSqr(Vec3.atCenterOf(pos));
            if (dist >= bestDist) continue;
            BlockHitResult hit = check(mc, pos);
            if (hit == null || bestTool(mc, mc.level.getBlockState(pos)) < 0) continue;
            best = hit;
            bestDist = dist;
        }
        return best;
    }

    /** Retorna a face visível do bloco, ou null se ele não puder ser minerado agora. */
    private BlockHitResult check(Minecraft mc, BlockPos pos) {
        BlockState state = mc.level.getBlockState(pos);
        if (state.isAir() || state.getDestroySpeed(mc.level, pos) < 0) return null;
        if (!Config.MINER_BLOCKS.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString())) return null;
        if (pos.equals(mc.player.blockPosition().below())) return null;
        if (avoidLava.on()) {
            for (Direction d : Direction.values()) {
                if (mc.level.getFluidState(pos.relative(d)).is(FluidTags.LAVA)) return null;
            }
        }
        BlockPos fixed = pos.immutable();
        Vec3 eye = mc.player.getEyePosition();
        BlockHitResult hit = mc.level.clip(new ClipContext(eye, Vec3.atCenterOf(fixed),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(fixed)) return null;
        return eye.distanceTo(hit.getLocation()) <= range.get() ? hit : null;
    }

    private int bestTool(Minecraft mc, BlockState state) {
        int best = -1;
        float bestSpeed = 0;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.isDamageableItem() && stack.getMaxDamage() - stack.getDamageValue() <= minDurability.asInt()) continue;
            if (state.requiresCorrectToolForDrops() && !stack.isCorrectToolForDrops(state)) continue;
            float speed = stack.getDestroySpeed(state);
            if (speed > bestSpeed) { best = i; bestSpeed = speed; }
        }
        return best;
    }

    private void look(Minecraft mc, Vec3 point) {
        Vec3 d = point.subtract(mc.player.getEyePosition());
        mc.player.setYRot((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90f);
        mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
    }

    private void stop(Minecraft mc, String why) {
        status = why;
        if (target != null && mc.gameMode != null) mc.gameMode.stopDestroyBlock();
        target = null;
    }

    @Override
    protected void onDisable(Minecraft mc) { stop(mc, ""); }

    @Override
    public void reset() { target = null; }
}
