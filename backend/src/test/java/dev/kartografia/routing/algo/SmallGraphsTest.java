package dev.kartografia.routing.algo;

import static dev.kartografia.routing.algo.TestGraphs.assertValidPath;
import static dev.kartografia.routing.algo.TestGraphs.graph;
import static org.assertj.core.api.Assertions.assertThat;

import dev.kartografia.routing.cost.Heuristic;
import dev.kartografia.routing.graph.RoutingGraph;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Small graphs with answers worked out by hand. Every algorithm must agree with them. */
class SmallGraphsTest {

    static Stream<ShortestPathAlgorithm> algorithms() {
        return Stream.of(new Dijkstra(), new AStar(Heuristic.ZERO), new BidirectionalAStar(Heuristic.ZERO));
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void lineGraph(ShortestPathAlgorithm algo) {
        RoutingGraph g = graph(4, new double[] {0, 1, 1}, new double[] {1, 2, 2}, new double[] {2, 3, 3});
        PathResult r = algo.find(g, 0, 3);
        assertThat(r.cost()).isEqualTo(6.0);
        assertThat(r.nodes()).containsExactly(0, 1, 2, 3);
        assertValidPath(g, r, 0, 3);
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void diamondTakesTheCheaperLongerSide(ShortestPathAlgorithm algo) {
        // 0-1-3 costs 11, 0-2-3 costs 6.
        RoutingGraph g = graph(4, new double[] {0, 1, 1}, new double[] {1, 3, 10}, new double[] {0, 2, 3}, new double[] {2, 3, 3});
        PathResult r = algo.find(g, 0, 3);
        assertThat(r.cost()).isEqualTo(6.0);
        assertThat(r.nodes()).containsExactly(0, 2, 3);
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void directionMatters(ShortestPathAlgorithm algo) {
        RoutingGraph g = graph(2, new double[] {0, 1, 1}, new double[] {1, 0, 5});
        assertThat(algo.find(g, 0, 1).cost()).isEqualTo(1.0);
        assertThat(algo.find(g, 1, 0).cost()).isEqualTo(5.0);
        RoutingGraph oneWay = graph(2, new double[] {0, 1, 1});
        assertThat(algo.find(oneWay, 1, 0).found()).isFalse();
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void unreachableNodeGivesNoPath(ShortestPathAlgorithm algo) {
        RoutingGraph g = graph(3, new double[] {0, 1, 1});
        PathResult r = algo.find(g, 0, 2);
        assertThat(r.found()).isFalse();
        assertThat(r.nodes()).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void sourceEqualsTarget(ShortestPathAlgorithm algo) {
        RoutingGraph g = graph(2, new double[] {0, 1, 1});
        PathResult r = algo.find(g, 1, 1);
        assertThat(r.found()).isTrue();
        assertThat(r.cost()).isEqualTo(0.0);
        assertThat(r.nodes()).containsExactly(1);
        assertThat(r.arcs()).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void parallelArcsUseTheCheaperOne(ShortestPathAlgorithm algo) {
        RoutingGraph g = graph(2, new double[] {0, 1, 7}, new double[] {0, 1, 3});
        PathResult r = algo.find(g, 0, 1);
        assertThat(r.cost()).isEqualTo(3.0);
        assertValidPath(g, r, 0, 1);
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void zeroCostArcsAreFine(ShortestPathAlgorithm algo) {
        RoutingGraph g = graph(3, new double[] {0, 1, 0}, new double[] {1, 2, 0});
        assertThat(algo.find(g, 0, 2).cost()).isEqualTo(0.0);
    }

    /**
     * The first node where the two searches touch is NOT on the shortest path: 0-1-3 costs 101, 0-2-4-3 costs 4.
     * The backward search scans arc 1->3 right away and meets the forward tree at node 1 (mu = 101) while the cheap
     * path needs two more steps. Stopping as soon as the frontiers meet would return 101.
     */
    @ParameterizedTest
    @MethodSource("algorithms")
    void firstMeetingPointIsNotOptimal(ShortestPathAlgorithm algo) {
        RoutingGraph g = graph(5,
                new double[] {0, 1, 1}, new double[] {1, 3, 100},
                new double[] {0, 2, 2}, new double[] {2, 4, 1}, new double[] {4, 3, 1});
        PathResult r = algo.find(g, 0, 3);
        assertThat(r.cost()).isEqualTo(4.0);
        assertThat(r.nodes()).containsExactly(0, 2, 4, 3);
    }
}
