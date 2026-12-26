package dev.anarchia.pvp.movement;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.util.List;

/** Persegue pelo caminho do PathPlanner; o recuo continua em linha reta. */
public final class CombatMovement {
    private static final int REPLAN = 10, LIMIT = 2000;
    private List<PathPlanner.Node> path = List.of();
    private int index, replan, stuck;
    private boolean moving;
    private Vec3d last = Vec3d.ZERO;
    private String note = "";

    public String note() {
        return note;
    }

    public void tick(MinecraftClient mc, PlayerEntity enemy, Vec3d chase, boolean retreat) {
        var player = mc.player;
        note = "";
        double ex = enemy.getX() - player.getX(), ez = enemy.getZ() - player.getZ();
        double flat = Math.max(0.01, Math.hypot(ex, ez));
        if (retreat) {
            double dx = -ex / flat, dz = -ez / flat;
            look(mc, player.getEyePos().add(dx, 0, dz));
            if (safeGround(mc, BlockPos.ofFloored(player.getX() + dx, player.getY() + 0.5, player.getZ() + dz))) {
                press(mc, player.horizontalCollision);
            } else {
                note = "caminho perigoso";
                release(mc);
            }
            return;
        }
        if (flat <= 2.8 && Math.abs(enemy.getY() - player.getY()) <= 1.5) {
            release(mc);
            look(mc, enemy.getEyePos());
            return;
        }
        // no ar mantem o que ja estava apertado
        if (moving && !player.isOnGround()) return;
        if (moving && player.getPos().squaredDistanceTo(last) < 0.01) stuck++;
        else stuck = 0;
        last = player.getPos();
        BlockPos feet = BlockPos.ofFloored(player.getX(), player.getY() + 0.5, player.getZ());
        if (--replan <= 0 || index >= path.size() || stuck > 20) {
            BlockPos goal = BlockPos.ofFloored(chase.x, chase.y + 0.5, chase.z);
            path = PathPlanner.find(grid(mc), new PathPlanner.Node(feet.getX(), feet.getY(), feet.getZ()),
                new PathPlanner.Node(goal.getX(), goal.getY(), goal.getZ()), LIMIT);
            index = 0;
            replan = REPLAN;
        }
        while (index < path.size() && reached(player.getPos(), path.get(index))) index++;
        if (index >= path.size()) {
            release(mc);
            note = "sem caminho";
            look(mc, enemy.getEyePos());
            return;
        }
        var node = path.get(index);
        look(mc, new Vec3d(node.x() + 0.5, player.getEyeY(), node.z() + 0.5));
        boolean jump = node.y() > feet.getY() || player.horizontalCollision || stuck > 20;
        if (stuck > 20) stuck = 0;
        press(mc, jump);
    }

    private static boolean reached(Vec3d pos, PathPlanner.Node node) {
        return Math.hypot(node.x() + 0.5 - pos.x, node.z() + 0.5 - pos.z) < 0.4 && Math.abs(node.y() - pos.y) < 1.2;
    }

    private void press(MinecraftClient mc, boolean jump) {
        mc.options.forwardKey.setPressed(true);
        mc.options.jumpKey.setPressed(jump);
        mc.player.setSprinting(true);
        moving = true;
    }

    public void release(MinecraftClient mc) {
        path = List.of();
        replan = 0;
        stuck = 0;
        if (!moving) return;
        moving = false;
        mc.options.forwardKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    private static PathPlanner.Grid grid(MinecraftClient mc) {
        var world = mc.world;
        var pos = new BlockPos.Mutable();
        return new PathPlanner.Grid() {
            @Override public boolean solid(int x, int y, int z) {
                pos.set(x, y, z);
                return !world.getBlockState(pos).getCollisionShape(world, pos).isEmpty();
            }

            @Override public boolean danger(int x, int y, int z) {
                pos.set(x, y, z);
                if (world.getChunkManager().getWorldChunk(x >> 4, z >> 4) == null) return true;
                var state = world.getBlockState(pos);
                var shape = state.getCollisionShape(world, pos);
                // cercas e muros (mais de 1 bloco de altura) tambem nao servem
                return !state.getFluidState().isEmpty() || state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE)
                    || state.isOf(Blocks.MAGMA_BLOCK) || state.isOf(Blocks.CACTUS) || state.isOf(Blocks.COBWEB)
                    || state.isOf(Blocks.CAMPFIRE) || state.isOf(Blocks.SOUL_CAMPFIRE)
                    || state.isOf(Blocks.SWEET_BERRY_BUSH) || state.isOf(Blocks.POWDER_SNOW)
                    || state.isOf(Blocks.WITHER_ROSE) || state.isOf(Blocks.POINTED_DRIPSTONE)
                    || !shape.isEmpty() && shape.getMax(Direction.Axis.Y) > 1;
            }
        };
    }

    // recuo: nao anda para lava, fogo ou queda maior que 3 blocos
    private static boolean safeGround(MinecraftClient mc, BlockPos pos) {
        for (int down = 0; down <= 4; down++) {
            BlockPos check = pos.down(down);
            var state = mc.world.getBlockState(check);
            if (state.getFluidState().isIn(FluidTags.LAVA) || state.isOf(Blocks.FIRE)) return false;
            if (!state.getCollisionShape(mc.world, check).isEmpty()) return true;
        }
        return false;
    }

    private static void look(MinecraftClient mc, Vec3d point) {
        Vec3d d = point.subtract(mc.player.getEyePos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }
}
