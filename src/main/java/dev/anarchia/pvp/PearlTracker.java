package dev.anarchia.pvp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import java.util.UUID;

/** Segue a perola do alvo e estima onde ela cai. */
final class PearlTracker {
    Vec3d landing;
    boolean flying;
    private int age;

    void update(MinecraftClient mc, UUID owner) {
        flying = false;
        for (EnderPearlEntity pearl : mc.world.getEntitiesByClass(EnderPearlEntity.class,
                mc.player.getBoundingBox().expand(96), EnderPearlEntity::isAlive)) {
            if (pearl.getOwner() == null || !pearl.getOwner().getUuid().equals(owner)) continue;
            flying = true;
            age = 0;
            landing = predict(mc, pearl);
            return;
        }
        // o palpite vale por 10 segundos depois que a perola some
        if (++age > 200) landing = null;
    }

    private static Vec3d predict(MinecraftClient mc, EnderPearlEntity pearl) {
        Vec3d pos = pearl.getPos(), v = pearl.getVelocity();
        for (int i = 0; i < 80; i++) {
            Vec3d next = pos.add(v);
            var hit = mc.world.raycast(new RaycastContext(pos, next, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, pearl));
            if (hit.getType() != HitResult.Type.MISS) return hit.getPos();
            pos = next;
            v = v.multiply(0.99).add(0, -0.03, 0);
        }
        return pos;
    }

    void clear() {
        landing = null;
        flying = false;
    }
}
