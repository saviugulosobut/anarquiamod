package dev.anarchia.pvp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;
import java.util.List;
import java.util.UUID;

/** Unico dono do combate: atualiza alvo, decide o estado, faz no maximo uma acao e anda. */
public final class AutonomousPvPEngine {
    private final TargetTracker target = new TargetTracker();
    private final PearlTracker pearl = new PearlTracker();
    private final CombatMovement movement = new CombatMovement();
    private CombatState state = CombatState.IDLE;
    private int wait;

    public UUID targetId() { return target.uuid; }

    public void mark(PlayerEntity player) {
        pearl.clear();
        target.mark(player);
    }

    public static boolean isFriend(PlayerEntity player, String friends) {
        return TargetTracker.friend(player, friends);
    }

    public CombatState state() { return state; }

    /** busy = outro modulo esta usando a mao (comendo): nao troca de slot */
    public void tick(MinecraftClient mc, PvpSettings s, boolean busy) {
        var player = mc.player;
        target.update(mc, s);
        if (target.uuid == null) {
            state = CombatState.ACQUIRING_TARGET;
            movement.reset(mc);
            return;
        }
        if (s.pearls()) pearl.update(mc, target.uuid);
        else pearl.clear();
        PlayerEntity enemy = target.entity;
        float health = player.getHealth() + player.getAbsorptionAmount();
        boolean canCrystal = CombatInventory.slot(mc, Items.END_CRYSTAL) >= 0;
        boolean canAnchor = AnchorCombat.usable(mc) && CombatInventory.slot(mc, Items.RESPAWN_ANCHOR) >= 0
            && CombatInventory.slot(mc, Items.GLOWSTONE) >= 0;
        state = Decision.next(state, new Decision.Situation(enemy != null,
            enemy != null && !enemy.isAlive() || target.disconnected(mc), pearl.flying,
            enemy == null ? 0 : player.distanceTo(enemy), health, s.retreatBelow(),
            busy || player.isUsingItem(), s.mode(), canCrystal, canAnchor));
        if (state == CombatState.FINISHED) {
            movement.reset(mc);
            return;
        }

        // acao primeiro (mexe na mira), movimento depois (usa a mira final)
        if (wait > 0) wait--;
        if (enemy != null && wait == 0) wait = act(mc, enemy, s, health) ? s.delay() : 2;

        switch (state) {
            case RETREATING -> {
                if (enemy == null) movement.release(mc);
                else {
                    Vec3d away = player.getPos().subtract(enemy.getPos()).multiply(1, 0, 1).normalize();
                    movement.walk(mc, player.getPos().add(away.multiply(10)), 1, s.pathfinding());
                }
            }
            case REPOSITIONING -> chase(mc, pearl.landing, 2, s);
            case TARGET_LOST -> {
                // perola que caiu longe vale mais que a ultima posicao vista
                if (target.unseen < 200) chase(mc, pearl.landing != null ? pearl.landing : target.lastPos, 2, s);
                else movement.release(mc);
            }
            default -> {
                if (enemy == null) movement.release(mc);
                else {
                    if (!busy) Actions.look(mc, enemy.getEyePos());
                    chase(mc, enemy.getPos().add(target.velocity.multiply(5, 0, 5)), 2.5, s);
                }
            }
        }
    }

    private void chase(MinecraftClient mc, Vec3d point, double within, PvpSettings s) {
        if (point == null) {
            movement.release(mc);
            return;
        }
        movement.walk(mc, point, within, s.pathfinding());
    }

    private boolean act(MinecraftClient mc, PlayerEntity enemy, PvpSettings s, float health) {
        if (health < s.minHealth()) return false;
        return switch (state) {
            case CRYSTAL_COMBAT -> CrystalCombat.act(mc, enemy, s)
                || s.mode() == Decision.AUTO && AnchorCombat.act(mc, enemy, s)
                || SwordCombat.act(mc, enemy);
            case ANCHOR_COMBAT -> AnchorCombat.act(mc, enemy, s) || SwordCombat.act(mc, enemy);
            case SWORD_COMBAT, PURSUING -> SwordCombat.act(mc, enemy);
            default -> false;
        };
    }

    public List<PathPlanner.Point> path() { return movement.path; }

    /** linhas para o HUD; vida e armadura sao o que o servidor envia */
    public List<String> status(MinecraftClient mc) {
        if (target.uuid == null) return List.of("PvP: " + state.label);
        var inventory = mc.player.getInventory();
        PlayerEntity e = target.entity;
        String info = e == null ? "fora da area carregada" : String.format("%.0f HP +%.0f | armadura %d | %.1fm",
            e.getHealth(), e.getAbsorptionAmount(), e.getArmor(), mc.player.distanceTo(e));
        String held = mc.player.getMainHandStack().isEmpty() ? "mao vazia" : mc.player.getMainHandStack().getName().getString();
        return List.of(target.name + " | " + state.label + (movement.problem.isEmpty() ? "" : " | " + movement.problem),
            info, "Item: " + held,
            "Cristal " + inventory.count(Items.END_CRYSTAL) + " | Anchor " + inventory.count(Items.RESPAWN_ANCHOR)
                + " | Glow " + inventory.count(Items.GLOWSTONE) + " | Totem " + inventory.count(Items.TOTEM_OF_UNDYING));
    }

    public void stop(MinecraftClient mc) {
        if (mc.player != null) movement.reset(mc);
        target.clear();
        pearl.clear();
        state = CombatState.IDLE;
        wait = 0;
    }
}
