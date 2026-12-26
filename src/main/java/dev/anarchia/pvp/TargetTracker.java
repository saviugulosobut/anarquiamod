package dev.anarchia.pvp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.item.SwordItem;
import net.minecraft.util.math.Vec3d;
import java.util.Arrays;
import java.util.UUID;

/** Escolhe e acompanha o alvo. Guarda so o que o cliente realmente enxerga. */
final class TargetTracker {
    UUID uuid;
    String name = "";
    PlayerEntity entity; // nulo quando fora da area carregada
    Vec3d lastPos, velocity = Vec3d.ZERO;
    int unseen;
    private boolean marked;

    void mark(PlayerEntity player) {
        set(player);
        marked = true;
    }

    private void set(PlayerEntity player) {
        uuid = player.getUuid();
        name = player.getGameProfile().getName();
        entity = player;
        lastPos = player.getPos();
        velocity = Vec3d.ZERO;
        unseen = 0;
    }

    void clear() {
        uuid = null;
        entity = null;
        lastPos = null;
        marked = false;
        name = "";
    }

    static boolean friend(PlayerEntity other, String friends) {
        return Arrays.asList(friends.toLowerCase().split("[, ]+"))
            .contains(other.getGameProfile().getName().toLowerCase());
    }

    void update(MinecraftClient mc, PvpSettings s) {
        if (uuid != null && !marked && (unseen > 100 || entity != null && !valid(mc, entity, s))) clear();
        if (s.automatic() && !marked) {
            PlayerEntity best = best(mc, s);
            // so troca se o novo for claramente melhor
            if (best != null && (uuid == null || entity == null && unseen > 100 || entity != null
                    && !best.getUuid().equals(uuid) && priority(mc, best, s) + 4 < priority(mc, entity, s))) set(best);
        }
        if (uuid == null) return;
        PlayerEntity now = mc.world.getPlayerByUuid(uuid);
        entity = now != null && !friend(now, s.friends()) ? now : null;
        if (entity == null) {
            unseen++;
            return;
        }
        Vec3d moved = entity.getPos().subtract(lastPos);
        // salto grande = teleporte: nao vale como velocidade
        velocity = unseen > 0 || moved.lengthSquared() > 64 ? Vec3d.ZERO : velocity.multiply(0.6).add(moved.multiply(0.4));
        lastPos = entity.getPos();
        unseen = 0;
    }

    /** saiu da lista de jogadores do servidor */
    boolean disconnected(MinecraftClient mc) {
        return uuid != null && mc.player.networkHandler.getPlayerListEntry(uuid) == null;
    }

    private static boolean valid(MinecraftClient mc, PlayerEntity other, PvpSettings s) {
        return other != mc.player && other.isAlive() && !other.isRemoved() && !other.isCreative()
            && !other.isSpectator() && !friend(other, s.friends()) && mc.player.distanceTo(other) <= s.range();
    }

    private static PlayerEntity best(MinecraftClient mc, PvpSettings s) {
        PlayerEntity best = null;
        double score = Double.MAX_VALUE;
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (!valid(mc, other, s)) continue;
            double value = priority(mc, other, s);
            if (value < score) {
                best = other;
                score = value;
            }
        }
        return best;
    }

    // menor = mais prioritario
    private static double priority(MinecraftClient mc, PlayerEntity other, PvpSettings s) {
        double distance = mc.player.distanceTo(other);
        if (s.priority() == 1) return (other.getHealth() + other.getAbsorptionAmount()) * 2 + distance * 0.1;
        if (s.priority() == 2) {
            var held = other.getMainHandStack();
            boolean armed = held.getItem() instanceof SwordItem || held.isOf(Items.END_CRYSTAL)
                || held.isOf(Items.RESPAWN_ANCHOR) || held.isOf(Items.MACE);
            boolean looking = other.getRotationVec(1).dotProduct(
                mc.player.getEyePos().subtract(other.getEyePos()).normalize()) > 0.8;
            return distance - (armed ? 8 : 0) - (looking ? 6 : 0);
        }
        return distance;
    }
}
