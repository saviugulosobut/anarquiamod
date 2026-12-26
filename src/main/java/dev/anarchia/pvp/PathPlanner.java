package dev.anarchia.pvp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.PriorityQueue;

/** A* local com limite de nos, para nao travar celular fraco. Sem classes do Minecraft. */
public final class PathPlanner {
    public interface Grid {
        /** o corpo cabe nesse bloco (sem colisao alta nem perigo) */
        boolean free(int x, int y, int z);
        /** da para ficar em pe: corpo cabe e ha apoio */
        boolean standable(int x, int y, int z);
    }

    public record Point(int x, int y, int z) {}

    private record Node(Point at, Node parent, double cost, double estimate) {}

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private static double guess(Point a, Point b) {
        double dx = a.x() - b.x(), dy = a.y() - b.y(), dz = a.z() - b.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** caminho ate o alvo, ou ate o ponto mais perto dele; vazio se nada aproxima */
    public static List<Point> find(Grid grid, Point start, Point goal, double within, int limit) {
        var open = new PriorityQueue<Node>((a, b) -> Double.compare(a.estimate(), b.estimate()));
        var costs = new HashMap<Point, Double>();
        Node first = new Node(start, null, 0, guess(start, goal));
        Node best = first;
        open.add(first);
        costs.put(start, 0.0);
        for (int visited = 0; !open.isEmpty() && visited < limit; visited++) {
            Node node = open.poll();
            if (node.cost() > costs.get(node.at())) continue;
            if (guess(node.at(), goal) < guess(best.at(), goal)) best = node;
            if (guess(node.at(), goal) <= within) break;
            for (int[] side : SIDES) {
                Point next = step(grid, node.at(), side[0], side[1]);
                if (next == null) continue;
                double cost = node.cost() + (side[0] != 0 && side[1] != 0 ? 1.41 : 1)
                    + Math.abs(next.y() - node.at().y()) * 0.5;
                if (cost >= costs.getOrDefault(next, Double.MAX_VALUE)) continue;
                costs.put(next, cost);
                open.add(new Node(next, node, cost, cost + guess(next, goal)));
            }
        }
        List<Point> path = new ArrayList<>();
        for (Node n = best; n.parent() != null; n = n.parent()) path.add(n.at());
        Collections.reverse(path);
        return path;
    }

    private static Point step(Grid grid, Point from, int dx, int dz) {
        int x = from.x() + dx, y = from.y(), z = from.z() + dz;
        if (dx != 0 && dz != 0) {
            // diagonal so no plano e sem raspar em quina
            boolean open = grid.standable(x, y, z) && grid.free(x, y, from.z()) && grid.free(x, y + 1, from.z())
                && grid.free(from.x(), y, z) && grid.free(from.x(), y + 1, z);
            return open ? new Point(x, y, z) : null;
        }
        if (grid.standable(x, y, z)) return new Point(x, y, z);
        // subir 1 bloco precisa de espaco sobre a cabeca
        if (grid.free(from.x(), y + 2, from.z()) && grid.standable(x, y + 1, z)) return new Point(x, y + 1, z);
        // descer ate 3 blocos
        if (!grid.free(x, y, z) || !grid.free(x, y + 1, z)) return null;
        for (int down = 1; down <= 3; down++) {
            if (grid.standable(x, y - down, z)) return new Point(x, y - down, z);
            if (!grid.free(x, y - down, z)) return null;
        }
        return null;
    }
}
