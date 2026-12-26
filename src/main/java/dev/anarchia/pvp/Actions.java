package dev.anarchia.pvp;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** Interacoes normais do cliente, sempre dentro do alcance do jogo. */
final class Actions {
    static void look(MinecraftClient mc, Vec3d point) {
        Vec3d d = point.subtract(mc.player.getEyePos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }

    static boolean inEntityReach(MinecraftClient mc, Entity entity) {
        double reach = mc.player.getEntityInteractionRange();
        return entity.getBoundingBox().squaredMagnitude(mc.player.getEyePos()) < reach * reach;
    }

    static boolean inBlockReach(MinecraftClient mc, BlockPos pos) {
        double reach = mc.player.getBlockInteractionRange();
        return new Box(pos).squaredMagnitude(mc.player.getEyePos()) < reach * reach;
    }

    static void attack(MinecraftClient mc, Entity entity) {
        look(mc, entity.getBoundingBox().getCenter());
        mc.interactionManager.attackEntity(mc.player, entity);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    static void use(MinecraftClient mc, int slot, BlockPos block, Direction face) {
        mc.player.getInventory().selectedSlot = slot;
        Vec3d point = Vec3d.ofCenter(block).add(Vec3d.of(face.getVector()).multiply(0.5));
        look(mc, point);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(point, face, block, false));
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    /** coloca um bloco encostado em um vizinho solido */
    static boolean place(MinecraftClient mc, int slot, BlockPos pos) {
        if (!mc.world.getBlockState(pos).isReplaceable() || !inBlockReach(mc, pos)
                || !mc.world.getOtherEntities(null, new Box(pos)).isEmpty()) return false;
        for (Direction side : Direction.values()) {
            BlockPos support = pos.offset(side);
            var state = mc.world.getBlockState(support);
            if (state.isReplaceable() || state.hasBlockEntity() || state.isOf(Blocks.RESPAWN_ANCHOR)
                    || !inBlockReach(mc, support)) continue;
            use(mc, slot, support, side.getOpposite());
            return true;
        }
        return false;
    }
}
