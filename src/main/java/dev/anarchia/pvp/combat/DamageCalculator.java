package dev.anarchia.pvp.combat;

/** Estimativa do dano de explosao no vanilla 1.21.1. O servidor decide o dano real. */
public final class DamageCalculator {
    private DamageCalculator() {}

    /** Cristal (forca 6): distancia ate os pes e exposicao de 0 a 1. */
    public static float crystalRaw(double distance, double exposure) {
        double scaled = distance / 12;
        if (scaled > 1) return 0;
        double impact = (1 - scaled) * exposure;
        return (float) ((impact * impact + impact) / 2 * 84 + 1);
    }

    /** difficulty: 0 pacifico, 1 facil, 2 normal, 3 dificil. */
    public static float byDifficulty(float damage, int difficulty) {
        if (difficulty == 0) return 0;
        if (difficulty == 1) return Math.min(damage / 2 + 1, damage);
        return difficulty == 3 ? damage * 1.5f : damage;
    }

    /** Armadura, depois resistencia, depois protecao (pontos limitados a 20). */
    public static float mitigate(float damage, double armor, double toughness, int resistance, int protection) {
        double reduced = Math.max(armor * 0.2, Math.min(20, armor - damage / (2 + toughness / 4)));
        double result = damage * (1 - reduced / 25);
        result *= Math.max(0, 1 - 0.2 * resistance);
        result *= 1 - Math.min(20, protection) / 25.0;
        return (float) result;
    }
}
