package dev.kartografia.routing.api;

import static org.assertj.core.api.Assertions.assertThat;

import dev.kartografia.routing.MiniGraph;
import dev.kartografia.routing.algo.Dijkstra;
import dev.kartografia.routing.algo.PathResult;
import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.graph.RoutingGraph;
import dev.kartografia.routing.importer.ImportedGraph;
import org.junit.jupiter.api.Test;

class RouteGeometryTest {

    private final ImportedGraph imported = MiniGraph.build();
    private final RoutingGraph foot = RoutingGraph.from(imported, Profile.FOOT);

    private double[][] route(long fromOsm, long toOsm) {
        PathResult r = new Dijkstra().find(foot, foot.indexOf(fromOsm), foot.indexOf(toOsm));
        assertThat(r.found()).isTrue();
        return RouteGeometry.lineString(foot, imported.segments(), r);
    }

    @Test
    void forwardTravelKeepsTheStoredOrderAndIncludesIntermediatePoints() {
        // Way 100 is stored 2 -> 4 and passes the intermediate point n3 (18.652).
        double[][] line = route(2, 4);
        assertThat(line).isEqualTo(new double[][] {{18.651, 54.350}, {18.652, 54.350}, {18.653, 54.350}});
    }

    @Test
    void reversedTravelFlipsTheSegmentGeometry() {
        double[][] line = route(4, 2);
        assertThat(line).isEqualTo(new double[][] {{18.653, 54.350}, {18.652, 54.350}, {18.651, 54.350}});
    }

    @Test
    void jointPointsBetweenSegmentsAreNotDuplicated() {
        // 1 -> 2 -> 5 : two segments sharing node 2, so three positions, not four.
        double[][] line = route(1, 5);
        assertThat(line).isEqualTo(new double[][] {{18.650, 54.350}, {18.651, 54.350}, {18.651, 54.349}});
    }

    @Test
    void zeroLengthRouteStillYieldsAValidTwoPointLine() {
        PathResult r = new Dijkstra().find(foot, foot.indexOf(2), foot.indexOf(2));
        double[][] line = RouteGeometry.lineString(foot, imported.segments(), r);
        assertThat(line).isEqualTo(new double[][] {{18.651, 54.350}, {18.651, 54.350}});
    }
}
