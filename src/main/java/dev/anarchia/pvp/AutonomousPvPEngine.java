package dev.anarchia.pvp;

import dev.anarchia.pvp.movement.PearlPredictor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Junta alvo, rastreamento e estado. Quem executa as acoes e o modulo AutoPlay. */
public final class AutonomousPvPEngine {
    public record Settings(boolean automatic, double range, int priority, String friends,
                           boolean swordMode, double retreatBelow) {}

    /** chase = ponto para onde andar (a frente do alvo ou onde a perola dele cai); null sem alvo. */
    public record Frame(CombatState state, TargetManager.Status status, PlayerEntity target, Vec3d chase) {}

    private final TargetManager targets = new TargetManager();
    private final TargetTracker tracker = new TargetTracker();
    private final CombatStateMachine machine = new CombatStateMachine();
    private Object world;
    private boolean hadTarget;
    private long ticks;

    public TargetManager targets() {
        return targets;
    }

    public void reset() {
        targets.clear();
        tracker.reset();
        machine.reset();
        hadTarget = false;
        world = null;
    }

    public Frame update(MinecraftClient mc, Settings s, boolean eating) {
        if (world != mc.world) {
            world = mc.world;
            tracker.reset();
        }
        ticks++;
        var result = targets.resolve(mc, s.automatic(), s.range(), s.priority(), s.friends());
        PlayerEntity target = result.player();
        Vec3d chase = null;
        double distance = 0;
        if (target != null) {
            hadTarget = true;
            distance = mc.player.distanceTo(target);
            tracker.observe(target.getUuid(), target.getX(), target.getY(), target.getZ(), ticks);
            // quanto mais longe, mais a frente mira (no maximo meio segundo)
            int lead = (int) Math.min(10, distance);
            chase = tracker.velocityKnown()
                ? new Vec3d(tracker.predictedX(lead), target.getY(), tracker.predictedZ(lead))
                : target.getPos();
            Vec3d pearl = pearlLanding(mc, target);
            if (pearl != null) chase = pearl;
        }
        var state = machine.update(new CombatContext(target != null, hadTarget,
            result.status() == TargetManager.Status.DEAD, eating,
            mc.player.getHealth() + mc.player.getAbsorptionAmount(), distance, s.swordMode(), s.retreatBelow()));
        return new Frame(state, result.status(), target, chase);
    }

    // so vale para perolas que o cliente enxerga e cujo dono e conhecido
    private static Vec3d pearlLanding(MinecraftClient mc, PlayerEntity target) {
        var pos = new BlockPos.Mutable();
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EnderPearlEntity pearl) || pearl.getOwner() != target) continue;
            Vec3d v = pearl.getVelocity();
            double[] end = PearlPredictor.landing(pearl.getX(), pearl.getY(), pearl.getZ(), v.x, v.y, v.z,
                (x, y, z) -> {
                    pos.set(x, y, z);
                    return !mc.world.getBlockState(pos).getCollisionShape(mc.world, pos).isEmpty();
                });
            if (end != null) return new Vec3d(end[0], end[1], end[2]);
        }
        return null;
    }
}
