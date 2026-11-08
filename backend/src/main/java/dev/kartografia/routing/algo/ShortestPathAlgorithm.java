package dev.kartografia.routing.algo;

import dev.kartografia.routing.graph.RoutingGraph;

public interface ShortestPathAlgorithm {

    /** Short stable name used in the API and in benchmark output. */
    String name();

    /** Cheapest path from {@code source} to {@code target} (node indices), or a result with {@code found == false}. */
    PathResult find(RoutingGraph graph, int source, int target);
}
