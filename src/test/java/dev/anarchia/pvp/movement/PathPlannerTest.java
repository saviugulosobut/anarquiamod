package dev.anarchia.pvp.movement;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PathPlannerTest {
    private interface Cell {
        boolean test(int x, int y, int z);
    }

    private static PathPlanner.Grid grid(Cell solid, Cell danger) {
        return new PathPlanner.Grid() {
            @Override public boolean solid(int x, int y, int z) { return solid.test(x, y, z); }
            @Override public boolean danger(int x, int y, int z) { return danger.test(x, y, z); }
        };
    }

    private final PathPlanner.Node start = new PathPlanner.Node(0, 1, 0), goal = new PathPlanner.Node(5, 1, 0);

    @Test void goesAroundWallThroughTheGap() {
        var path = PathPlanner.find(grid((x, y, z) -> y == 0 || x == 2 && z != 3 && y <= 3,
            (x, y, z) -> false), start, goal, 2000);
        assertTrue(path.stream().anyMatch(n -> n.x() == 2 && n.z() == 3));
        assertTrue(path.get(path.size() - 1).x() >= 4);
    }

    @Test void neverEntersLava() {
        var path = PathPlanner.find(grid((x, y, z) -> y == 0 && x != 2,
            (x, y, z) -> y == 0 && x == 2), start, goal, 2000);
        assertFalse(path.isEmpty());
        assertTrue(path.stream().allMatch(n -> n.x() < 2));
    }

    @Test void refusesDeepDrop() {
        var path = PathPlanner.find(grid((x, y, z) -> y == 0 && x < 2 || y == -10,
            (x, y, z) -> false), start, goal, 2000);
        assertTrue(path.stream().allMatch(n -> n.x() < 2 && n.y() == 1));
    }
}
