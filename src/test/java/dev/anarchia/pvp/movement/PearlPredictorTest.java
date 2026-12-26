package dev.anarchia.pvp.movement;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PearlPredictorTest {
    @Test void landsOnTheFloorAhead() {
        double[] end = PearlPredictor.landing(0, 10, 0, 1, 0, 0, (x, y, z) -> y < 1);
        assertNotNull(end);
        assertTrue(end[0] > 10);
        assertEquals(1, end[1], 0.5);
    }

    @Test void unknownWithoutCollision() {
        assertNull(PearlPredictor.landing(0, 10, 0, 1, 0, 0, (x, y, z) -> false));
    }
}
