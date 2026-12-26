package dev.anarchia.pvp.movement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** A* em blocos, sem depender do Minecraft. Sobe 1 bloco e desce ate 3. */
public final class PathPlanner {
    public interface Grid {
        boolean solid(int x, int y, int z);
        boolean danger(int x, int y, int z);
    }

    public record Node(int x, int y, int z) {}

    private record Open(Node node, double cost, double total) {}

    private PathPlanner() {}

    /** Caminho sem o ponto inicial. Se o destino nao for alcancavel, vai ate o ponto mais proximo dele. */
    public static List<Node> find(Grid g, Node start, Node goal, int limit) {
        var queue = new PriorityQueue<Open>((a, b) -> Double.compare(a.total(), b.total()));
        Map<Node, Double> costs = new HashMap<>();
        Map<Node, Node> parents = new HashMap<>();
        costs.put(start, 0.0);
        queue.add(new Open(start, 0, distance(start, goal)));
        Node closest = start;
        for (int visited = 0; !queue.isEmpty() && visited < limit; visited++) {
            Open open = queue.poll();
            Node node = open.node();
            if (open.cost() > costs.get(node)) continue;
            if (distance(node, goal) < distance(closest, goal)) closest = node;
            if (Math.hypot(node.x() - goal.x(), node.z() - goal.z()) <= 1.5 && Math.abs(node.y() - goal.y()) <= 1) {
                closest = node;
                break;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    Node next = step(g, node, dx, dz);
                    if (next == null) continue;
                    double cost = open.cost() + (dx != 0 && dz != 0 ? 1.42 : 1) + Math.abs(next.y() - node.y()) * 0.5;
                    if (cost >= costs.getOrDefault(next, Double.MAX_VALUE)) continue;
                    costs.put(next, cost);
                    parents.put(next, node);
                    queue.add(new Open(next, cost, cost + distance(next, goal)));
                }
            }
        }
        List<Node> path = new ArrayList<>();
        for (Node node = closest; !node.equals(start); node = parents.get(node)) path.add(node);
        Collections.reverse(path);
        return path;
    }

    private static Node step(Grid g, Node from, int dx, int dz) {
        int x = from.x() + dx, y = from.y(), z = from.z() + dz;
        if (dx != 0 && dz != 0) {
            // diagonal so no mesmo nivel e sem cortar quina nem buraco
            return standable(g, x, y, z) && standable(g, x, y, from.z()) && standable(g, from.x(), y, z)
                ? new Node(x, y, z) : null;
        }
        if (standable(g, x, y, z)) return new Node(x, y, z);
        if (standable(g, x, y + 1, z) && open(g, from.x(), y + 2, from.z())) return new Node(x, y + 1, z);
        if (!free(g, x, y, z)) return null;
        for (int down = 1; down <= 3; down++) {
            if (!open(g, x, y - down, z)) return null;
            if (standable(g, x, y - down, z)) return new Node(x, y - down, z);
        }
        return null;
    }

    private static boolean open(Grid g, int x, int y, int z) {
        return !g.solid(x, y, z) && !g.danger(x, y, z);
    }

    private static boolean free(Grid g, int x, int y, int z) {
        return open(g, x, y, z) && open(g, x, y + 1, z);
    }

    private static boolean standable(Grid g, int x, int y, int z) {
        return free(g, x, y, z) && g.solid(x, y - 1, z) && !g.danger(x, y - 1, z);
    }

    private static double distance(Node a, Node b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z()) + Math.abs(a.y() - b.y());
    }
}
