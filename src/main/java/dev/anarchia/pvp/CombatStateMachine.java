package dev.anarchia.pvp;

/** Unico lugar que decide o estado do combate. As folgas evitam ficar alternando entre dois estados. */
public final class CombatStateMachine {
    static final double SWORD_RANGE = 3, CRYSTAL_RANGE = 8, RANGE_MARGIN = 1, HEALTH_MARGIN = 2;
    private CombatState state = CombatState.IDLE;

    public CombatState state() {
        return state;
    }

    public void reset() {
        state = CombatState.IDLE;
    }

    public CombatState update(CombatContext c) {
        state = next(c);
        return state;
    }

    private CombatState next(CombatContext c) {
        if (c.targetDead()) return CombatState.FINISHED;
        if (!c.hasTarget()) return c.hadTarget() ? CombatState.TARGET_LOST : CombatState.ACQUIRING_TARGET;
        double retreatLimit = c.retreatBelow() + (state == CombatState.RETREATING ? HEALTH_MARGIN : 0);
        if (c.retreatBelow() > 0 && c.health() < retreatLimit) return CombatState.RETREATING;
        if (c.eating()) return CombatState.RECOVERING;
        double range = (c.swordMode() ? SWORD_RANGE : CRYSTAL_RANGE) + (state.fighting() ? RANGE_MARGIN : 0);
        if (c.distance() > range) return CombatState.PURSUING;
        return c.swordMode() ? CombatState.SWORD_COMBAT : CombatState.CRYSTAL_COMBAT;
    }
}
