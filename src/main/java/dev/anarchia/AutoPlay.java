package dev.anarchia;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.SwordItem;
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
import java.util.UUID;

/** PvP automatico (cristal ou espada) contra o jogador marcado, ou o mais proximo no modo Automatico. */
public class AutoPlay extends Module {
    private static final double REACH = 4.5;
    private int wait, stuck, strafe, statusWait;
    private boolean moving, strafeLeft;
    private PlayerEntity target;
    private UUID marked;
    private Vec3d last = Vec3d.ZERO;
    private String state = "";

    AutoPlay() {
        super("AutoPlay", Category.COMBAT);
        option("Busca", 24, 8, 64, 8);
        option("Delay", 3, 1, 10, 1);
        option("MinVida", 8, 2, 20, 2);
        choice("Modo", 0, "Cristal", "Espada");
        choice("Prioridade", 0, "Distancia", "Vida", "Ameaca");
        option("Recuar", 10, 0, 20, 2);
        choice("Alvo", 0, "Marcado", "Automatico");
        textName = "Amigos";
    }

    // tecla de marcar: quem esta na mira vira inimigo; de novo nele (ou em ninguem) para
    void mark(MinecraftClient mc) {
        if (mc.currentScreen != null) return;
        PlayerEntity seen = lookedAt(mc);
        if (seen == null || seen.getUuid().equals(marked)) {
            if (marked == null) say(mc, "Olhe para um jogador");
            else {
                setEnabled(false);
                say(mc, "AutoPlay parado");
            }
            return;
        }
        if (friend(seen)) {
            say(mc, "Esse jogador esta nos Amigos");
            return;
        }
        marked = seen.getUuid();
        target = seen;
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
            release(mc);
            return;
        }
        if (marked == null && val(6) == 0) {
            release(mc);
            if (++statusWait >= 40) {
                statusWait = 0;
                say(mc, "AutoPlay: olhe para um jogador e aperte a tecla de marcar");
            }
            return;
        }
        // totem sempre na mao e gapple com vida baixa; outros modulos de andar atrapalham
        Modules.TOTEM.setEnabled(true);
        Modules.TOTEM.always = true;
        Modules.MINER.setEnabled(false);
        for (Module m : Modules.ALL) {
            if (m.name.equals("AutoWalk")) m.setEnabled(false);
            if (m.name.equals("AutoEat")) m.setEnabled(true);
        }

        if (marked != null) {
            PlayerEntity enemy = mc.world.getPlayerByUuid(marked);
            if (enemy != null && !enemy.isAlive()) {
                setEnabled(false);
                say(mc, "Inimigo morto");
                return;
            }
            target = enemy;
        } else {
            target = enemy(mc);
        }
        if (target == null) {
            release(mc);
            return;
        }
        // so interrompe a caminhada ate a base quando ha alvo
        Modules.FINDER.stopWalking(mc);
        float health = player.getHealth() + player.getAbsorptionAmount();
        boolean retreat = health < val(5);
        move(mc, target, retreat);
        if (++statusWait >= 10) {
            statusWait = 0;
            say(mc, String.format("Alvo %s | vida %.0f | %.1fm | %s",
                target.getGameProfile().getName(), target.getHealth() + target.getAbsorptionAmount(),
                player.distanceTo(target), state));
        }
        // comendo (AutoEat): trocar de slot cancelaria a maca
        if (++wait < val(1) || player.isUsingItem() || Extras.eating || retreat) return;
        wait = 0;
        if (val(3) == 0) {
            boolean safe = health >= val(2);
            if (safe && (breakCrystal(mc, target) || placeCrystal(mc, target) || placeObsidian(mc, target))) return;
        } else {
            selectSword(mc);
        }
        if (player.distanceTo(target) <= 3 && player.getAttackCooldownProgress(0) >= 1) {
            look(mc, target.getEyePos());
            mc.interactionManager.attackEntity(player, target);
            player.swingHand(Hand.MAIN_HAND);
        }
    }

    private boolean friend(PlayerEntity other) {
        var friends = Arrays.asList(text.toLowerCase().split("[, ]+"));
        return friends.contains(other.getGameProfile().getName().toLowerCase());
    }

    private boolean valid(MinecraftClient mc, PlayerEntity other) {
        if (other == mc.player || !other.isAlive() || other.isRemoved() || other.isCreative() || other.isSpectator()) return false;
        return !friend(other) && mc.player.distanceTo(other) <= val(0);
    }

    // menor = mais prioritario
    private double priority(MinecraftClient mc, PlayerEntity other) {
        double distance = mc.player.distanceTo(other);
        if (val(4) == 1) return (other.getHealth() + other.getAbsorptionAmount()) * 2 + distance * 0.1;
        if (val(4) == 2) {
            var held = other.getMainHandStack();
            boolean armed = held.getItem() instanceof SwordItem || held.isOf(Items.END_CRYSTAL)
                || held.isOf(Items.RESPAWN_ANCHOR) || held.isOf(Items.MACE);
            boolean looking = other.getRotationVec(1).dotProduct(
                mc.player.getEyePos().subtract(other.getEyePos()).normalize()) > 0.8;
            return distance - (armed ? 8 : 0) - (looking ? 6 : 0);
        }
        return distance;
    }

    // mantem o alvo atual, a menos que outro seja claramente melhor
    private PlayerEntity enemy(MinecraftClient mc) {
        PlayerEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (!valid(mc, other)) continue;
            double score = priority(mc, other);
            if (score < bestScore) {
                best = other;
                bestScore = score;
            }
        }
        if (target != null && target.getWorld() == mc.world && valid(mc, target)
                && priority(mc, target) <= bestScore + 4) return target;
        return best;
    }

    private void move(MinecraftClient mc, PlayerEntity enemy, boolean retreat) {
        var player = mc.player;
        double dx = enemy.getX() - player.getX(), dz = enemy.getZ() - player.getZ();
        double flat = Math.max(0.01, Math.hypot(dx, dz));
        dx /= flat;
        dz /= flat;
        if (retreat) {
            dx = -dx;
            dz = -dz;
            look(mc, player.getEyePos().add(dx, 0, dz));
        } else {
            look(mc, enemy.getEyePos());
        }
        boolean wantsMove = retreat || flat > 2.8;
        state = retreat ? "recuando" : wantsMove ? "aproximando" : "em combate";
        boolean go = wantsMove && safeGround(mc, BlockPos.ofFloored(
            player.getX() + dx, player.getY() + 0.5, player.getZ() + dz));
        if (!go) {
            if (wantsMove) state = "caminho perigoso";
            release(mc);
            return;
        }
        // preso: parado por 1s tentando andar, desvia de lado por meio segundo
        if (player.getPos().squaredDistanceTo(last) < 0.01) stuck++;
        else stuck = 0;
        last = player.getPos();
        if (stuck > 20) {
            stuck = 0;
            strafe = 10;
            strafeLeft = !strafeLeft;
        }
        boolean side = false;
        if (strafe > 0) {
            strafe--;
            // direita do jogador em relacao a direcao do movimento
            double sx = strafeLeft ? dz : -dz, sz = strafeLeft ? -dx : dx;
            side = safeGround(mc, BlockPos.ofFloored(player.getX() + sx, player.getY() + 0.5, player.getZ() + sz));
            state = "desviando";
        }
        mc.options.forwardKey.setPressed(true);
        mc.options.leftKey.setPressed(side && strafeLeft);
        mc.options.rightKey.setPressed(side && !strafeLeft);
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

    private void selectSword(MinecraftClient mc) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).getItem() instanceof SwordItem) {
                mc.player.getInventory().selectedSlot = i;
                return;
            }
        }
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
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    @Override public void onDisable(MinecraftClient mc) {
        release(mc);
        target = null;
        marked = null;
        Modules.TOTEM.always = false;
    }
}
