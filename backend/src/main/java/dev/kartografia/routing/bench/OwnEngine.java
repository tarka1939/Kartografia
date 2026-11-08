package dev.kartografia.routing.bench;

import dev.kartografia.routing.algo.PathResult;
import dev.kartografia.routing.algo.ShortestPathAlgorithm;
import dev.kartografia.routing.graph.RoutingGraph;

/** One of our algorithms on a fixed graph. The time is the search only, as measured by the algorithm itself. */
public final class OwnEngine implements Engine {

    private final ShortestPathAlgorithm algorithm;
    private final RoutingGraph graph;

    public OwnEngine(ShortestPathAlgorithm algorithm, RoutingGraph graph) {
        this.algorithm = algorithm;
        this.graph = graph;
    }

    @Override
    public String name() {
        return algorithm.name();
    }

    @Override
    public Outcome route(Pair pair) {
        PathResult r = algorithm.find(graph, pair.source(), pair.target());
        return new Outcome(r.found(), r.cost(), r.nanos(), r.settled());
    }
}
