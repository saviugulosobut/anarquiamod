package dev.anarchia;

import dev.anarchia.pvp.AutonomousPvPEngine;
import dev.anarchia.pvp.CombatState;
import dev.anarchia.pvp.TargetManager;
import dev.anarchia.pvp.TargetSelector;
import dev.anarchia.pvp.combat.CrystalCombat;
import dev.anarchia.pvp.movement.CombatMovement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.SwordItem;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/** PvP automatico (cristal ou espada) contra o jogador marcado, ou o mais proximo no modo Automatico. */
public class AutoPlay extends Module {
    private final AutonomousPvPEngine engine = new AutonomousPvPEngine();
    private final CombatMovement movement = new CombatMovement();
    private int wait, statusWait;
    // estado dos outros modulos antes do AutoPlay, para devolver ao desligar
    private boolean forced, totemBefore, eatBefore;

    AutoPlay() {
        super("AutoPlay", Category.COMBAT);
        option("Busca", 24, 8, 64, 8);
        option("Delay", 3, 1, 10, 1);
        option("MinVida", 8, 2, 20, 2);
        choice("Modo", 0, "Cristal", "Espada");
        choice("Prioridade", 0, "Distancia", "Vida", "Ameaca");
        option("Recuar", 10, 0, 20, 2);
        choice("Alvo", 0, "Marcado", "Automatico");
        option("DanoMin", 6, 2, 20, 2);
        option("MaxProprio", 8, 2, 20, 2);
        textName = "Amigos";
    }

    // tecla de marcar: quem esta na mira vira inimigo; de novo nele (ou em ninguem) para
    void mark(MinecraftClient mc) {
        if (mc.currentScreen != null) return;
        PlayerEntity seen = lookedAt(mc);
        var marked = engine.targets().marked();
        if (seen == null || seen.getUuid().equals(marked)) {
            if (marked == null) say(mc, "Olhe para um jogador");
            else {
                setEnabled(false);
                say(mc, "AutoPlay parado");
            }
            return;
        }
        if (TargetSelector.isFriend(seen.getGameProfile().getName(), text)) {
            say(mc, "Esse jogador esta nos Amigos");
            return;
        }
        engine.targets().mark(seen.getUuid());
        setEnabled(true);
        say(mc, "Inimigo: " + seen.getGameProfile().getName());
    }

    private PlayerEntity lookedAt(MinecraftClient mc) {
        Vec3d start = mc.player.getEyePos();
        Vec3d end = start.add(mc.player.getRotationVec(1).multiply(64));
        PlayerEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (other == mc.player || !other.isAlive() || other.isCreative() || other.isSpectator()
                    || !mc.player.canSee(other)) continue;
            // folga de meio bloco para facilitar no toque
            var hit = other.getBoundingBox().expand(0.5).raycast(start, end);
            if (hit.isPresent() && start.squaredDistanceTo(hit.get()) < bestDistance) {
                best = other;
                bestDistance = start.squaredDistanceTo(hit.get());
            }
        }
        return best;
    }

    private void say(MinecraftClient mc, String message) {
        mc.player.sendMessage(Text.literal(message), true);
    }

    @Override public void tick(MinecraftClient mc) {
        var player = mc.player;
        if (player.isDead()) {
            setEnabled(false);
            return;
        }
        if (mc.currentScreen != null) {
            movement.release(mc);
            return;
        }
        boolean automatic = val(6) == 1;
        if (engine.targets().marked() == null && !automatic) {
            movement.release(mc);
            if (++statusWait >= 40) {
                statusWait = 0;
                say(mc, "AutoPlay: olhe para um jogador e aperte a tecla de marcar");
            }
            return;
        }
        borrowModules();

        boolean swordMode = val(3) == 1;
        var frame = engine.update(mc, new AutonomousPvPEngine.Settings(
            automatic, val(0), val(4), text, swordMode, val(5)), Extras.eating || player.isUsingItem());
        if (frame.state() == CombatState.FINISHED) {
            setEnabled(false);
            say(mc, "Inimigo morto");
            return;
        }
        PlayerEntity target = frame.target();
        if (target == null) {
            movement.release(mc);
            if (++statusWait >= 40) {
                statusWait = 0;
                say(mc, "AutoPlay: " + (frame.status() == TargetManager.Status.OFFLINE ? "inimigo saiu do servidor"
                    : frame.status() == TargetManager.Status.OUT_OF_VIEW ? "inimigo fora de vista" : "procurando alvo"));
            }
            return;
        }
        // so interrompe a caminhada ate a base quando ha alvo
        Modules.FINDER.stopWalking(mc);
        boolean retreat = frame.state() == CombatState.RETREATING;
        movement.tick(mc, target, frame.chase(), retreat);
        if (++statusWait >= 10) {
            statusWait = 0;
            String note = movement.note();
            say(mc, String.format("Alvo %s | vida %.0f | %.1fm | %s%s",
                target.getGameProfile().getName(), target.getHealth() + target.getAbsorptionAmount(),
                player.distanceTo(target), frame.state().label, note.isEmpty() ? "" : " (" + note + ")"));
        }
        // comendo (AutoEat): trocar de slot cancelaria a maca
        if (++wait < val(1) || player.isUsingItem() || Extras.eating || retreat) return;
        wait = 0;
        if (swordMode) {
            selectSword(mc);
        } else if (frame.state() == CombatState.CRYSTAL_COMBAT
                && player.getHealth() + player.getAbsorptionAmount() >= val(2)) {
            if (new CrystalCombat(mc, target, val(7), val(8)).act()) return;
        }
        if (player.distanceTo(target) <= 3 && player.getAttackCooldownProgress(0) >= 1) {
            look(mc, target.getEyePos());
            mc.interactionManager.attackEntity(player, target);
            player.swingHand(Hand.MAIN_HAND);
        }
    }

    // totem sempre na mao e gapple com vida baixa; outros modulos de andar atrapalham
    private void borrowModules() {
        if (!forced) {
            forced = true;
            totemBefore = Modules.TOTEM.enabled;
            for (Module m : Modules.ALL) if (m.name.equals("AutoEat")) eatBefore = m.enabled;
        }
        Modules.TOTEM.setEnabled(true);
        Modules.TOTEM.always = true;
        Modules.MINER.setEnabled(false);
        for (Module m : Modules.ALL) {
            if (m.name.equals("AutoWalk")) m.setEnabled(false);
            if (m.name.equals("AutoEat")) m.setEnabled(true);
        }
    }

    private void selectSword(MinecraftClient mc) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).getItem() instanceof SwordItem) {
                mc.player.getInventory().selectedSlot = i;
                return;
            }
        }
    }

    private void look(MinecraftClient mc, Vec3d point) {
        Vec3d d = point.subtract(mc.player.getEyePos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }

    @Override public void onDisable(MinecraftClient mc) {
        movement.release(mc);
        engine.reset();
        Modules.TOTEM.always = false;
        if (!forced) return;
        forced = false;
        Modules.TOTEM.setEnabled(totemBefore);
        for (Module m : Modules.ALL) if (m.name.equals("AutoEat")) m.setEnabled(eatBefore);
    }
}
