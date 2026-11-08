package dev.kartografia.routing.bench;

import com.graphhopper.GHRequest;
import com.graphhopper.GHResponse;
import com.graphhopper.GraphHopper;
import com.graphhopper.ResponsePath;
import com.graphhopper.util.Parameters;
import dev.kartografia.routing.graph.RoutingGraph;

/**
 * GraphHopper answering the coordinates of our nodes. It snaps them to its own graph and uses its own cost model, so its cost is not
 * compared with ours; the charged time is the wall time of {@code hopper.route} (snapping, search, response building).
 */
public final class GraphHopperEngine implements Engine {

    private final GraphHopper hopper;
    private final RoutingGraph graph;
    private final String profile;
    private final boolean contractionHierarchies;

    GraphHopperEngine(GraphHopper hopper, RoutingGraph graph, String profile, boolean contractionHierarchies) {
        this.hopper = hopper;
        this.graph = graph;
        this.profile = profile;
        this.contractionHierarchies = contractionHierarchies;
    }

    @Override
    public String name() {
        return contractionHierarchies ? "graphhopper-ch" : "graphhopper-flex";
    }

    @Override
    public boolean comparable() {
        return false;
    }

    @Override
    public Outcome route(Pair pair) {
        long t0 = System.nanoTime();
        GHResponse response = query(pair);
        long nanos = System.nanoTime() - t0;
        RouteMetrics m = metricsOf(response);
        return new Outcome(m.found(), m.found() ? m.timeS() : Double.NaN, nanos, -1);
    }

    /** The route GraphHopper finds for the pair, for the comparison with ours (not timed). */
    public RouteMetrics metrics(Pair pair) {
        return metricsOf(query(pair));
    }

    private GHResponse query(Pair pair) {
        GHRequest request = new GHRequest(graph.lat(pair.source()), graph.lon(pair.source()), graph.lat(pair.target()),
                graph.lon(pair.target())).setProfile(profile);
        if (!contractionHierarchies) request.putHint(Parameters.CH.DISABLE, true);
        return hopper.route(request);
    }

    private static RouteMetrics metricsOf(GHResponse response) {
        if (response.hasErrors()) return new RouteMetrics(false, Double.NaN, Double.NaN);
        ResponsePath best = response.getBest();
        return new RouteMetrics(true, best.getDistance(), best.getTime() / 1000.0);
    }
}
