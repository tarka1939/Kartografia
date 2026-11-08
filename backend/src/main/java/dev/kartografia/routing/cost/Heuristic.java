package dev.kartografia.routing.cost;

import dev.kartografia.routing.graph.Geo;
import dev.kartografia.routing.graph.RoutingGraph;

/**
 * A lower bound on the cost of travelling between two nodes. Must be symmetric ({@code lowerBound(a, b) ==
 * lowerBound(b, a)}) because the bidirectional search reuses it backwards.
 *
 * <p>Admissible: never above the true cost. Consistent: {@code h(a, t) <= cost(a, b) + h(b, t)} for every arc a to b.
 * Consistency is what lets A* settle every node only once.
 */
@FunctionalInterface
public interface Heuristic {

    double lowerBound(RoutingGraph g, int from, int to);

    /** Turns A* into Dijkstra. */
    Heuristic ZERO = (g, from, to) -> 0.0;

    /**
     * Straight-line distance divided by the fastest possible speed. Admissible because an arc is never shorter than the
     * straight line between its ends and never faster than {@code maxSpeedMps}; consistent because haversine distance
     * obeys the triangle inequality.
     */
    static Heuristic haversine(double maxSpeedMps) {
        return (g, from, to) -> Geo.haversineMeters(g.lat(from), g.lon(from), g.lat(to), g.lon(to)) / maxSpeedMps;
    }

    static Heuristic haversine(Profile profile) {
        return haversine(profile.maxSpeedMps());
    }
}
