package dev.anarchia.pvp;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CombatStateMachineTest {
    private static CombatContext at(double health, double distance) {
        return new CombatContext(true, true, false, false, health, distance, false, 10);
    }

    @Test void rangeHasMargin() {
        var m = new CombatStateMachine();
        assertEquals(CombatState.PURSUING, m.update(at(20, 8.5)));
        assertEquals(CombatState.CRYSTAL_COMBAT, m.update(at(20, 7)));
        assertEquals(CombatState.CRYSTAL_COMBAT, m.update(at(20, 8.5)));
        assertEquals(CombatState.PURSUING, m.update(at(20, 9.5)));
    }

    @Test void retreatHasMargin() {
        var m = new CombatStateMachine();
        assertEquals(CombatState.RETREATING, m.update(at(9, 3)));
        assertEquals(CombatState.RETREATING, m.update(at(11, 3)));
        assertEquals(CombatState.CRYSTAL_COMBAT, m.update(at(12, 3)));
    }

    @Test void lostAndDead() {
        var m = new CombatStateMachine();
        assertEquals(CombatState.ACQUIRING_TARGET,
            m.update(new CombatContext(false, false, false, false, 20, 0, false, 10)));
        assertEquals(CombatState.TARGET_LOST,
            m.update(new CombatContext(false, true, false, false, 20, 0, false, 10)));
        assertEquals(CombatState.FINISHED,
            m.update(new CombatContext(false, true, true, false, 20, 0, false, 10)));
    }
}
