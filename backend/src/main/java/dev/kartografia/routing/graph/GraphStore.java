package dev.kartografia.routing.graph;

import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.importer.ImportedGraph;
import dev.kartografia.routing.importer.Junction;
import dev.kartografia.routing.importer.Segment;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Holds the routing graphs served by the API: one CSR graph per profile, with the strongly connected components and a snapper
 * restricted to the largest one (ADR-0004). The whole state is replaced in one step, so a request never sees half a graph.
 */
@Component
public class GraphStore {

    /** Everything the API needs for one profile. */
    public record ProfileGraph(RoutingGraph graph, NodeSnapper snapper, int[] componentIds, int largestComponentSize) {
    }

    public record Bounds(double minLat, double minLon, double maxLat, double maxLon) {
    }

    private record State(ImportedGraph imported, Map<Profile, ProfileGraph> profiles, Bounds bounds) {
    }

    private volatile State state;

    /** Builds the per-profile graphs and swaps them in. */
    public void load(ImportedGraph imported) {
        if (imported.junctions().isEmpty()) {
            throw new IllegalStateException("The graph is empty: run the import first");
        }
        Map<Profile, ProfileGraph> profiles = new EnumMap<>(Profile.class);
        for (Profile profile : Profile.values()) {
            RoutingGraph graph = RoutingGraph.from(imported, profile);
            int[] ids = StronglyConnectedComponents.componentIds(graph);
            int largest = StronglyConnectedComponents.largestId(ids);
            int size = StronglyConnectedComponents.sizes(ids)[largest];
            int[] members = new int[size];
            int k = 0;
            for (int node = 0; node < ids.length; node++) if (ids[node] == largest) members[k++] = node;
            profiles.put(profile, new ProfileGraph(graph, new NodeSnapper(graph, members), ids, size));
        }
        this.state = new State(imported, profiles, boundsOf(imported.junctions()));
    }

    public void unload() {
        this.state = null;
    }

    public boolean isReady() {
        return state != null;
    }

    /** @throws IllegalStateException when no graph is loaded; callers check {@link #isReady()} first */
    public ProfileGraph profile(Profile profile) {
        return require().profiles.get(profile);
    }

    /** Segments in the order the arcs refer to them ({@link RoutingGraph#segmentIndex}). */
    public List<Segment> segments() {
        return require().imported.segments();
    }

    public Bounds bounds() {
        return require().bounds;
    }

    private State require() {
        State s = state;
        if (s == null) throw new IllegalStateException("The graph is not loaded");
        return s;
    }

    private static Bounds boundsOf(List<Junction> junctions) {
        double minLat = Double.POSITIVE_INFINITY;
        double minLon = Double.POSITIVE_INFINITY;
        double maxLat = Double.NEGATIVE_INFINITY;
        double maxLon = Double.NEGATIVE_INFINITY;
        for (Junction j : junctions) {
            minLat = Math.min(minLat, j.lat());
            maxLat = Math.max(maxLat, j.lat());
            minLon = Math.min(minLon, j.lon());
            maxLon = Math.max(maxLon, j.lon());
        }
        return new Bounds(minLat, minLon, maxLat, maxLon);
    }
}
