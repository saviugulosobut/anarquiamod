package dev.anarchia.pvp;

import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** Anchor so explode onde nao funciona como ponto de renascimento (fora do Nether). */
final class AnchorCombat {
    static boolean usable(MinecraftClient mc) {
        return !mc.world.getDimension().respawnAnchorWorks();
    }

    private static float score(MinecraftClient mc, BlockPos pos, PlayerEntity enemy, PvpSettings s) {
        return ExplosionAnalyzer.score(mc, Vec3d.ofCenter(pos), Damage.ANCHOR_POWER, pos, enemy, s);
    }

    static boolean act(MinecraftClient mc, PlayerEntity enemy, PvpSettings s) {
        if (!usable(mc) || mc.player.isSneaking() || mc.player.getOffHandStack().isOf(Items.GLOWSTONE)) return false;
        int glowstone = CombatInventory.slot(mc, Items.GLOWSTONE);
        int anchor = CombatInventory.slot(mc, Items.RESPAWN_ANCHOR);
        BlockPos center = enemy.getBlockPos();
        for (BlockPos pos : BlockPos.iterate(center.add(-2, -1, -2), center.add(2, 2, 2))) {
            var state = mc.world.getBlockState(pos);
            if (!state.isOf(Blocks.RESPAWN_ANCHOR) || !Actions.inBlockReach(mc, pos)
                    || score(mc, pos, enemy, s) == 0) continue;
            if (state.get(RespawnAnchorBlock.CHARGES) > 0) {
                // detona com qualquer item que nao seja glowstone
                int other = CombatInventory.sword(mc) >= 0 ? CombatInventory.sword(mc) : anchor;
                if (other < 0) return false;
                Actions.use(mc, other, pos.toImmutable(), Direction.UP);
                return true;
            }
            if (glowstone < 0) return false;
            Actions.use(mc, glowstone, pos.toImmutable(), Direction.UP);
            return true;
        }
        if (anchor < 0 || glowstone < 0) return false;
        BlockPos best = null;
        float bestScore = 0;
        for (BlockPos pos : BlockPos.iterate(center.add(-1, -1, -1), center.add(1, 2, 1))) {
            if (!mc.world.getBlockState(pos).isReplaceable() || !Actions.inBlockReach(mc, pos)) continue;
            float score = score(mc, pos, enemy, s);
            if (score > bestScore) {
                bestScore = score;
                best = pos.toImmutable();
            }
        }
        return best != null && Actions.place(mc, anchor, best);
    }
}
