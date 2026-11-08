package dev.kartografia.routing.api;

import dev.kartografia.routing.algo.AStar;
import dev.kartografia.routing.algo.BidirectionalAStar;
import dev.kartografia.routing.algo.Dijkstra;
import dev.kartografia.routing.algo.PathResult;
import dev.kartografia.routing.algo.ShortestPathAlgorithm;
import dev.kartografia.routing.cost.Heuristic;
import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.graph.GraphStore;
import dev.kartografia.routing.graph.NodeSnapper;
import dev.kartografia.routing.graph.RoutingGraph;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Validates a request, snaps both points, runs the chosen algorithm and assembles the GeoJSON answer. */
@Service
public class RouteService {

    public static final List<String> ALGORITHMS = List.of("dijkstra", "astar", "bidirectional-astar");
    public static final String DEFAULT_PROFILE = "bike";
    public static final String DEFAULT_ALGORITHM = "astar";

    /** Plain decimal numbers only: rejects NaN, Infinity, exponents and the suffixes Double.parseDouble would accept. */
    private static final Pattern NUMBER = Pattern.compile("[+-]?\\d{1,3}(\\.\\d+)?");

    private final GraphStore store;
    private final double maxSnapDistanceM;

    public RouteService(GraphStore store, @Value("${routing.max-snap-distance-m:500}") double maxSnapDistanceM) {
        this.store = store;
        this.maxSnapDistanceM = maxSnapDistanceM;
    }

    public double maxSnapDistanceM() {
        return maxSnapDistanceM;
    }

    /** @param profile null for the default; @param algo null for the default */
    public RouteFeature route(String from, String to, String profile, String algo) {
        double[] start = parseCoordinates(from);
        double[] end = parseCoordinates(to);
        Profile p = parseProfile(profile);
        String algorithmName = algo == null ? DEFAULT_ALGORITHM : algo.toLowerCase(Locale.ROOT);
        ShortestPathAlgorithm algorithm = createAlgorithm(algorithmName, p);
        if (!store.isReady()) throw ApiException.graphNotReady();

        GraphStore.ProfileGraph pg = store.profile(p);
        NodeSnapper.Snap s = pg.snapper().nearest(start[0], start[1]);
        if (s == null || s.distanceM() > maxSnapDistanceM) throw outOfCoverage("START_OUT_OF_COVERAGE", "start");
        NodeSnapper.Snap t = pg.snapper().nearest(end[0], end[1]);
        if (t == null || t.distanceM() > maxSnapDistanceM) throw outOfCoverage("END_OUT_OF_COVERAGE", "end");

        RoutingGraph graph = pg.graph();
        PathResult result = algorithm.find(graph, s.node(), t.node());
        if (!result.found()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NO_ROUTE", "No route exists between the two points.");
        }
        double distance = 0;
        for (int arc : result.arcs()) distance += graph.lengthM(arc);

        double[][] line = RouteGeometry.lineString(graph, store.segments(), result);
        return new RouteFeature(RouteFeature.FEATURE, new RouteFeature.Geometry(RouteFeature.Geometry.LINE_STRING, line),
                new RouteFeature.Properties(p.name().toLowerCase(Locale.ROOT), algorithmName, distance, result.cost(),
                        result.settled(), result.nanos() / 1_000_000.0, point(graph, s), point(graph, t)));
    }

    private static RouteFeature.SnappedPoint point(RoutingGraph graph, NodeSnapper.Snap snap) {
        return new RouteFeature.SnappedPoint(graph.lat(snap.node()), graph.lon(snap.node()), snap.distanceM());
    }

    private ApiException outOfCoverage(String code, String which) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, code,
                "The " + which + " point is more than " + (long) maxSnapDistanceM + " m from the routable network.");
    }

    static double[] parseCoordinates(String text) {
        String[] parts = text.split(",", -1);
        if (parts.length == 2) {
            String a = parts[0].trim();
            String b = parts[1].trim();
            if (NUMBER.matcher(a).matches() && NUMBER.matcher(b).matches()) {
                double lat = Double.parseDouble(a);
                double lon = Double.parseDouble(b);
                if (Math.abs(lat) <= 90 && Math.abs(lon) <= 180) return new double[] {lat, lon};
            }
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COORDINATES",
                "Expected 'lat,lon' with latitude in [-90, 90] and longitude in [-180, 180], got '" + text + "'.");
    }

    private static Profile parseProfile(String name) {
        String n = name == null ? DEFAULT_PROFILE : name;
        for (Profile p : Profile.values()) if (p.name().equalsIgnoreCase(n)) return p;
        throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PROFILE", "Unknown profile '" + n + "'. Use foot or bike.");
    }

    private static ShortestPathAlgorithm createAlgorithm(String name, Profile profile) {
        return switch (name) {
            case "dijkstra" -> new Dijkstra();
            case "astar" -> new AStar(Heuristic.haversine(profile));
            case "bidirectional-astar" -> new BidirectionalAStar(Heuristic.haversine(profile));
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ALGORITHM",
                    "Unknown algorithm '" + name + "'. Use " + String.join(", ", ALGORITHMS) + ".");
        };
    }
}
