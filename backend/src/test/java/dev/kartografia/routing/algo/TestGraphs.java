package dev.kartografia.routing.algo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import dev.kartografia.routing.graph.RoutingGraph;
import java.util.Random;

/** Helpers for building synthetic graphs and checking results. */
final class TestGraphs {

    private TestGraphs() {
    }

    /** Graph with n nodes placed on a small line near Gdansk; arcs are {from, to, cost}. */
    static RoutingGraph graph(int n, double[]... arcs) {
        RoutingGraph.Builder b = new RoutingGraph.Builder();
        for (int i = 0; i < n; i++) b.addNode(1000 + i, 54.35 + i * 0.001, 18.65);
        int seg = 0;
        for (double[] a : arcs) b.addArc((int) a[0], (int) a[1], a[2], a[2], seg++, false);
        return b.build();
    }

    /**
     * A seeded random "city": a w x h perturbed grid with 4-neighbour streets, a few long shortcuts, and each direction
     * kept with probability 0.92 (so some pairs are unreachable and costs are asymmetric). Every arc costs at least
     * haversine / maxSpeed, which makes the haversine heuristic admissible and consistent.
     */
    static RoutingGraph randomCity(int w, int h, long seed, double maxSpeedMps) {
        Random rnd = new Random(seed);
        RoutingGraph.Builder b = new RoutingGraph.Builder();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double lat = 54.30 + y * 0.002 + rnd.nextDouble() * 0.0008;
                double lon = 18.55 + x * 0.003 + rnd.nextDouble() * 0.0012;
                b.addNode(y * w + x, lat, lon);
            }
        }
        int seg = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int a = y * w + x;
                if (x + 1 < w) seg = addStreet(b, rnd, a, a + 1, maxSpeedMps, seg);
                if (y + 1 < h) seg = addStreet(b, rnd, a, a + w, maxSpeedMps, seg);
            }
        }
        for (int k = 0; k < w * h / 10; k++) {
            int a = rnd.nextInt(w * h);
            int c = rnd.nextInt(w * h);
            if (a != c) seg = addStreet(b, rnd, a, c, maxSpeedMps, seg);
        }
        return b.build();
    }

    private static int addStreet(RoutingGraph.Builder b, Random rnd, int a, int c, double maxSpeed, int seg) {
        double meters = b.distanceMeters(a, c);
        if (rnd.nextDouble() < 0.92) b.addArc(a, c, meters / maxSpeed * (1 + rnd.nextDouble() * 1.5), meters, seg, false);
        if (rnd.nextDouble() < 0.92) b.addArc(c, a, meters / maxSpeed * (1 + rnd.nextDouble() * 1.5), meters, seg, true);
        return seg + 1;
    }

    /** The path is a chain of arcs from source to target whose costs add up to the reported cost. */
    static void assertValidPath(RoutingGraph g, PathResult r, int source, int target) {
        assertThat(r.found()).isTrue();
        assertThat(r.nodes()[0]).isEqualTo(source);
        assertThat(r.nodes()[r.nodes().length - 1]).isEqualTo(target);
        assertThat(r.arcs()).hasSize(r.nodes().length - 1);
        double sum = 0;
        for (int i = 0; i < r.arcs().length; i++) {
            int arc = r.arcs()[i];
            assertThat(g.tail(arc)).isEqualTo(r.nodes()[i]);
            assertThat(g.head(arc)).isEqualTo(r.nodes()[i + 1]);
            sum += g.cost(arc);
        }
        assertThat(sum).isCloseTo(r.cost(), within(1e-9 * Math.max(1.0, sum)));
    }
}
