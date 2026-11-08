package dev.kartografia.routing.graph;

/**
 * Finds the nearest node of a fixed candidate set to a point. A plain scan: about 160 thousand candidates take about a
 * millisecond, which is cheaper than a database round trip (ADR-0004). The scan compares flat-earth distances, which is
 * accurate at city scale; the winner's distance is then recomputed with haversine.
 */
public final class NodeSnapper {

    /** Nearest candidate and its distance in metres. */
    public record Snap(int node, double distanceM) {
    }

    private final RoutingGraph graph;
    private final int[] candidates;
    private final double[] lat;
    private final double[] lon;

    public NodeSnapper(RoutingGraph graph, int[] candidates) {
        this.graph = graph;
        this.candidates = candidates.clone();
        this.lat = new double[candidates.length];
        this.lon = new double[candidates.length];
        for (int i = 0; i < candidates.length; i++) {
            lat[i] = graph.lat(candidates[i]);
            lon[i] = graph.lon(candidates[i]);
        }
    }

    /** The nearest candidate, or null when there are no candidates. */
    public Snap nearest(double queryLat, double queryLon) {
        if (candidates.length == 0) return null;
        double cosLat = Math.cos(Math.toRadians(queryLat));
        int best = 0;
        double bestSquared = Double.POSITIVE_INFINITY;
        for (int i = 0; i < candidates.length; i++) {
            double dy = lat[i] - queryLat;
            double dx = (lon[i] - queryLon) * cosLat;
            double squared = dx * dx + dy * dy;
            if (squared < bestSquared) {
                bestSquared = squared;
                best = i;
            }
        }
        int node = candidates[best];
        return new Snap(node, Geo.haversineMeters(queryLat, queryLon, graph.lat(node), graph.lon(node)));
    }
}
