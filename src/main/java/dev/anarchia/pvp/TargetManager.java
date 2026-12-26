package dev.anarchia.pvp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.item.SwordItem;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Liga o mundo do Minecraft ao TargetSelector. */
public final class TargetManager {
    public enum Status { FOUND, NONE, OUT_OF_VIEW, OFFLINE, DEAD }

    public record Result(Status status, PlayerEntity player) {}

    private UUID marked, current;

    public UUID marked() {
        return marked;
    }

    public void mark(UUID id) {
        marked = id;
        current = id;
    }

    public void clear() {
        marked = null;
        current = null;
    }

    public Result resolve(MinecraftClient mc, boolean automatic, double range, int mode, String friends) {
        if (marked != null) {
            PlayerEntity enemy = mc.world.getPlayerByUuid(marked);
            if (enemy == null) {
                boolean online = mc.getNetworkHandler() != null && mc.getNetworkHandler().getPlayerListEntry(marked) != null;
                return new Result(online ? Status.OUT_OF_VIEW : Status.OFFLINE, null);
            }
            if (enemy.isDead()) return new Result(Status.DEAD, null);
            if (TargetSelector.isFriend(enemy.getGameProfile().getName(), friends)) return new Result(Status.NONE, null);
            return new Result(Status.FOUND, enemy);
        }
        if (!automatic) return new Result(Status.NONE, null);
        List<TargetSelector.Candidate> candidates = new ArrayList<>();
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (other == mc.player || !other.isAlive() || other.isCreative() || other.isSpectator()) continue;
            var held = other.getMainHandStack();
            boolean armed = held.getItem() instanceof SwordItem || held.isOf(Items.END_CRYSTAL)
                || held.isOf(Items.RESPAWN_ANCHOR) || held.isOf(Items.MACE);
            boolean looking = other.getRotationVec(1).dotProduct(
                mc.player.getEyePos().subtract(other.getEyePos()).normalize()) > 0.8;
            candidates.add(new TargetSelector.Candidate(other.getUuid(), other.getGameProfile().getName(),
                mc.player.distanceTo(other), other.getHealth() + other.getAbsorptionAmount(), armed, looking));
        }
        current = TargetSelector.select(candidates, current, mode, range, friends);
        PlayerEntity enemy = current == null ? null : mc.world.getPlayerByUuid(current);
        return new Result(enemy == null ? Status.NONE : Status.FOUND, enemy);
    }
}
