package dev.kartografia.routing.api;

import dev.kartografia.routing.algo.PathResult;
import dev.kartografia.routing.graph.RoutingGraph;
import dev.kartografia.routing.importer.Segment;
import java.util.ArrayList;
import java.util.List;

/** Turns a path (a list of arcs) into the polyline to draw: the stored geometry of each segment, flipped when travelled backwards. */
public final class RouteGeometry {

    private RouteGeometry() {
    }

    /**
     * @return positions as [longitude, latitude] (GeoJSON order); always at least two, so a zero-length route is still a valid
     *         LineString
     */
    public static double[][] lineString(RoutingGraph graph, List<Segment> segments, PathResult path) {
        if (path.arcs().length == 0) {
            int node = path.nodes()[0];
            double[] point = {graph.lon(node), graph.lat(node)};
            return new double[][] {point, point.clone()};
        }
        List<double[]> line = new ArrayList<>();
        for (int arc : path.arcs()) {
            double[] g = segments.get(graph.segmentIndex(arc)).geometry(); // flat lat0, lon0, lat1, lon1, ...
            int points = g.length / 2;
            boolean reversed = graph.reversed(arc);
            // The first point of every arc after the first is the last point of the previous one: skip it.
            for (int i = line.isEmpty() ? 0 : 1; i < points; i++) {
                int p = reversed ? points - 1 - i : i;
                line.add(new double[] {g[2 * p + 1], g[2 * p]});
            }
        }
        return line.toArray(new double[0][]);
    }
}
