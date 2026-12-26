package dev.anarchia.pvp;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class TargetTest {
    private final UUID a = new UUID(0, 1), b = new UUID(0, 2);

    private TargetSelector.Candidate c(UUID id, String name, double distance) {
        return new TargetSelector.Candidate(id, name, distance, 20, false, false);
    }

    @Test void keepsCurrentUnlessClearlyBetter() {
        assertEquals(a, TargetSelector.select(List.of(c(a, "A", 10), c(b, "B", 7)), a, 0, 24, ""));
        assertEquals(b, TargetSelector.select(List.of(c(a, "A", 10), c(b, "B", 5)), a, 0, 24, ""));
    }

    @Test void skipsFriendsAndOutOfRange() {
        assertNull(TargetSelector.select(List.of(c(a, "Amigo", 3), c(b, "B", 30)), a, 0, 24, "x, amigo"));
    }

    @Test void teleportDropsVelocity() {
        var t = new TargetTracker();
        t.observe(a, 0, 0, 0, 1);
        t.observe(a, 0.2, 0, 0, 2);
        assertTrue(t.velocityKnown());
        assertEquals(1.2, t.predictedX(5), 1e-9);
        t.observe(a, 40, 0, 0, 3);
        assertFalse(t.velocityKnown());
        assertEquals(40, t.predictedX(5), 1e-9);
    }
}
