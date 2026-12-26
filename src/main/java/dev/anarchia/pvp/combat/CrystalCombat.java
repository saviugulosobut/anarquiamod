package dev.anarchia.pvp.combat;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.explosion.Explosion;

/** Uma acao por chamada: quebrar cristal, colocar cristal ou colocar obsidiana. */
public final class CrystalCombat {
    private final MinecraftClient mc;
    private final PlayerEntity enemy;
    private final float minDamage, maxSelf;

    public CrystalCombat(MinecraftClient mc, PlayerEntity enemy, float minDamage, float maxSelf) {
        this.mc = mc;
        this.enemy = enemy;
        this.minDamage = minDamage;
        this.maxSelf = maxSelf;
    }

    public boolean act() {
        return breakCrystal() || placeCrystal() || placeObsidian();
    }

    private float damage(Vec3d source, PlayerEntity victim) {
        float raw = DamageCalculator.crystalRaw(Math.sqrt(victim.squaredDistanceTo(source)),
            Explosion.getExposure(source, victim));
        if (raw == 0) return 0;
        int protection = 0;
        for (ItemStack stack : victim.getArmorItems()) {
            for (var entry : stack.getEnchantments().getEnchantmentEntries()) {
                if (entry.getKey().matchesKey(Enchantments.PROTECTION)) protection += entry.getIntValue();
                if (entry.getKey().matchesKey(Enchantments.BLAST_PROTECTION)) protection += entry.getIntValue() * 2;
            }
        }
        // efeitos de outros jogadores podem nao chegar ao cliente
        var effect = victim.getStatusEffect(StatusEffects.RESISTANCE);
        return DamageCalculator.mitigate(DamageCalculator.byDifficulty(raw, mc.world.getDifficulty().getId()),
            victim.getArmor(), victim.getAttributeValue(EntityAttributes.GENERIC_ARMOR_TOUGHNESS),
            effect == null ? 0 : effect.getAmplifier() + 1, protection);
    }

    // dano no inimigo, ou 0 se nao vale a pena ou e perigoso para voce
    private float score(Vec3d source) {
        float dealt = damage(source, enemy);
        boolean lethal = dealt >= enemy.getHealth() + enemy.getAbsorptionAmount();
        if (dealt < minDamage && !lethal) return 0;
        float self = damage(source, mc.player);
        float health = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        return self <= maxSelf && self < health - 2 && (lethal || dealt >= self) ? dealt : 0;
    }

    private boolean within(Box box, double range) {
        return box.squaredMagnitude(mc.player.getEyePos()) <= range * range;
    }

    private boolean visible(Vec3d point, BlockPos block) {
        var hit = mc.world.raycast(new RaycastContext(mc.player.getEyePos(), point,
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(block);
    }

    private boolean breakCrystal() {
        double range = mc.player.getEntityInteractionRange();
        EndCrystalEntity best = null;
        float bestScore = 0;
        for (EndCrystalEntity crystal : mc.world.getEntitiesByClass(EndCrystalEntity.class,
                mc.player.getBoundingBox().expand(range + 2), e -> e.isAlive())) {
            if (!within(crystal.getBoundingBox(), range) || !mc.player.canSee(crystal)) continue;
            float score = score(crystal.getPos());
            if (score > bestScore) {
                best = crystal;
                bestScore = score;
            }
        }
        if (best == null) return false;
        look(best.getPos().add(0, 0.5, 0));
        mc.interactionManager.attackEntity(mc.player, best);
        mc.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    private boolean placeCrystal() {
        int slot = slot(Items.END_CRYSTAL);
        if (slot < 0) return false;
        BlockPos best = null;
        float bestScore = 0;
        BlockPos center = mc.player.getBlockPos();
        for (BlockPos pos : BlockPos.iterate(center.add(-5, -3, -5), center.add(5, 3, 5))) {
            var state = mc.world.getBlockState(pos);
            if (!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)) continue;
            BlockPos up = pos.up();
            if (!mc.world.isAir(up) || !within(new Box(pos), mc.player.getBlockInteractionRange())) continue;
            // so coloca se depois der para alcancar o cristal e quebrar
            if (!within(new Box(up.getX() - 0.5, up.getY(), up.getZ() - 0.5,
                    up.getX() + 1.5, up.getY() + 2, up.getZ() + 1.5), mc.player.getEntityInteractionRange())) continue;
            if (!mc.world.getOtherEntities(null, new Box(up.getX(), up.getY(), up.getZ(),
                    up.getX() + 1, up.getY() + 2, up.getZ() + 1)).isEmpty()) continue;
            if (!visible(Vec3d.ofCenter(pos).add(0, 0.5, 0), pos)) continue;
            float score = score(Vec3d.ofBottomCenter(up));
            if (score > bestScore) {
                bestScore = score;
                best = pos.toImmutable();
            }
        }
        if (best == null) return false;
        use(slot, best, Direction.UP);
        return true;
    }

    // base de obsidiana ao lado dos pes do inimigo, encostada em um bloco solido
    private boolean placeObsidian() {
        int slot = slot(Items.OBSIDIAN);
        if (slot < 0 || slot(Items.END_CRYSTAL) < 0) return false;
        for (Direction side : Direction.Type.HORIZONTAL) {
            BlockPos pos = enemy.getBlockPos().offset(side).down();
            if (!mc.world.getBlockState(pos).isReplaceable() || !mc.world.isAir(pos.up())) continue;
            if (!within(new Box(pos), mc.player.getBlockInteractionRange())) continue;
            if (!mc.world.getOtherEntities(null, new Box(pos)).isEmpty()) continue;
            if (score(Vec3d.ofBottomCenter(pos.up())) == 0) continue;
            for (Direction face : Direction.values()) {
                BlockPos support = pos.offset(face);
                if (mc.world.getBlockState(support).isReplaceable()) continue;
                Vec3d point = Vec3d.ofCenter(support).add(Vec3d.of(face.getOpposite().getVector()).multiply(0.5));
                if (!visible(point, support)) continue;
                use(slot, support, face.getOpposite());
                return true;
            }
        }
        return false;
    }

    private void use(int slot, BlockPos block, Direction face) {
        mc.player.getInventory().selectedSlot = slot;
        Vec3d point = Vec3d.ofCenter(block).add(Vec3d.of(face.getVector()).multiply(0.5));
        look(point);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(point, face, block, false));
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private int slot(Item item) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) return i;
        }
        return -1;
    }

    private void look(Vec3d point) {
        Vec3d d = point.subtract(mc.player.getEyePos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }
}
