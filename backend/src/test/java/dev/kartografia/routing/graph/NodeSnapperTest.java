package dev.kartografia.routing.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.Random;
import org.junit.jupiter.api.Test;

class NodeSnapperTest {

    private static RoutingGraph randomNodes(int n, long seed) {
        Random rnd = new Random(seed);
        RoutingGraph.Builder b = new RoutingGraph.Builder();
        for (int i = 0; i < n; i++) b.addNode(i, 54.30 + rnd.nextDouble() * 0.15, 18.45 + rnd.nextDouble() * 0.4);
        return b.build();
    }

    @Test
    void returnsTheNearestCandidateAndItsHaversineDistance() {
        RoutingGraph g = randomNodes(2000, 7);
        int[] candidates = new int[g.nodeCount()];
        for (int i = 0; i < candidates.length; i++) candidates[i] = i;
        NodeSnapper snapper = new NodeSnapper(g, candidates);

        Random rnd = new Random(11);
        for (int q = 0; q < 300; q++) {
            double lat = 54.28 + rnd.nextDouble() * 0.2;
            double lon = 18.40 + rnd.nextDouble() * 0.5;
            double best = Double.MAX_VALUE;
            for (int i = 0; i < g.nodeCount(); i++) best = Math.min(best, Geo.haversineMeters(lat, lon, g.lat(i), g.lon(i)));

            NodeSnapper.Snap snap = snapper.nearest(lat, lon);
            // The scan uses a cheap flat-earth distance; at city scale it may differ from haversine by well under a metre.
            assertThat(snap.distanceM()).isCloseTo(best, within(1.0));
            assertThat(snap.distanceM()).isEqualTo(Geo.haversineMeters(lat, lon, g.lat(snap.node()), g.lon(snap.node())));
        }
    }

    @Test
    void neverReturnsANodeOutsideTheCandidates() {
        RoutingGraph g = randomNodes(100, 3);
        NodeSnapper snapper = new NodeSnapper(g, new int[] {5, 17});
        for (int q = 0; q < 50; q++) {
            int node = snapper.nearest(g.lat(q), g.lon(q)).node();
            assertThat(node).isIn(5, 17);
        }
    }

    @Test
    void emptyCandidateSetGivesNull() {
        assertThat(new NodeSnapper(randomNodes(3, 1), new int[0]).nearest(54.35, 18.65)).isNull();
    }
}
