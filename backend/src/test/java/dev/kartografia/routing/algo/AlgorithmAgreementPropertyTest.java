package dev.kartografia.routing.algo;

import static dev.kartografia.routing.algo.TestGraphs.assertValidPath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import dev.kartografia.routing.cost.Heuristic;
import dev.kartografia.routing.graph.RoutingGraph;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Property: on random graphs every algorithm returns the same optimal cost as Dijkstra. */
class AlgorithmAgreementPropertyTest {

    private static final double MAX_SPEED = 5.0;   // m/s, the bike maximum
    private static final int PAIRS = 1500;

    @Test
    void astarAndBidirectionalAstarMatchDijkstraOnRandomPairs() {
        RoutingGraph g = TestGraphs.randomCity(30, 30, 20261108L, MAX_SPEED);
        Random rnd = new Random(42);   // fixed seed: the test is reproducible

        ShortestPathAlgorithm dijkstra = new Dijkstra();
        ShortestPathAlgorithm astar = new AStar(Heuristic.haversine(MAX_SPEED));
        ShortestPathAlgorithm bidirectional = new BidirectionalAStar(Heuristic.haversine(MAX_SPEED));
        ShortestPathAlgorithm bidirectionalZero = new BidirectionalAStar(Heuristic.ZERO);

        int found = 0;
        long settledDijkstra = 0;
        long settledAstar = 0;
        for (int i = 0; i < PAIRS; i++) {
            int s = rnd.nextInt(g.nodeCount());
            int t = rnd.nextInt(g.nodeCount());
            PathResult expected = dijkstra.find(g, s, t);
            for (ShortestPathAlgorithm other : new ShortestPathAlgorithm[] {astar, bidirectional, bidirectionalZero}) {
                PathResult actual = other.find(g, s, t);
                assertThat(actual.found()).as("%s found %d->%d", other.name(), s, t).isEqualTo(expected.found());
                if (expected.found()) {
                    assertThat(actual.cost()).as("%s cost %d->%d", other.name(), s, t)
                            .isCloseTo(expected.cost(), within(1e-9 * Math.max(1.0, expected.cost())));
                    assertValidPath(g, actual, s, t);
                }
            }
            if (expected.found()) {
                found++;
                assertValidPath(g, expected, s, t);
                settledDijkstra += expected.settled();
                settledAstar += astar.find(g, s, t).settled();
            }
        }
        assertThat(found).as("enough reachable pairs for the test to mean something").isGreaterThan(PAIRS / 2);
        // A* with a consistent heuristic never settles more nodes than Dijkstra (up to ties); in aggregate it settles fewer.
        assertThat(settledAstar).isLessThan(settledDijkstra);
    }
}
