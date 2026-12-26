package dev.anarchia.pvp;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

final class CrystalCombat {
    /** quebrar, colocar cristal ou preparar base; no maximo uma acao */
    static boolean act(MinecraftClient mc, PlayerEntity enemy, PvpSettings s) {
        return breakCrystal(mc, enemy, s) || placeCrystal(mc, enemy, s) || placeBase(mc, enemy, s);
    }

    private static float score(MinecraftClient mc, Vec3d source, PlayerEntity enemy, PvpSettings s) {
        return ExplosionAnalyzer.score(mc, source, Damage.CRYSTAL_POWER, null, enemy, s);
    }

    private static boolean breakCrystal(MinecraftClient mc, PlayerEntity enemy, PvpSettings s) {
        for (EndCrystalEntity crystal : mc.world.getEntitiesByClass(EndCrystalEntity.class,
                mc.player.getBoundingBox().expand(6), EndCrystalEntity::isAlive)) {
            if (!Actions.inEntityReach(mc, crystal) || score(mc, crystal.getPos(), enemy, s) == 0) continue;
            Actions.attack(mc, crystal);
            return true;
        }
        return false;
    }

    private static boolean placeCrystal(MinecraftClient mc, PlayerEntity enemy, PvpSettings s) {
        int slot = CombatInventory.slot(mc, Items.END_CRYSTAL);
        if (slot < 0) return false;
        BlockPos best = null;
        float bestScore = 0;
        BlockPos center = mc.player.getBlockPos();
        for (BlockPos pos : BlockPos.iterate(center.add(-4, -3, -4), center.add(4, 3, 4))) {
            var state = mc.world.getBlockState(pos);
            if (!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)) continue;
            BlockPos up = pos.up();
            if (!mc.world.isAir(up) || !Actions.inBlockReach(mc, pos)
                    || enemy.squaredDistanceTo(Vec3d.ofBottomCenter(up)) > 36) continue;
            if (!mc.world.getOtherEntities(null, new Box(up.getX(), up.getY(), up.getZ(),
                    up.getX() + 1, up.getY() + 2, up.getZ() + 1)).isEmpty()) continue;
            float score = score(mc, Vec3d.ofBottomCenter(up), enemy, s);
            if (score > bestScore) {
                bestScore = score;
                best = pos.toImmutable();
            }
        }
        if (best == null) return false;
        Actions.use(mc, slot, best, Direction.UP);
        return true;
    }

    private static boolean placeBase(MinecraftClient mc, PlayerEntity enemy, PvpSettings s) {
        int slot = CombatInventory.slot(mc, Items.OBSIDIAN);
        if (slot < 0 || CombatInventory.slot(mc, Items.END_CRYSTAL) < 0) return false;
        for (Direction side : Direction.Type.HORIZONTAL) {
            BlockPos pos = enemy.getBlockPos().offset(side).down();
            if (!mc.world.isAir(pos.up()) || score(mc, Vec3d.ofBottomCenter(pos.up()), enemy, s) == 0) continue;
            if (Actions.place(mc, slot, pos)) return true;
        }
        return false;
    }
}
