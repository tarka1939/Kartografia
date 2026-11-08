package dev.kartografia.routing.algo;

import dev.kartografia.routing.graph.RoutingGraph;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Turns parent-arc arrays into a {@link PathResult}. */
final class PathBuilder {

    private PathBuilder() {
    }

    /** Walks parent arcs from the target back to the source (one search tree). */
    static PathResult fromParents(RoutingGraph g, int[] parentArc, int source, int target, int settled, long nanos) {
        List<Integer> arcs = new ArrayList<>();
        int node = target;
        while (node != source) {
            int arc = parentArc[node];
            arcs.add(arc);
            node = g.tail(arc);
        }
        Collections.reverse(arcs);
        return assemble(g, arcs, source, settled, nanos);
    }

    /**
     * Bidirectional case: the path is (forward tree: source to tail of meetArc) + meetArc + (backward tree: head of meetArc
     * to target). The cost reported is the sum of the arcs actually returned, so tests compare a real path with Dijkstra.
     */
    static PathResult joinTrees(RoutingGraph g, int[] parentF, int[] parentR, int meetArc, int source, int target,
                                int settled, long nanos) {
        List<Integer> arcs = new ArrayList<>();
        int node = g.tail(meetArc);
        while (node != source) {
            int arc = parentF[node];
            arcs.add(arc);
            node = g.tail(arc);
        }
        Collections.reverse(arcs);
        arcs.add(meetArc);
        node = g.head(meetArc);
        while (node != target) {
            int arc = parentR[node];
            arcs.add(arc);
            node = g.head(arc);
        }
        return assemble(g, arcs, source, settled, nanos);
    }

    private static PathResult assemble(RoutingGraph g, List<Integer> arcList, int source, int settled, long nanos) {
        int[] arcs = new int[arcList.size()];
        int[] nodes = new int[arcs.length + 1];
        nodes[0] = source;
        double cost = 0;
        for (int i = 0; i < arcs.length; i++) {
            arcs[i] = arcList.get(i);
            nodes[i + 1] = g.head(arcs[i]);
            cost += g.cost(arcs[i]);
        }
        return new PathResult(true, cost, nodes, arcs, settled, nanos);
    }
}
