package dev.anarchia.pvp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

final class ExplosionAnalyzer {
    /**
     * Valor de uma explosao em source (0 = nao usar). ignore = o proprio anchor, que some antes de explodir.
     * A resistencia do inimigo o servidor nao envia: conta como zero.
     */
    static float score(MinecraftClient mc, Vec3d source, float power, BlockPos ignore, PlayerEntity enemy, PvpSettings s) {
        float dealt = estimate(mc, source, power, ignore, enemy);
        if (dealt < s.minDamage()) return 0;
        float health = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        return Damage.score(dealt, estimate(mc, source, power, ignore, mc.player), s.minDamage(), s.maxSelfDamage(), health);
    }

    private static float estimate(MinecraftClient mc, Vec3d source, float power, BlockPos ignore, PlayerEntity victim) {
        double distance = Math.sqrt(victim.squaredDistanceTo(source));
        if (distance > power * 2) return 0;
        float damage = Damage.scale(Damage.raw(distance, exposure(mc, source, victim, ignore), power),
            mc.world.getDifficulty().getId());
        int epf = 0;
        for (ItemStack piece : victim.getArmorItems()) {
            for (var entry : piece.getEnchantments().getEnchantmentEntries()) {
                if (entry.getKey().matchesKey(Enchantments.PROTECTION)) epf += entry.getIntValue();
                if (entry.getKey().matchesKey(Enchantments.BLAST_PROTECTION)) epf += 2 * entry.getIntValue();
            }
        }
        var resistance = victim == mc.player ? victim.getStatusEffect(StatusEffects.RESISTANCE) : null;
        return Damage.mitigate(damage, victim.getArmor(),
            (float) victim.getAttributeValue(EntityAttributes.GENERIC_ARMOR_TOUGHNESS),
            resistance == null ? 0 : resistance.getAmplifier() + 1, epf);
    }

    // mesma amostragem do jogo: fracao dos pontos do corpo com linha livre ate a explosao
    private static double exposure(MinecraftClient mc, Vec3d source, PlayerEntity victim, BlockPos ignore) {
        Box box = victim.getBoundingBox();
        double sx = 1 / ((box.maxX - box.minX) * 2 + 1), sy = 1 / ((box.maxY - box.minY) * 2 + 1),
            sz = 1 / ((box.maxZ - box.minZ) * 2 + 1);
        double ox = (1 - Math.floor(1 / sx) * sx) / 2, oz = (1 - Math.floor(1 / sz) * sz) / 2;
        int clear = 0, total = 0;
        for (double x = 0; x <= 1; x += sx) {
            for (double y = 0; y <= 1; y += sy) {
                for (double z = 0; z <= 1; z += sz) {
                    Vec3d point = new Vec3d(MathHelper.lerp(x, box.minX, box.maxX) + ox,
                        MathHelper.lerp(y, box.minY, box.maxY), MathHelper.lerp(z, box.minZ, box.maxZ) + oz);
                    var hit = mc.world.raycast(new RaycastContext(point, source, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, victim));
                    if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(ignore)) clear++;
                    total++;
                }
            }
        }
        return total == 0 ? 0 : (double) clear / total;
    }
}
