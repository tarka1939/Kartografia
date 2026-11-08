package dev.kartografia.routing.algo;

import dev.kartografia.routing.cost.Heuristic;
import dev.kartografia.routing.graph.RoutingGraph;
import java.util.Arrays;
import java.util.PriorityQueue;

/**
 * A*: Dijkstra ordered by {@code g(v) + h(v, target)} instead of {@code g(v)}.
 *
 * <p>With a consistent heuristic ({@code h(u) <= cost(u, v) + h(v)}), the reduced arc costs
 * {@code cost + h(v) - h(u)} are non-negative, so A* is exactly Dijkstra on the reduced graph and the same invariant holds:
 * the first time a node comes off the queue its {@code g} is final. We therefore never reopen settled nodes.
 * With an admissible but inconsistent heuristic this code could return a non-optimal path; with an inadmissible one
 * (see {@code OverestimatingHeuristicTest}) it usually does.
 */
public class AStar implements ShortestPathAlgorithm {

    private final Heuristic heuristic;

    public AStar(Heuristic heuristic) {
        this.heuristic = heuristic;
    }

    @Override
    public String name() {
        return "astar";
    }

    @Override
    public PathResult find(RoutingGraph g, int source, int target) {
        long start = System.nanoTime();
        if (source == target) return PathResult.trivial(source, System.nanoTime() - start);

        int n = g.nodeCount();
        double[] dist = new double[n];                  // g: best known cost from source
        Arrays.fill(dist, Double.POSITIVE_INFINITY);
        int[] parentArc = new int[n];
        Arrays.fill(parentArc, -1);
        boolean[] settled = new boolean[n];
        PriorityQueue<QueueEntry> queue = new PriorityQueue<>(QueueEntry.BY_KEY);

        dist[source] = 0.0;
        queue.add(new QueueEntry(source, heuristic.lowerBound(g, source, target)));
        int settledCount = 0;

        while (!queue.isEmpty()) {
            int u = queue.poll().node();
            if (settled[u]) continue;                   // stale entry
            settled[u] = true;
            settledCount++;
            if (u == target) {
                return PathBuilder.fromParents(g, parentArc, source, target, settledCount, System.nanoTime() - start);
            }
            for (int arc = g.outBegin(u); arc < g.outEnd(u); arc++) {
                int v = g.head(arc);
                double candidate = dist[u] + g.cost(arc);
                if (candidate < dist[v]) {
                    dist[v] = candidate;
                    parentArc[v] = arc;
                    queue.add(new QueueEntry(v, candidate + heuristic.lowerBound(g, v, target)));
                }
            }
        }
        return PathResult.notFound(settledCount, System.nanoTime() - start);
    }
}
