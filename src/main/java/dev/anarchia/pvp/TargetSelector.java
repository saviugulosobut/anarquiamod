package dev.anarchia.pvp;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Escolha de alvo sem depender do Minecraft, para poder ser testada. */
public final class TargetSelector {
    public static final int DISTANCE = 0, HEALTH = 1, THREAT = 2;
    // outro jogador precisa ser melhor por esta margem para tomar o lugar do alvo atual
    static final double SWITCH_MARGIN = 4;

    public record Candidate(UUID id, String name, double distance, double health, boolean armed, boolean looking) {}

    private TargetSelector() {}

    public static boolean isFriend(String name, String friends) {
        return Arrays.stream(friends.split("[, ]+")).anyMatch(f -> f.equalsIgnoreCase(name));
    }

    // menor = mais prioritario
    static double score(Candidate c, int mode) {
        if (mode == HEALTH) return c.health() * 2 + c.distance() * 0.1;
        if (mode == THREAT) return c.distance() - (c.armed() ? 8 : 0) - (c.looking() ? 6 : 0);
        return c.distance();
    }

    /** Devolve null se ninguem servir. */
    public static UUID select(List<Candidate> candidates, UUID current, int mode, double range, String friends) {
        Candidate best = null, kept = null;
        for (Candidate c : candidates) {
            if (c.distance() > range || isFriend(c.name(), friends)) continue;
            if (best == null || score(c, mode) < score(best, mode)) best = c;
            if (c.id().equals(current)) kept = c;
        }
        if (kept != null && score(kept, mode) <= score(best, mode) + SWITCH_MARGIN) return kept.id();
        return best == null ? null : best.id();
    }
}
