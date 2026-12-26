package dev.anarchia.pvp.combat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DamageCalculatorTest {
    @Test void rawDamageFallsWithDistance() {
        assertEquals(85, DamageCalculator.crystalRaw(0, 1), 1e-4);
        assertEquals(0, DamageCalculator.crystalRaw(13, 1), 1e-4);
    }

    @Test void mitigationAndDifficulty() {
        assertEquals(84, DamageCalculator.mitigate(100, 20, 12, 0, 0), 1e-4);
        assertEquals(2, DamageCalculator.mitigate(10, 0, 0, 0, 30), 1e-4);
        assertEquals(15, DamageCalculator.byDifficulty(10, 3), 1e-4);
    }
}
