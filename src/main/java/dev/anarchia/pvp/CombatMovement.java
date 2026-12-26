package dev.anarchia.pvp;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Segue o caminho apertando as teclas em relacao a onde a mira esta, sem brigar com o combate. */
final class CombatMovement {
    private static final int NODES = 900;
    List<PathPlanner.Point> path = List.of();
    private int index, age = 10, stuckTicks;
    // nos onde travou: o proximo calculo desvia deles
    private final Set<PathPlanner.Point> blocked = new HashSet<>();
    private Vec3d checkpoint = Vec3d.ZERO;
    private PathPlanner.Point goal;
    private boolean pressing;
    String problem = "";

    void walk(MinecraftClient mc, Vec3d destination, double within, boolean pathfinding) {
        var player = mc.player;
        problem = "";
        if (player.getPos().distanceTo(destination) <= within) {
            release(mc);
            return;
        }
        var grid = grid(mc);
        var target = point(destination);
        var start = new PathPlanner.Point(player.getBlockX(), MathHelper.floor(player.getY() + 0.5), player.getBlockZ());
        if (++stuckTicks >= 30) {
            // parado tentando andar: recalcula
            if (pressing && player.getPos().squaredDistanceTo(checkpoint) < 0.25) {
                if (index < path.size()) blocked.add(path.get(index));
                if (blocked.size() > 8) blocked.clear();
                age = 100;
            }
            checkpoint = player.getPos();
            stuckTicks = 0;
        }
        boolean moved = goal == null || Math.abs(goal.x() - target.x()) + Math.abs(goal.y() - target.y())
            + Math.abs(goal.z() - target.z()) > 2;
        // recalcula no maximo 2 vezes por segundo
        if (++age >= 40 || age >= 10 && (moved || index >= path.size())) {
            goal = target;
            age = 0;
            index = 0;
            if (pathfinding) {
                path = PathPlanner.find(grid, start, target, within, NODES);
            } else {
                Vec3d step = destination.subtract(player.getPos()).multiply(1, 0, 1).normalize();
                var next = point(player.getPos().add(step));
                path = grid.standable(next.x(), start.y(), next.z())
                    ? List.of(new PathPlanner.Point(next.x(), start.y(), next.z())) : List.of();
            }
        }
        while (index < path.size() && reached(player.getPos(), path.get(index))) index++;
        if (index >= path.size()) {
            if (path.isEmpty()) problem = "sem caminho seguro";
            release(mc);
            return;
        }
        var node = path.get(index);
        // o mundo pode ter mudado desde o calculo
        if (player.isOnGround() && !grid.standable(node.x(), node.y(), node.z())) {
            path = List.of();
            release(mc);
            return;
        }
        double dx = node.x() + 0.5 - player.getX(), dz = node.z() + 0.5 - player.getZ();
        float angle = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(dz, dx)) - 90 - player.getYaw());
        boolean forward = Math.abs(angle) < 67.5f;
        mc.options.forwardKey.setPressed(forward);
        mc.options.backKey.setPressed(Math.abs(angle) > 112.5f);
        mc.options.rightKey.setPressed(angle > 22.5f && angle < 157.5f);
        mc.options.leftKey.setPressed(angle < -22.5f && angle > -157.5f);
        mc.options.jumpKey.setPressed(player.isTouchingWater() || player.isOnGround()
            && (node.y() > player.getY() + 0.6 || player.horizontalCollision));
        player.setSprinting(forward);
        pressing = true;
    }

    private static boolean reached(Vec3d pos, PathPlanner.Point p) {
        return Math.hypot(p.x() + 0.5 - pos.x, p.z() + 0.5 - pos.z) < 0.45 && Math.abs(p.y() - pos.y) < 1.2;
    }

    private static PathPlanner.Point point(Vec3d v) {
        return new PathPlanner.Point(MathHelper.floor(v.x), MathHelper.floor(v.y + 0.5), MathHelper.floor(v.z));
    }

    void release(MinecraftClient mc) {
        stuckTicks = 0;
        if (!pressing) return;
        pressing = false;
        mc.options.forwardKey.setPressed(false);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    void reset(MinecraftClient mc) {
        release(mc);
        path = List.of();
        goal = null;
        index = 0;
        age = 10;
        blocked.clear();
    }

    private PathPlanner.Grid grid(MinecraftClient mc) {
        return new PathPlanner.Grid() {
            private final BlockPos.Mutable pos = new BlockPos.Mutable();

            // altura da colisao; -1 = perigo ou chunk nao carregado
            private double top(int x, int y, int z) {
                if (mc.world.getChunkManager().getWorldChunk(x >> 4, z >> 4) == null) return -1;
                BlockState state = mc.world.getBlockState(pos.set(x, y, z));
                if (danger(state)) return -1;
                var shape = state.getCollisionShape(mc.world, pos);
                return shape.isEmpty() ? 0 : shape.getMax(Direction.Axis.Y);
            }

            @Override public boolean free(int x, int y, int z) {
                double top = top(x, y, z);
                return top >= 0 && top <= 0.5;
            }

            @Override public boolean standable(int x, int y, int z) {
                if (blocked.contains(new PathPlanner.Point(x, y, z)) || !free(x, y, z) || top(x, y + 1, z) != 0) return false;
                if (top(x, y, z) > 0) return true;
                double below = top(x, y - 1, z);
                return below > 0.5 && below <= 1;
            }
        };
    }

    private static boolean danger(BlockState state) {
        return !state.getFluidState().isEmpty() || state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE)
            || state.isOf(Blocks.MAGMA_BLOCK) || state.isOf(Blocks.CACTUS) || state.isOf(Blocks.CAMPFIRE)
            || state.isOf(Blocks.SOUL_CAMPFIRE) || state.isOf(Blocks.SWEET_BERRY_BUSH)
            || state.isOf(Blocks.POWDER_SNOW) || state.isOf(Blocks.COBWEB) || state.isOf(Blocks.WITHER_ROSE);
    }
}
