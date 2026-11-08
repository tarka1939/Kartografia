package dev.kartografia.routing.algo;

import static dev.kartografia.routing.algo.TestGraphs.graph;
import static org.assertj.core.api.Assertions.assertThat;

import dev.kartografia.routing.cost.Heuristic;
import dev.kartografia.routing.graph.RoutingGraph;
import org.junit.jupiter.api.Test;

/** Demonstrates why the heuristic must be admissible: an overestimate makes A* return a worse path. */
class OverestimatingHeuristicTest {

    @Test
    void overestimateLosesOptimality() {
        // 0-1-3 costs 1 + 10 = 11; 0-2-3 costs 5 + 1 = 6 (optimal).
        RoutingGraph g = graph(4,
                new double[] {0, 1, 1}, new double[] {1, 3, 10},
                new double[] {0, 2, 5}, new double[] {2, 3, 1});
        // True remaining cost from node 2 to the target is 1, but we claim 100.
        Heuristic liar = (graph, from, to) -> from == 2 ? 100.0 : 0.0;

        assertThat(new Dijkstra().find(g, 0, 3).cost()).isEqualTo(6.0);
        assertThat(new AStar(liar).find(g, 0, 3).cost()).isEqualTo(11.0);
    }
}
