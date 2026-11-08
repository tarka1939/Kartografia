package dev.kartografia.routing.algo;

import dev.kartografia.routing.graph.RoutingGraph;
import java.util.Arrays;
import java.util.PriorityQueue;

/**
 * Dijkstra's algorithm with a lazy-deletion priority queue.
 *
 * <p>Invariant: when a node is taken off the queue for the first time, its {@code dist} is final. Reason: all arc costs are
 * non-negative, so any other path to it would have to leave the settled set through a node whose queue key is at least as
 * large as the key of the node just taken, and can only get longer.
 */
public class Dijkstra implements ShortestPathAlgorithm {

    @Override
    public String name() {
        return "dijkstra";
    }

    @Override
    public PathResult find(RoutingGraph g, int source, int target) {
        long start = System.nanoTime();
        if (source == target) return PathResult.trivial(source, System.nanoTime() - start);

        int n = g.nodeCount();
        double[] dist = new double[n];
        Arrays.fill(dist, Double.POSITIVE_INFINITY);
        int[] parentArc = new int[n];
        Arrays.fill(parentArc, -1);
        boolean[] settled = new boolean[n];
        PriorityQueue<QueueEntry> queue = new PriorityQueue<>(QueueEntry.BY_KEY);

        dist[source] = 0.0;
        queue.add(new QueueEntry(source, 0.0));
        int settledCount = 0;

        while (!queue.isEmpty()) {
            int u = queue.poll().node();
            if (settled[u]) continue;           // stale entry: u was already finalised with a smaller key
            settled[u] = true;
            settledCount++;
            if (u == target) {                  // dist[target] is final: stop early
                return PathBuilder.fromParents(g, parentArc, source, target, settledCount, System.nanoTime() - start);
            }
            for (int arc = g.outBegin(u); arc < g.outEnd(u); arc++) {
                int v = g.head(arc);
                double candidate = dist[u] + g.cost(arc);
                if (candidate < dist[v]) {      // relax
                    dist[v] = candidate;
                    parentArc[v] = arc;
                    queue.add(new QueueEntry(v, candidate));
                }
            }
        }
        return PathResult.notFound(settledCount, System.nanoTime() - start);
    }
}
