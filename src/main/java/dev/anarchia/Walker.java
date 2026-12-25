package dev.anarchia;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;

/** Anda em linha reta ate perto do destino. Nao desvia: para antes de obstaculo, liquido ou queda. */
final class Walker {
    private static final int ARRIVE = 8;
    private BlockPos goal;
    private int ticks;
    private double checkpoint;

    void start(MinecraftClient mc, BlockPos target) {
        // modulos que mexem na tecla de andar ou na mira atrapalham a caminhada
        for (Module m : Modules.ALL) {
            if (m == Modules.MINER || m.name.equals("AutoWalk")) m.setEnabled(false);
        }
        goal = target;
        ticks = 0;
        checkpoint = Double.MAX_VALUE;
    }

    boolean active() {
        return goal != null;
    }

    void stop(MinecraftClient mc) {
        if (goal == null) return;
        goal = null;
        release(mc);
    }

    private void stop(MinecraftClient mc, String reason) {
        stop(mc);
        mc.player.sendMessage(Text.literal("[BaseFinder] parou: " + reason), false);
    }

    private static void release(MinecraftClient mc) {
        mc.options.forwardKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    void tick(MinecraftClient mc) {
        if (goal == null) return;
        var player = mc.player;
        if (mc.currentScreen != null) {
            release(mc);
            return;
        }
        if (player.isDead() || player.hurtTime > 0) {
            stop(mc, "voce levou dano");
            return;
        }
        if (mc.options.backKey.isPressed() || mc.options.sneakKey.isPressed()) {
            stop(mc, "cancelado");
            return;
        }
        double dx = goal.getX() + 0.5 - player.getX(), dz = goal.getZ() + 0.5 - player.getZ();
        double distance = Math.hypot(dx, dz);
        if (distance <= ARRIVE) {
            stop(mc, "chegou perto da base");
            return;
        }
        if (++ticks % 60 == 0) {
            if (distance > checkpoint - 2) {
                stop(mc, "preso no caminho");
                return;
            }
            checkpoint = distance;
        }
        player.setYaw((float) Math.toDegrees(Math.atan2(dz, dx)) - 90);
        player.setSprinting(false);
        // no ar mantem o que ja foi conferido no chao
        if (!player.isOnGround() && !player.isTouchingWater()) {
            mc.options.forwardKey.setPressed(true);
            return;
        }
        dx /= distance;
        dz /= distance;
        boolean jump = false;
        // confere a frente nas duas bordas e no meio do corpo
        for (double side = -0.3; side <= 0.31; side += 0.3) {
            int h = MathHelper.floor(player.getY() + 0.5);
            for (double d = 0.4; d <= 1.61; d += 0.4) {
                BlockPos feet = new BlockPos(MathHelper.floor(player.getX() + dx * d - dz * side), h,
                    MathHelper.floor(player.getZ() + dz * d + dx * side));
                if (mc.world.getChunkManager().getWorldChunk(feet.getX() >> 4, feet.getZ() >> 4) == null) {
                    stop(mc, "chunk nao carregado");
                    return;
                }
                if (danger(mc, feet) || danger(mc, feet.up())) {
                    stop(mc, "perigo ou liquido a frente");
                    return;
                }
                double top = top(mc, feet);
                if (top > 0.5) {
                    if (top > 1 || top(mc, feet.up()) > 0 || top(mc, feet.up(2)) > 0) {
                        stop(mc, "obstaculo a frente");
                        return;
                    }
                    h++;
                    if (d <= 1.21) jump = true;
                    continue;
                }
                if (top(mc, feet.up()) > 0) {
                    stop(mc, "obstaculo a frente");
                    return;
                }
                if (top > 0) continue;
                int drop = 0;
                while (top(mc, feet.down(drop + 1)) == 0) {
                    if (danger(mc, feet.down(drop + 1))) {
                        stop(mc, "perigo ou liquido abaixo");
                        return;
                    }
                    if (++drop > 2) {
                        stop(mc, "queda a frente");
                        return;
                    }
                }
                if (danger(mc, feet.down(drop + 1))) {
                    stop(mc, "chao perigoso a frente");
                    return;
                }
                h -= drop;
            }
        }
        mc.options.forwardKey.setPressed(true);
        mc.options.jumpKey.setPressed(jump);
    }

    // altura da colisao do bloco (0 = da para atravessar)
    private static double top(MinecraftClient mc, BlockPos pos) {
        VoxelShape shape = mc.world.getBlockState(pos).getCollisionShape(mc.world, pos);
        return shape.isEmpty() ? 0 : shape.getMax(Direction.Axis.Y);
    }

    private static boolean danger(MinecraftClient mc, BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        return !state.getFluidState().isEmpty() || state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE)
            || state.isOf(Blocks.MAGMA_BLOCK) || state.isOf(Blocks.CACTUS) || state.isOf(Blocks.CAMPFIRE)
            || state.isOf(Blocks.SOUL_CAMPFIRE) || state.isOf(Blocks.SWEET_BERRY_BUSH)
            || state.isOf(Blocks.POWDER_SNOW) || state.isOf(Blocks.COBWEB) || state.isOf(Blocks.WITHER_ROSE)
            || state.isOf(Blocks.POINTED_DRIPSTONE);
    }
}
