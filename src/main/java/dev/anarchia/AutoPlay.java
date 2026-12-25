package dev.anarchia;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.explosion.Explosion;
import java.util.Arrays;

/** PvP com cristal automatico. Agachar desliga. */
public class AutoPlay extends Module {
    private static final double REACH = 4.5;
    private int wait;
    private boolean moving;

    AutoPlay() {
        super("AutoPlay", Category.COMBAT);
        option("Busca", 24, 8, 64, 8);
        option("Delay", 3, 1, 10, 1);
        option("MinVida", 8, 2, 20, 2);
        textName = "Amigos";
    }

    @Override public void tick(MinecraftClient mc) {
        var player = mc.player;
        if (mc.currentScreen != null || player.isDead()) {
            release(mc);
            return;
        }
        if (mc.options.sneakKey.isPressed()) {
            toggle();
            return;
        }
        // totem sempre na mao; outros modulos de andar atrapalham
        Modules.TOTEM.setEnabled(true);
        Modules.TOTEM.set(Modules.TOTEM.settings.get(0), 36);
        Modules.MINER.setEnabled(false);
        Modules.FINDER.stopWalking(mc);
        for (Module m : Modules.ALL) {
            if (m.name.equals("AutoWalk")) m.setEnabled(false);
        }

        PlayerEntity enemy = enemy(mc);
        if (enemy == null) {
            release(mc);
            return;
        }
        chase(mc, enemy);
        if (++wait < val(1) || player.isUsingItem()) return;
        wait = 0;
        boolean safe = player.getHealth() + player.getAbsorptionAmount() >= val(2);
        if (safe && (breakCrystal(mc, enemy) || placeCrystal(mc, enemy) || placeObsidian(mc, enemy))) return;
        // sem jogada de cristal: bate com o que estiver na mao
        if (player.distanceTo(enemy) <= 3 && player.getAttackCooldownProgress(0) >= 1) {
            look(mc, enemy.getEyePos());
            mc.interactionManager.attackEntity(player, enemy);
            player.swingHand(Hand.MAIN_HAND);
        }
    }

    private PlayerEntity enemy(MinecraftClient mc) {
        var friends = Arrays.asList(text.toLowerCase().split("[, ]+"));
        PlayerEntity best = null;
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (other == mc.player || !other.isAlive() || other.isCreative() || other.isSpectator()) continue;
            if (friends.contains(other.getGameProfile().getName().toLowerCase())) continue;
            if (mc.player.distanceTo(other) > val(0)) continue;
            if (best == null || mc.player.distanceTo(other) < mc.player.distanceTo(best)) best = other;
        }
        return best;
    }

    private void chase(MinecraftClient mc, PlayerEntity enemy) {
        var player = mc.player;
        look(mc, enemy.getEyePos());
        double dx = enemy.getX() - player.getX(), dz = enemy.getZ() - player.getZ();
        double flat = Math.hypot(dx, dz);
        boolean go = flat > 3 && safeGround(mc, BlockPos.ofFloored(
            player.getX() + dx / flat, player.getY() + 0.5, player.getZ() + dz / flat));
        if (!go) {
            release(mc);
            return;
        }
        mc.options.forwardKey.setPressed(true);
        mc.options.jumpKey.setPressed(player.horizontalCollision);
        player.setSprinting(true);
        moving = true;
    }

    // nao anda para lava, fogo ou queda maior que 3 blocos
    private boolean safeGround(MinecraftClient mc, BlockPos pos) {
        for (int down = 0; down <= 4; down++) {
            BlockPos check = pos.down(down);
            var state = mc.world.getBlockState(check);
            if (state.getFluidState().isIn(FluidTags.LAVA) || state.isOf(Blocks.FIRE)) return false;
            if (!state.getCollisionShape(mc.world, check).isEmpty()) return true;
        }
        return false;
    }

    // dano bruto aproximado da explosao de um cristal (sem contar armadura)
    private static float damage(Vec3d source, PlayerEntity victim) {
        double distance = Math.sqrt(victim.squaredDistanceTo(source)) / 12;
        if (distance > 1) return 0;
        double impact = (1 - distance) * Explosion.getExposure(source, victim);
        return (float) ((impact * impact + impact) / 2 * 84 + 1);
    }

    // vale a pena: machuca o inimigo e mais a ele que a voce
    private static float score(MinecraftClient mc, Vec3d source, PlayerEntity enemy) {
        float dealt = damage(source, enemy);
        return dealt >= 15 && dealt >= damage(source, mc.player) ? dealt : 0;
    }

    private boolean breakCrystal(MinecraftClient mc, PlayerEntity enemy) {
        Box box = mc.player.getBoundingBox().expand(REACH);
        for (EndCrystalEntity crystal : mc.world.getEntitiesByClass(EndCrystalEntity.class, box, e -> e.isAlive())) {
            if (mc.player.getEyePos().distanceTo(crystal.getPos()) > REACH || score(mc, crystal.getPos(), enemy) == 0) continue;
            look(mc, crystal.getPos().add(0, 0.5, 0));
            mc.interactionManager.attackEntity(mc.player, crystal);
            mc.player.swingHand(Hand.MAIN_HAND);
            return true;
        }
        return false;
    }

    private boolean placeCrystal(MinecraftClient mc, PlayerEntity enemy) {
        int slot = slot(mc, Items.END_CRYSTAL);
        if (slot < 0) return false;
        BlockPos best = null;
        float bestScore = 0;
        BlockPos center = mc.player.getBlockPos();
        for (BlockPos pos : BlockPos.iterate(center.add(-4, -3, -4), center.add(4, 2, 4))) {
            var state = mc.world.getBlockState(pos);
            if (!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)) continue;
            if (!mc.world.isAir(pos.up()) || !inReach(mc, pos)) continue;
            BlockPos up = pos.up();
            if (!mc.world.getOtherEntities(null, new Box(up.getX(), up.getY(), up.getZ(),
                    up.getX() + 1, up.getY() + 2, up.getZ() + 1)).isEmpty()) continue;
            float score = score(mc, Vec3d.ofBottomCenter(up), enemy);
            if (score > bestScore) {
                bestScore = score;
                best = pos.toImmutable();
            }
        }
        if (best == null) return false;
        use(mc, slot, best, Direction.UP);
        return true;
    }

    // cria uma base de obsidiana ao lado dos pes do inimigo, encostada em um bloco solido
    private boolean placeObsidian(MinecraftClient mc, PlayerEntity enemy) {
        int slot = slot(mc, Items.OBSIDIAN);
        if (slot < 0 || slot(mc, Items.END_CRYSTAL) < 0) return false;
        for (Direction side : Direction.Type.HORIZONTAL) {
            BlockPos pos = enemy.getBlockPos().offset(side).down();
            if (!mc.world.getBlockState(pos).isReplaceable() || !mc.world.isAir(pos.up()) || !inReach(mc, pos)) continue;
            if (!mc.world.getOtherEntities(null, new Box(pos)).isEmpty()) continue;
            if (score(mc, Vec3d.ofBottomCenter(pos.up()), enemy) == 0) continue;
            for (Direction face : Direction.values()) {
                BlockPos support = pos.offset(face);
                if (mc.world.getBlockState(support).isReplaceable()) continue;
                use(mc, slot, support, face.getOpposite());
                return true;
            }
        }
        return false;
    }

    private boolean inReach(MinecraftClient mc, BlockPos pos) {
        return mc.player.getEyePos().distanceTo(Vec3d.ofCenter(pos)) <= REACH;
    }

    private void use(MinecraftClient mc, int slot, BlockPos block, Direction face) {
        mc.player.getInventory().selectedSlot = slot;
        Vec3d point = Vec3d.ofCenter(block).add(Vec3d.of(face.getVector()).multiply(0.5));
        look(mc, point);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(point, face, block, false));
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private int slot(MinecraftClient mc, Item item) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) return i;
        }
        return -1;
    }

    private void look(MinecraftClient mc, Vec3d point) {
        Vec3d d = point.subtract(mc.player.getEyePos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }

    private void release(MinecraftClient mc) {
        if (!moving) return;
        moving = false;
        mc.options.forwardKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    @Override public void onDisable(MinecraftClient mc) {
        release(mc);
    }
}
