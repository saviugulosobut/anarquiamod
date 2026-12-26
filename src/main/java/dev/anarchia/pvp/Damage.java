package dev.anarchia.pvp;

/** Formulas de dano de explosao do 1.21.1. O resultado e estimativa: quem decide e o servidor. */
public final class Damage {
    public static final float CRYSTAL_POWER = 6, ANCHOR_POWER = 5;

    public static float raw(double distance, double exposure, float power) {
        double range = power * 2;
        if (distance > range) return 0;
        double impact = (1 - distance / range) * exposure;
        return (float) ((impact * impact + impact) / 2 * 7 * range + 1);
    }

    /** difficulty: 0 pacifico, 1 facil, 2 normal, 3 dificil */
    public static float scale(float damage, int difficulty) {
        return switch (difficulty) {
            case 0 -> 0;
            case 1 -> Math.min(damage / 2 + 1, damage);
            case 3 -> damage * 1.5f;
            default -> damage;
        };
    }

    /** armadura, depois resistencia, depois encantamentos (epf = protecao + 2 * anti-explosao) */
    public static float mitigate(float damage, float armor, float toughness, int resistance, int epf) {
        float f = 2 + toughness / 4;
        float effective = Math.min(20, Math.max(armor * 0.2f, armor - damage / f));
        damage *= 1 - effective / 25;
        damage *= Math.max(0, 25 - resistance * 5) / 25f;
        return damage * (1 - Math.min(20, epf) / 25f);
    }

    /** so vale se machuca o bastante e nao arrisca quem atacou; 0 = nao usar */
    public static float score(float dealt, float self, float minDealt, float maxSelf, float health) {
        if (dealt < minDealt || self > maxSelf || self >= health - 4 || self > dealt) return 0;
        return dealt - self * 0.5f;
    }
}
