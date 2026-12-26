package dev.anarchia.pvp;

/** Maquina de estados: uma unica decisao por tick. Sem classes do Minecraft. */
public final class Decision {
    public static final int AUTO = 2, CRYSTAL = 0, SWORD = 1, ANCHOR = 3;

    public record Situation(boolean targetVisible, boolean targetDead, boolean pearlFlying, double distance,
                            float health, float retreatBelow, boolean eating, int mode,
                            boolean canCrystal, boolean canAnchor) {}

    public static CombatState next(CombatState current, Situation s) {
        if (s.targetDead()) return CombatState.FINISHED;
        // histerese: quem esta recuando so volta com 4 de vida a mais
        float limit = s.retreatBelow() + (current == CombatState.RETREATING ? 4 : 0);
        if (s.health() < limit) return CombatState.RETREATING;
        if (s.eating()) return CombatState.RECOVERING;
        if (s.pearlFlying()) return CombatState.REPOSITIONING;
        if (!s.targetVisible()) return CombatState.TARGET_LOST;
        boolean fighting = current == CombatState.SWORD_COMBAT || current == CombatState.CRYSTAL_COMBAT
            || current == CombatState.ANCHOR_COMBAT;
        if (s.distance() > (fighting ? 8 : 6)) return CombatState.PURSUING;
        boolean crystal = s.canCrystal() && (s.mode() == AUTO || s.mode() == CRYSTAL);
        boolean anchor = s.canAnchor() && (s.mode() == AUTO || s.mode() == ANCHOR);
        if (crystal) return CombatState.CRYSTAL_COMBAT;
        if (anchor) return CombatState.ANCHOR_COMBAT;
        return CombatState.SWORD_COMBAT;
    }
}
