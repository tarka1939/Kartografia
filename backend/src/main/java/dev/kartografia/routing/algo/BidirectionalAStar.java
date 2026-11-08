package dev.kartografia.routing.algo;

import dev.kartografia.routing.cost.Heuristic;
import dev.kartografia.routing.graph.RoutingGraph;
import java.util.Arrays;
import java.util.PriorityQueue;

/**
 * Bidirectional A* (Pohl style). The forward search runs from the source towards the target with key
 * {@code gF(v) + h(v, target)}; the backward search runs over incoming arcs from the target with key
 * {@code gR(v) + h(source, v)}. The heuristic is symmetric, so the same function serves both.
 *
 * <p><b>Best known cost {@code mu}:</b> whenever an arc (a, b) is scanned by one search and the other search has already
 * labelled the other end, {@code gF(a) + cost + gR(b)} is the cost of a real source-to-target path; {@code mu} keeps the
 * cheapest one and {@code meetArc} remembers it.
 *
 * <p><b>Stopping rule:</b> stop when the smallest key in <i>either</i> queue is at least {@code mu}. This is correct because
 * each search alone is a plain A*: if a cheaper path than {@code mu} existed, the forward search would still hold a node of
 * that path on its queue with key at most the path cost (below {@code mu}); the same holds for the backward search.
 * The tempting rule "stop when the two searches first touch" is wrong: the first touching point can lie on a worse path
 * (see {@code SmallGraphsTest.firstMeetingPointIsNotOptimal}).
 */
public class BidirectionalAStar implements ShortestPathAlgorithm {

    private final Heuristic heuristic;

    public BidirectionalAStar(Heuristic heuristic) {
        this.heuristic = heuristic;
    }

    @Override
    public String name() {
        return "bidirectional-astar";
    }

    @Override
    public PathResult find(RoutingGraph g, int source, int target) {
        long start = System.nanoTime();
        if (source == target) return PathResult.trivial(source, System.nanoTime() - start);

        int n = g.nodeCount();
        double[] distF = new double[n];
        double[] distR = new double[n];
        Arrays.fill(distF, Double.POSITIVE_INFINITY);
        Arrays.fill(distR, Double.POSITIVE_INFINITY);
        int[] parentF = new int[n];     // arc entering v on the forward tree
        int[] parentR = new int[n];     // arc leaving v on the backward tree
        Arrays.fill(parentF, -1);
        Arrays.fill(parentR, -1);
        boolean[] settledF = new boolean[n];
        boolean[] settledR = new boolean[n];
        PriorityQueue<QueueEntry> queueF = new PriorityQueue<>(QueueEntry.BY_KEY);
        PriorityQueue<QueueEntry> queueR = new PriorityQueue<>(QueueEntry.BY_KEY);

        distF[source] = 0.0;
        distR[target] = 0.0;
        double initial = heuristic.lowerBound(g, source, target);
        queueF.add(new QueueEntry(source, initial));
        queueR.add(new QueueEntry(target, initial));

        double mu = Double.POSITIVE_INFINITY;
        int meetArc = -1;
        int settledCount = 0;

        while (true) {
            double topF = peekKey(queueF, settledF);
            double topR = peekKey(queueR, settledR);
            // An empty queue has key infinity, so this also ends the search when a side is exhausted.
            if (topF >= mu || topR >= mu) break;
            if (Double.isInfinite(topF) && Double.isInfinite(topR)) break;   // nothing left and no path (mu infinite)

            if (topF <= topR) {
                int u = queueF.poll().node();
                settledF[u] = true;
                settledCount++;
                for (int arc = g.outBegin(u); arc < g.outEnd(u); arc++) {
                    int v = g.head(arc);
                    double through = distF[u] + g.cost(arc);
                    if (distR[v] < Double.POSITIVE_INFINITY && through + distR[v] < mu) {
                        mu = through + distR[v];
                        meetArc = arc;
                    }
                    if (through < distF[v]) {
                        distF[v] = through;
                        parentF[v] = arc;
                        queueF.add(new QueueEntry(v, through + heuristic.lowerBound(g, v, target)));
                    }
                }
            } else {
                int u = queueR.poll().node();
                settledR[u] = true;
                settledCount++;
                for (int k = g.inBegin(u); k < g.inEnd(u); k++) {
                    int arc = g.inArc(k);
                    int v = g.tail(arc);
                    double through = distR[u] + g.cost(arc);
                    if (distF[v] < Double.POSITIVE_INFINITY && distF[v] + through < mu) {
                        mu = distF[v] + through;
                        meetArc = arc;
                    }
                    if (through < distR[v]) {
                        distR[v] = through;
                        parentR[v] = arc;
                        queueR.add(new QueueEntry(v, through + heuristic.lowerBound(g, source, v)));
                    }
                }
            }
        }

        if (meetArc < 0) return PathResult.notFound(settledCount, System.nanoTime() - start);
        return PathBuilder.joinTrees(g, parentF, parentR, meetArc, source, target, settledCount, System.nanoTime() - start);
    }

    /** Smallest key of a non-stale entry, or infinity when the queue is empty. Drops stale entries on the way. */
    private static double peekKey(PriorityQueue<QueueEntry> queue, boolean[] settled) {
        while (!queue.isEmpty() && settled[queue.peek().node()]) queue.poll();
        return queue.isEmpty() ? Double.POSITIVE_INFINITY : queue.peek().key();
    }
}
